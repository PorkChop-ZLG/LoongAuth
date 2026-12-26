package com.zonlong.loongauth.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class MessagesTest {
    @TempDir Path dir;

    @Test
    void bundledLanguagesHaveTheSameKeysAndPlaceholders() throws IOException {
        Messages messages = Messages.load(dir, Settings.load(dir, null));
        JsonObject english = readLanguage("en_us");
        assertTrue(english.has("login"));
        for (String locale : List.of("zh_cn", "zh_tw")) {
            assertEquals(english.keySet(), readLanguage(locale).keySet());
        }
        assertEquals("请登录", messages.text("zh_cn", "login"));
        assertEquals("請登入", messages.text("ZH-TW", "login"));
        assertEquals("Log in", messages.text(null, "login"));
        assertEquals("Log in", messages.text("xx_yy", "login"));
        assertEquals("剩余 42 秒", messages.text("zh_cn", "timer", "time", 42));
    }

    private JsonObject readLanguage(String code) throws IOException {
        String text = Files.readString(dir.resolve("lang/" + code + ".json"));
        return JsonParser.parseString(text).getAsJsonObject();
    }

    @Test
    void followsClientThenConfiguredLanguageThenBuiltInEnglishByKey() throws IOException {
        Path world = dir.resolve("config-world.toml");
        Files.writeString(world, "language.fallback = \"zh_tw\"\n");
        Settings settings = Settings.load(dir, world);
        Messages original = Messages.load(dir, settings);
        Files.writeString(dir.resolve("lang/zh_tw.json"), "{\"login\":\"歡迎登入\"}");
        Files.writeString(dir.resolve("lang/de_de.json"), "{\"register\":\"Registrieren\"}");
        Files.writeString(dir.resolve("lang/en_us.json"), "{\"done\":\"Custom English\"}");
        Messages edited = Messages.load(dir, settings);
        assertEquals("Registrieren", edited.text("DE-de", "register"));
        assertEquals("歡迎登入", edited.text("de_de", "login"));
        assertEquals("Done.", edited.text("de_de", "done"));
        assertEquals("Custom English", edited.text("en_us", "done"));
        assertEquals("歡迎登入", edited.text(null, "login"));
        assertEquals("請登入", original.text(null, "login"));

        Files.writeString(world, "language.auto = false\nlanguage.fallback = \"zh_tw\"");
        Messages locked = Messages.load(dir, Settings.load(dir, world));
        assertEquals("歡迎登入", locked.text("zh_cn", "login"));
    }

    @Test
    void substitutionsAreLiteralAndSinglePass() throws IOException {
        Messages messages = Messages.load(dir, Settings.load(dir, null));
        assertEquals("Welcome, $1\\{code}!",
                messages.text("en_us", "welcome", "player", "$1\\{code}", "code", "never"));
        assertThrows(IllegalArgumentException.class, () -> messages.text("en_us", "welcome", "player"));
    }

    @Test
    void customTitleCanUseGlobalVariables() throws IOException {
        Path world = dir.resolve("world.toml");
        Files.writeString(world, "display.serverName = 'Realm $1'\nlimits.maxFailures = 7");
        Settings settings = Settings.load(dir, world);
        Messages.load(dir, settings);
        Files.writeString(dir.resolve("lang/zh_cn.json"), "{\"login\":\"{server} ({max_attempts})\"}");
        assertEquals("Realm $1 (7)", Messages.load(dir, settings).text("zh_cn", "login"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "[]", "{", "{\"login\":0}", "{\"login\":\" \"}", "{\"login\":\"one\",\"login\":\"two\"}",
            "{\"unknown\":\"oops\"}", "{\"timer\":\"missing time\"}", "{\"timer\":\"{times}\"}",
            "{\"timer\":\"{time}{extra}\"}", "{\"timer\":\"{time}{bad\"}", "{\"timer\":\"{time}\"}[]"
    })
    void invalidReloadIsRejectedAndPreviousMessagesRemainUsable(String invalid) throws IOException {
        Settings settings = Settings.load(dir, null);
        Messages live = Messages.load(dir, settings);
        Files.writeString(dir.resolve("lang/zh_cn.json"), invalid);
        assertThrows(IOException.class, () -> Messages.load(dir, settings));
        assertEquals("请登录", live.text("zh_cn", "login"));
    }
}
