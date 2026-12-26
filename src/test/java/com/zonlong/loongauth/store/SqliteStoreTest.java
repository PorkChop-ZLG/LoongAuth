package com.zonlong.loongauth.store;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.junit.jupiter.api.Assertions.*;

class SqliteStoreTest {
    private static final Clock NOW = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
    private static final long LATER = NOW.millis() + 60000;
    private static final UUID A = UUID.randomUUID();
    private static final UUID B = UUID.randomUUID();
    @TempDir Path directory;

    private SqliteStore store() throws Exception {
        return new SqliteStore(directory, NOW);
    }

    @Test
    void identitiesPersistAndNeverBindToNameAlone() throws Exception {
        try (var db = store()) {
            assertEquals(0, db.count());
            assertTrue(db.find(A, "Alice").isEmpty());
            db.register(A, "Alice", "fakeHash", null);
            assertThrows(IdentityConflictException.class, () -> db.find(A, "alice"));
            assertThrows(IdentityConflictException.class, () -> db.find(A, "Bob"));
            assertThrows(IdentityConflictException.class, () -> db.find(B, "Alice"));
            assertThrows(IdentityConflictException.class, () -> db.register(B, "ALICE", "test", null));
            assertThrows(IdentityConflictException.class, () -> db.register(A, "Alice", "other", null));
            db.markAuthenticated(A);
        }
        try (var db = store()) {
            Account account = db.find(A, "Alice").orElseThrow();
            assertEquals(account, db.byName("aLIce").orElseThrow());
            assertEquals("fakeHash", account.hash());
            assertFalse(account.toString().contains(account.hash()));
            assertFalse(db.change(A, "stale", "second"));
            assertTrue(db.change(A, "fakeHash", "second"));
            assertEquals("second", db.byName("alice").orElseThrow().hash());
            assertEquals(1, db.count());
            assertTrue(db.delete(A));
            assertFalse(db.delete(A));
            assertEquals(0, db.count());
        }
    }

    @Test
    void invitationRedemptionIsExactTransactionalAndSingleUse() throws Exception {
        try (var db = store()) {
            long id = db.invite("Artemis", "token1", LATER);
            db.invite("Artemis", "token2", LATER);
            assertEquals(2, db.invitations().size());
            assertFalse(db.invitations().toString().contains("token"));
            assertThrows(InvalidInviteException.class, () -> db.register(A, "Bob", "test", "token1"));
            assertThrows(InvalidInviteException.class, () -> db.register(A, "artemis", "test", "token1"));
            assertThrows(InvalidInviteException.class, () -> db.register(A, "Artemis", "test", "missing"));
            // Force the INSERT to fail after the invitation was checked out.
            assertThrows(SQLException.class, () -> db.register(A, "Artemis", "", "token1"));
            assertEquals(0, db.count());
            assertEquals(2, db.invitations().size());
            db.register(A, "Artemis", "valid", "token1");
            assertFalse(db.revoke(id));
            assertTrue(db.invitations().isEmpty());
            assertTrue(db.delete(A));
            assertThrows(InvalidInviteException.class, () -> db.register(A, "Artemis", "test", "token1"));
            assertThrows(InvalidInviteException.class, () -> db.register(A, "Artemis", "test", "token2"));
        }
    }

    @Test
    void revokedAndExpiredInvitationsAreRejectedAtDeadline() throws Exception {
        try (var db = store()) {
            long id = db.invite("Alice", "t1", LATER);
            assertTrue(db.revoke(id));
            assertFalse(db.revoke(id));
            assertThrows(InvalidInviteException.class, () -> db.register(A, "Alice", "h", "t1"));
            db.invite("Alice", "t2", LATER);
        }
        try (var db = new SqliteStore(directory, Clock.fixed(Instant.ofEpochMilli(LATER), ZoneOffset.UTC))) {
            assertTrue(db.invitations().isEmpty());
            assertThrows(InvalidInviteException.class, () -> db.register(A, "Alice", "h", "t2"));
            assertTrue(db.find(A, "Alice").isEmpty());
        }
    }

    @Test
    void onlyOneConcurrentRedemptionSucceeds() throws Exception {
        try (var first = store(); var second = store(); var executor = Executors.newFixedThreadPool(2)) {
            first.invite("Alice", "single", LATER);
            CountDownLatch start = new CountDownLatch(1);
            var x = executor.submit(() -> claim(first, start));
            var y = executor.submit(() -> claim(second, start));
            start.countDown();
            assertNotEquals(x.get(10, TimeUnit.SECONDS), y.get(10, TimeUnit.SECONDS));
            assertEquals(1, first.count());
            assertTrue(second.invitations().isEmpty());
        }
    }

    private static boolean claim(SqliteStore db, CountDownLatch start) throws Exception {
        start.await();
        try {
            db.register(A, "Alice", "hash", "single");
            return true;
        } catch (InvalidInviteException used) {
            return false;
        }
    }

    @Test
    void resetCannotReuseOrReenableOldPasswordOnExpiration() throws Exception {
        try (var db = store()) {
            db.register(A, "Alice", "h", null);
            db.register(B, "Bob", "b", null);
            db.beginReset(A, "reset1", LATER);
            assertTrue(db.find(A, "Alice").orElseThrow().resetting());
            assertFalse(db.reset(B, "reset1", "h2"));
            assertFalse(db.reset(A, "wrong", "h2"));
            assertFalse(db.change(A, "h", "next"));
            assertThrows(SQLException.class, () -> db.markAuthenticated(A));
            assertThrows(SQLException.class, () -> db.beginReset(UUID.randomUUID(), "none", LATER));
        }
        try (var db = new SqliteStore(directory, Clock.fixed(Instant.ofEpochMilli(LATER), ZoneOffset.UTC))) {
            assertFalse(db.reset(A, "reset1", "h2"));
            assertTrue(db.find(A, "Alice").orElseThrow().resetting());
            db.beginReset(A, "reset2", LATER + 1000);
            db.beginReset(A, "reset3", LATER + 1000);
            assertFalse(db.reset(A, "reset2", "h2"));
            assertTrue(db.reset(A, "reset3", "h2"));
            assertFalse(db.reset(A, "reset3", "h3"));
            assertEquals(new Account(A, "Alice", "h2", false), db.find(A, "Alice").orElseThrow());
        }
    }

    @Test
    void oneTimeCodesAreNeverWrittenInClear() throws Exception {
        try (var db = store()) {
            db.register(A, "Alice", "h", null);
            db.beginReset(A, "test-only-reset-token", LATER);
            db.invite("Bob", "test-only-invite-token", LATER);
        }
        String bytes = new String(Files.readAllBytes(directory.resolve("accounts.db")), StandardCharsets.ISO_8859_1);
        assertFalse(bytes.contains("test-only-reset-token"));
        assertFalse(bytes.contains("test-only-invite-token"));
    }

    @Test
    void snapshotsRestoreInUnicodePathAndRetentionLeavesOtherFilesAlone() throws Exception {
        directory = directory.resolve("世界 #1 O'Brien");
        Path latest;
        try (var db = store()) {
            db.register(A, "玩家", "h", null);
            Path old = db.backup(1);
            Path unrelated = Files.writeString(old.resolveSibling("notes.txt"), "keep");
            db.register(B, "Bob", "h", null);
            latest = db.backup(1);
            assertTrue(Files.isRegularFile(latest));
            assertFalse(Files.exists(old));
            assertTrue(Files.exists(unrelated));
            assertThrows(IllegalArgumentException.class, () -> db.backup(0));
            db.delete(A);
        }
        Files.delete(directory.resolve("accounts.db"));
        assertThrows(IOException.class, this::store);
        Files.copy(latest, directory.resolve("accounts.db"));
        try (var restored = store()) {
            assertEquals(2, restored.count());
            assertEquals(A, restored.byName("玩家").orElseThrow().uuid());
        }
    }

    @Test
    void snapshotFailureLeavesSourceUntouched() throws Exception {
        try (var db = store()) {
            db.register(A, "Alice", "h", null);
            Files.writeString(directory.resolve("backups"), "blocked");
            assertThrows(IOException.class, () -> db.backup(1));
            assertEquals(1, db.count());
        }
    }

    @Test
    void missingDatabaseIsNeverSilentlyRecreated() throws Exception {
        try (var db = store()) {
            db.register(A, "Alice", "h", null);
        }
        Path file = directory.resolve("accounts.db");
        Files.delete(file);
        assertThrows(IOException.class, this::store);
        assertFalse(Files.exists(file));
        Files.createFile(file);
        assertThrows(IOException.class, this::store);
        Files.writeString(file, "broken database");
        assertThrows(SQLException.class, this::store);
    }

    @Test
    void markerMismatchStopsActiveAndNewConnections() throws Exception {
        try (var db = store()) {
            Files.writeString(directory.resolve("accounts.initialized"), UUID.randomUUID().toString());
            assertThrows(SQLException.class, () -> db.find(A, "Alice"));
            assertThrows(SQLException.class, () -> db.register(A, "Alice", "h", null));
        }
        assertThrows(SQLException.class, this::store);
    }

    @Test
    void readOnlyDatabaseRefusesNewConnections() throws Exception {
        try (var db = store()) {
            db.register(A, "Alice", "h", null);
        }
        Path dbFile = directory.resolve("accounts.db");
        assumeTrue(dbFile.toFile().setReadOnly());
        try {
            assumeTrue(!Files.isWritable(dbFile), "File system or privileged user ignores write permissions");
            assertThrows(SQLException.class, () -> {
                try (var ignored = store()) {
                    fail("Read-only account database accepted at startup");
                }
            });
        } finally {
            assertTrue(dbFile.toFile().setWritable(true));
        }
    }

    @Test
    void futureSchemaIsRefused() throws Exception {
        try (var db = store()) {
            db.register(A, "Alice", "hash", null);
        }
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + directory.resolve("accounts.db"));
             var statement = connection.createStatement()) {
            statement.execute("PRAGMA user_version = 9001");
        }
        assertThrows(SQLException.class, this::store);
    }
}
