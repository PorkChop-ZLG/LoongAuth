package com.zonlong.loongauth.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class SettingsTest {
    @TempDir Path dir;

    @Test
    void firstRunDefaultsAndNoCrossWorldContamination() throws IOException {
        Path global = dir.resolve("config/loongauth");
        Path world = dir.resolve("world-a/serverconfig/loongauth.toml");
        Settings defaults = Settings.load(global, null);
        assertTrue(Files.exists(global.resolve("config.toml")));
        assertFalse(Files.exists(world));
        assertEquals("AUTO", defaults.mode());
        assertTrue(defaults.guests());
        assertEquals("OPEN", defaults.registration());
        assertEquals(24, defaults.inviteHours());
        assertTrue(defaults.autoLogin());
        assertEquals(300, defaults.registerSeconds());
        assertEquals(300, defaults.loginSeconds());
        assertTrue(defaults.sessions());
        assertFalse(defaults.allowOperators());
        assertEquals(10, defaults.timeoutMinutes());
        assertTrue(defaults.title() && defaults.subtitle() && defaults.actionBar() && defaults.chat());
        assertFalse(defaults.firstSpawn());
        assertEquals("en_us", defaults.fallback());
        assertEquals(defaults, Settings.load(global, world));
        assertTrue(Files.exists(world));

        Files.writeString(world, """
                [registration]
                mode = "invite"
                [sessions]
                enabled = true
                timeoutMinutes = 4
                """);
        Settings a = Settings.load(global, world);
        assertEquals("INVITE", a.registration());
        assertTrue(a.sessions());
        assertEquals(4, a.timeoutMinutes());
        assertEquals(defaults, Settings.load(global, dir.resolve("world-b/serverconfig/loongauth.toml")));
        assertEquals(defaults, Settings.load(global, null));
    }

    @Test
    void reloadRequiresExistingFiles() throws IOException {
        Path world = dir.resolve("world.toml");
        assertThrows(IOException.class, () -> Settings.reload(dir, null));
        assertFalse(Files.exists(dir.resolve("config.toml")));
        Settings first = Settings.load(dir, null);
        assertThrows(IOException.class, () -> Settings.reload(dir, world));
        assertFalse(Files.exists(world));
        assertEquals(first, Settings.reload(dir, null));
    }

    @Test
    void sparseWorldChangesOnlyNamedKeys() throws IOException {
        Path world = dir.resolve("lan.toml");
        Files.writeString(dir.resolve("config.toml"), """
                server.mode = "on"
                registration.mode = "CLOSED"
                sessions.enabled = true
                language.fallback = "zh-TW"
                commands.aliases = false
                """);
        Files.writeString(world, "sessions.timeoutMinutes = 0\nlan.authenticateGuests = false\n");
        Settings snapshot = Settings.load(dir, world);
        assertEquals("ON", snapshot.mode());
        assertEquals("CLOSED", snapshot.registration());
        assertFalse(snapshot.guests());
        assertFalse(snapshot.sessions());
        assertFalse(snapshot.aliases());
        assertEquals("zh_tw", snapshot.fallback());
        assertEquals(5, snapshot.maxFailures());
        assertTrue(Settings.load(dir, null).sessions());
        assertEquals(0, snapshot.timeoutMinutes());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "", "server.mode = \"ON\"", "registration.mode = \"CLOSED\"",
            "server.mode = \"ON\"\nregistration.mode = \"INVTIE\"",
            "server.mode = \"MAYBE\"\nregistration.mode = \"OPEN\"",
            "server.mode = \"ON\"\nregistration.mode = \"OPEN\"\n[",
            "server.mode = \"ON\"\nregistration.mode = \"OPEN\"\n[sessions]\nenabled = \"no\""
    })
    void brokenBaseCannotSilentlyOpenRegistration(String badConfig) throws IOException {
        Files.writeString(dir.resolve("config.toml"), badConfig);
        assertThrows(IOException.class, () -> Settings.load(dir, null));
        assertEquals(badConfig, Files.readString(dir.resolve("config.toml")));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "sessions.timeoutMinutes = -1", "sessions.timeoutMinutes = 4294967297",
            "lan.authenticateGuests = 1", "loginTimeoutSeconds = 30", "display = true",
            "password.minLength = 12\npassword.maxLength = 8", "timeouts.registerSeconds = 0",
            "registration.inviteHours = 0", "language.fallback = \"../invalid\"", "backup.keep = 0",
            "backup.intervalHours = 1.5", "registration.mode = \"other\""
    })
    void badWorldFileDoesNotInvalidatePreviouslyLoadedSnapshot(String badConfig) throws IOException {
        Path world = dir.resolve("lan.toml");
        Files.writeString(world, "registration.mode = \"CLOSED\"");
        Settings previous = Settings.load(dir, world);
        Files.writeString(world, badConfig);
        assertThrows(IOException.class, () -> Settings.load(dir, world));
        assertEquals("CLOSED", previous.registration());
    }
}
