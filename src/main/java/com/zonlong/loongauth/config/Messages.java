package com.zonlong.loongauth.config;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Complete locale snapshot; no file reads occur during message rendering. */
public final class Messages {
    private static final List<String> BUILT_INS = List.of("en_us", "zh_cn", "zh_tw");
    private static final Pattern LOCALE = Pattern.compile("[a-z0-9]+(?:_[a-z0-9]+)*");
    private static final Pattern VARIABLE = Pattern.compile("\\{([a-z_]+)}");
    private final Settings settings;
    private final Map<String, String> english;
    private final Map<String, Map<String, String>> languages;

    private Messages(Settings settings, Map<String, String> english, Map<String, Map<String, String>> languages) {
        this.settings = settings;
        this.english = english;
        this.languages = Map.copyOf(languages);
    }

    static String localeCode(String input) {
        if (input == null || input.length() > 48) {
            return "";
        }
        String code = input.toLowerCase(Locale.ROOT).replace('-', '_');
        return LOCALE.matcher(code).matches() ? code : "";
    }

    public static Messages load(Path configDir, Settings settings) throws IOException {
        Path dir = Files.createDirectories(configDir.resolve("lang"));
        Map<String, String> english = read(resource("en_us"), "built-in en_us");
        for (String code : BUILT_INS) {
            Path file = dir.resolve(code + ".json");
            if (Files.notExists(file)) {
                Files.writeString(file, resource(code), StandardOpenOption.CREATE_NEW);
            }
        }
        var languages = new HashMap<String, Map<String, String>>();
        try (var files = Files.newDirectoryStream(dir, "*.json")) {
            for (Path file : files) {
                String name = file.getFileName().toString();
                String code = localeCode(name.substring(0, name.length() - 5));
                if (code.isEmpty() || languages.containsKey(code)) {
                    throw new IOException("Invalid or duplicate locale " + file);
                }
                Map<String, String> entries = read(Files.readString(file), file.toString());
                for (var e : entries.entrySet()) {
                    String canonical = english.get(e.getKey());
                    if (canonical == null) {
                        throw new IOException("Unknown message key " + file + " / " + e.getKey());
                    }
                    Set<String> actual = variables(e.getValue());
                    actual.removeAll(Set.of("server", "max_attempts"));
                    if (!variables(canonical).equals(actual)) {
                        throw new IOException("Invalid placeholders in " + file + " / " + e.getKey()
                                + ", expected " + variables(canonical));
                    }
                }
                // Older complete language files lack the 1.1 keys. Keep their edits on disk and
                // fill only the new templates. Partial custom packs retain per-key fallback.
                if (BUILT_INS.contains(code)) {
                    var merged = new HashMap<>(entries);
                    read(resource(code),code).forEach((key,value) -> {
                        if (key.startsWith("v11.")) merged.putIfAbsent(key,value);
                    });
                    entries = Map.copyOf(merged);
                }
                languages.put(code, entries);
            }
        }
        return new Messages(settings, english, languages);
    }

    private static String resource(String locale) throws IOException {
        String path = "/loongauth/lang/" + locale + ".json";
        try (var stream = Messages.class.getResourceAsStream(path)) {
            if (stream == null) {
                throw new IOException("Missing LoongAuth resource " + path);
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static Map<String, String> read(String source, String name) throws IOException {
        var entries = new HashMap<String, String>();
        try (var reader = new JsonReader(new StringReader(source))) {
            reader.beginObject();
            while (reader.hasNext()) {
                String key = reader.nextName();
                if (reader.peek() != JsonToken.STRING) {
                    throw new IOException("Expected text for " + key);
                }
                String value = reader.nextString();
                if (value.isBlank() || entries.putIfAbsent(key, value) != null) {
                    throw new IOException("Empty or duplicate message " + key);
                }
            }
            reader.endObject();
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw new IOException("Unexpected trailing content");
            }
        } catch (IllegalStateException | IOException e) {
            throw new IOException("Invalid language file " + name + ": " + e.getMessage(), e);
        }
        return Map.copyOf(entries);
    }

    private static Set<String> variables(String template) throws IOException {
        Set<String> result = new HashSet<>();
        Matcher matcher = VARIABLE.matcher(template);
        while (matcher.find()) {
            result.add(matcher.group(1));
        }
        String remainder = matcher.replaceAll("");
        if (remainder.contains("{") || remainder.contains("}")) {
            throw new IOException("Malformed placeholder");
        }
        return result;
    }

    public String text(String locale, String key, Object... keyValuePairs) {
        if ((keyValuePairs.length & 1) != 0) {
            throw new IllegalArgumentException("Missing message parameter for " + key);
        }
        String preferred = settings.autoLanguage() ? localeCode(locale) : settings.fallback();
        String template = languages.getOrDefault(preferred, Map.of()).get(key);
        if (template == null) {
            template = languages.getOrDefault(settings.fallback(), Map.of()).get(key);
        }
        if (template == null) {
            template = english.getOrDefault(key, key);
        }
        if (template.indexOf('{') < 0) {
            return template;
        }
        // Single pass: replacement values cannot introduce another placeholder or regex backreference.
        return VARIABLE.matcher(template).replaceAll(match -> {
            if (match.group(1).equals("server")) return Matcher.quoteReplacement(settings.serverName());
            if (match.group(1).equals("max_attempts")) return Integer.toString(settings.maxFailures());
            for (int i = 0; i < keyValuePairs.length; i += 2) {
                if (match.group(1).equals(keyValuePairs[i])) {
                    return Matcher.quoteReplacement(String.valueOf(keyValuePairs[i + 1]));
                }
            }
            return match.group();
        });
    }
}
