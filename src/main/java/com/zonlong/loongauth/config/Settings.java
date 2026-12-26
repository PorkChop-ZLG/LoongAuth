package com.zonlong.loongauth.config;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Validated, immutable snapshot. Publish only after Messages has also loaded successfully. */
public record Settings(
        String mode, boolean guests, String registration, int inviteHours, boolean autoLogin,
        int registerSeconds, int loginSeconds, boolean sessions, int timeoutMinutes, boolean allowOperators,
        boolean autoLanguage, String fallback, boolean title, boolean subtitle, boolean actionBar,
        boolean chat, String serverName, int chatReminderSeconds, int minLength, int maxLength, int maxFailures,
        int cooldownMinutes, boolean firstSpawn, int intervalHours, int keep, boolean aliases,
        boolean detailed, boolean showInLogs, int retentionDays, int maxEntriesPerAccount) {

    private static final String DEFAULTS = """
            # LoongAuth 1.1 | UTF-8
            # Use /loongauth reload after editing. Restart to change authentication scope or command aliases.
            # 修改后执行 /loongauth reload。认证范围或命令别名变更需要重启。
            [server]
            # AUTO = offline dedicated servers only. ON = always. OFF = disabled.
            # 独立服 AUTO 只在离线模式启用。ON 强制启用，OFF 关闭。
            mode = "AUTO"

            [lan]
            # Authenticate remote guests. The local host is exempt.
            # 开放局域网时要求访客认证，房主豁免。
            authenticateGuests = true

            [registration]
            # OPEN / CLOSED / INVITE. Existing offline worlds should use INVITE before admitting guests.
            # 自由注册 / 关闭注册 / 邀请码。老服切换前建议先设为 INVITE。
            mode = "OPEN"
            inviteHours = 24
            autoLogin = true

            [timeouts]
            # Positive seconds. 注册和登录时限，单位秒。
            registerSeconds = 300
            loginSeconds = 300

            [sessions]
            # Reconnect from the same address. Disable behind shared addresses or untrusted proxies.
            # 同地址免密重连。在共享出口或不可信的代理环境中请关闭此项。
            enabled = true
            # Minutes from disconnect. Zero disables automatic login.
            # 从离服起计算，单位分钟。设为 0 禁用免密。
            timeoutMinutes = 10
            allowOperators = false

            [language]
            # Follow the player's language, then fallback, then built-in English.
            # 依次使用玩家语言、下方回退语言及内置英文。
            auto = true
            fallback = "en_us"

            [display]
            # Optional {server} placeholder. 语言文件里的 {server} 会替换为此名称。
            serverName = "Minecraft"
            title = true
            subtitle = true
            actionBar = true
            chat = true
            # Zero sends only the initial chat prompt. 设为 0 仅在首次显示聊天提示。
            chatReminderSeconds = 30

            [logging]
            # Include authentication stages, failures and timing. 记录认证阶段、失败与耗时。
            detailed = false

            [ipHistory]
            # Successful addresses are stored. Zero means unlimited for each limit.
            # 始终记录成功认证地址。下列两项设为 0 分别表示不限天数或数量。
            retentionDays = 365
            maxEntriesPerAccount = 50
            # Include addresses in LoongAuth logs. 日志是否显示连接 IP，与详细日志开关独立。
            showInLogs = false

            [password]
            # Unicode code points. 密码长度以 Unicode 码点计。
            minLength = 8
            maxLength = 128

            [limits]
            maxFailures = 5
            cooldownMinutes = 10

            [firstSpawn]
            # Set the destination with /loongauth setfirstspawn. 仅在首次注册时尝试传送。
            enabled = false

            [backup]
            # Backup interval in hours, number of snapshots to keep.
            # 备份间隔（小时）和保留份数。
            intervalHours = 24
            keep = 7

            [commands]
            # Short aliases. 允许注册短命令别名。
            aliases = true
            """;

    private static final String WORLD = """
            # LoongAuth | Override individual values from config/loongauth/config.toml in this world only.
            # 按需取消下方注释或添加配置项，仅覆盖当前世界的设置。
            # [lan]
            # authenticateGuests = true
            # [registration]
            # mode = "INVITE"
            """;

    public static Settings load(Path configDir, Path worldFile) throws IOException {
        generate(configDir.resolve("config.toml"), DEFAULTS);
        if (worldFile != null) {
            generate(worldFile, WORLD);
        }
        return reload(configDir, worldFile);
    }

    /** Reload must not regenerate a missing configuration with less restrictive defaults. */
    public static Settings reload(Path configDir, Path worldFile) throws IOException {
        var config = new Values();
        config.read(configDir.resolve("config.toml"), false);
        if (worldFile != null) {
            config.read(worldFile, true);
        }
        return config.snapshot();
    }

    private static void generate(Path file, String template) throws IOException {
        if (Files.notExists(file)) {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Files.writeString(file, template, StandardOpenOption.CREATE_NEW);
        }
    }

    private static final class Values {
        private final UnmodifiableConfig schema = new TomlParser().parse(DEFAULTS);
        private final Map<String, Object> values = new HashMap<>();

        void read(Path path, boolean overlay) throws IOException {
            String source = Files.readString(path);
            try {
                // Terminate the final line so NightConfig also rejects a trailing unfinished table header.
                String toml = source.startsWith("\uFEFF") ? source.substring(1) : source;
                var parsed = new TomlParser().parse(toml + "\n");
                // A truncated base file must never implicitly switch a closed server back to OPEN.
                if (!overlay && (!parsed.contains("registration.mode") || !parsed.contains("server.mode"))) {
                    throw new IllegalArgumentException("Missing server.mode or registration.mode");
                }
                merge(parsed, "");
                snapshot();
            } catch (RuntimeException invalid) {
                throw new IOException("Invalid LoongAuth configuration " + path + ": " + invalid.getMessage(), invalid);
            }
        }

        private void merge(UnmodifiableConfig source, String prefix) {
            for (var entry : source.entrySet()) {
                String key = prefix + entry.getKey();
                if (entry.getKey().contains(".") || !schema.contains(key)) {
                    throw new IllegalArgumentException("Unknown setting " + key);
                }
                Object value = entry.getValue();
                Object expected = schema.get(key);
                if (expected instanceof UnmodifiableConfig && value instanceof UnmodifiableConfig child) {
                    merge(child, key + ".");
                } else if (expected instanceof String && value instanceof String
                        || expected instanceof Boolean && value instanceof Boolean
                        || expected instanceof Number && (value instanceof Integer || value instanceof Long)) {
                    values.put(key, value);
                } else {
                    throw new IllegalArgumentException("Wrong type for " + key);
                }
            }
        }

        private Object get(String key) {
            return values.getOrDefault(key, schema.get(key));
        }

        private boolean flag(String key) {
            return (boolean) get(key);
        }

        private int number(String key, int low, int high) {
            long value = ((Number) get(key)).longValue();
            if (value < low || value > high) {
                throw new IllegalArgumentException(key + " must be between " + low + " and " + high);
            }
            return (int) value;
        }

        private String choice(String key, Set<String> choices) {
            String value = ((String) get(key)).toUpperCase(Locale.ROOT);
            if (!choices.contains(value)) {
                throw new IllegalArgumentException(key + " must be one of " + choices);
            }
            return value;
        }

        Settings snapshot() {
            String locale = Messages.localeCode((String) get("language.fallback"));
            if (locale.isEmpty()) {
                throw new IllegalArgumentException("Invalid language.fallback");
            }
            int timeout = number("sessions.timeoutMinutes", 0, 43_200);
            int min = number("password.minLength", 1, 128);
            String label = ((String)get("display.serverName")).strip();
            if (label.isEmpty() || label.length() > 100 || label.codePoints().anyMatch(Character::isISOControl)) {
                throw new IllegalArgumentException("Invalid display.serverName");
            }
            return new Settings(
                    choice("server.mode", Set.of("AUTO", "ON", "OFF")), flag("lan.authenticateGuests"),
                    choice("registration.mode", Set.of("OPEN", "CLOSED", "INVITE")),
                    number("registration.inviteHours", 1, 8760), flag("registration.autoLogin"),
                    number("timeouts.registerSeconds", 1, 86_400), number("timeouts.loginSeconds", 1, 86_400),
                    flag("sessions.enabled") && timeout > 0, timeout, flag("sessions.allowOperators"),
                    flag("language.auto"), locale, flag("display.title"), flag("display.subtitle"),
                    flag("display.actionBar"), flag("display.chat"), label, number("display.chatReminderSeconds", 0, 86_400),
                    min, number("password.maxLength", min, 128),
                    number("limits.maxFailures", 1, 100), number("limits.cooldownMinutes", 1, 43_200),
                    flag("firstSpawn.enabled"), number("backup.intervalHours", 1, 8760),
                    number("backup.keep", 1, 10_000), flag("commands.aliases"),
                    flag("logging.detailed"), flag("ipHistory.showInLogs"),
                    number("ipHistory.retentionDays",0,365_000),
                    number("ipHistory.maxEntriesPerAccount",0,1_000_000));
        }
    }
}
