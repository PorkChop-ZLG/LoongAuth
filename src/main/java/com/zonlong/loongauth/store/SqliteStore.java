package com.zonlong.loongauth.store;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.text.Normalizer;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * One connection per logical server, confined to its database worker.
 * No SQL credentials, raw one-time codes or password material are included in diagnostics.
 */
public final class SqliteStore implements AccountStore {
    private static final int SCHEMA = 2;
    private static final int APPLICATION_ID = 0x4c414431; // LAD1
    private static final String COLUMNS = "uuid,name,password_hash,reset_digest IS NOT NULL AS resetting";
    private final Connection db;
    private final Clock clock;
    private final Path file;
    private final Path marker;
    private final String databaseId;

    public SqliteStore(Path directory) throws IOException, SQLException {
        this(directory, Clock.systemUTC());
    }

    SqliteStore(Path directory, Clock clock) throws IOException, SQLException {
        this.clock = clock;
        Path root = directory.toAbsolutePath().normalize();
        Files.createDirectories(root);
        file = root.resolve("accounts.db");
        marker = root.resolve("accounts.initialized");
        boolean fresh = Files.notExists(file, LinkOption.NOFOLLOW_LINKS);
        if (fresh && (!Files.notExists(marker) || !Files.notExists(root.resolve("backups")))) {
            throw new IOException("Missing initialized accounts.db. Restore a verified backup before restarting.");
        }
        if (!fresh && (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || Files.size(file) == 0)) {
            throw new IOException("Invalid or empty accounts.db");
        }
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException ex) {
            throw new SQLException("SQLite driver unavailable", ex);
        }
        db = connect(file, fresh ? "rwc" : "rw");
        try {
            try (Statement statement = db.createStatement()) {
                statement.execute("PRAGMA busy_timeout = 5000");
                statement.execute("PRAGMA foreign_keys = ON");
                statement.execute("PRAGMA synchronous = FULL");
                statement.execute("PRAGMA trusted_schema = OFF");
            }
            if (fresh) {
                transaction(this::createSchema);
            }
            int version;
            try (Statement statement = db.createStatement()) {
                version = Integer.parseInt(scalar(statement, "PRAGMA user_version"));
            }
            if (version != 1 && version != SCHEMA) throw new SQLException("Unsupported account schema");
            databaseId = validate(db, version);
            // SQLite may fall back to read-only mode. Detect it before allowing any logins.
            update("UPDATE accounts SET last_auth_ms = last_auth_ms WHERE 0");
            if (Files.notExists(marker, LinkOption.NOFOLLOW_LINKS)) {
                Files.writeString(marker, databaseId, StandardOpenOption.CREATE_NEW);
            }
            ensurePresent();
            if (version == 1) {
                snapshot("before-v2-", 1);
                transaction(() -> {
                    upgradeSchema();
                    validate(db, SCHEMA);
                });
            }
        } catch (IOException | SQLException | RuntimeException ex) {
            try {
                db.close();
            } catch (SQLException closeFailure) {
                ex.addSuppressed(closeFailure);
            }
            throw ex;
        }
    }

    private static Connection connect(Path file, String mode) throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + file.toUri().toASCIIString() + "?mode=" + mode);
    }

    private void createSchema() throws SQLException {
        try (Statement schema = db.createStatement()) {
            schema.execute("PRAGMA application_id = " + APPLICATION_ID);
            schema.execute("CREATE TABLE metadata (database_id TEXT PRIMARY KEY NOT NULL)");
            schema.execute("""
                    CREATE TABLE accounts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        uuid TEXT NOT NULL UNIQUE,
                        name TEXT NOT NULL,
                        name_key TEXT NOT NULL UNIQUE,
                        password_hash TEXT NOT NULL CHECK (length(password_hash) > 0),
                        created_ms INTEGER NOT NULL,
                        last_auth_ms INTEGER,
                        reset_digest TEXT UNIQUE,
                        reset_expires_ms INTEGER,
                        CHECK ((reset_digest IS NULL) = (reset_expires_ms IS NULL))
                    )
                    """);
            schema.execute("""
                    CREATE TABLE invitations (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        name TEXT NOT NULL,
                        name_key TEXT NOT NULL,
                        digest TEXT NOT NULL UNIQUE,
                        expires_ms INTEGER NOT NULL,
                        status TEXT NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN','USED','REVOKED'))
                    )
                    """);
            schema.execute("CREATE INDEX invitations_by_name ON invitations (name_key, status)");
        }
        update("INSERT INTO metadata(database_id) VALUES (?)", UUID.randomUUID().toString());
        upgradeSchema();
    }

    private void upgradeSchema() throws SQLException {
        try (Statement schema = db.createStatement()) {
            schema.execute("ALTER TABLE accounts ADD COLUMN registered_ip TEXT");
            schema.execute("ALTER TABLE accounts ADD COLUMN last_ip TEXT");
            schema.execute("ALTER TABLE accounts ADD COLUMN auth_count INTEGER NOT NULL DEFAULT 0");
            schema.execute("""
                    CREATE TABLE ip_history (
                        uuid TEXT NOT NULL REFERENCES accounts(uuid) ON DELETE CASCADE,
                        ip TEXT NOT NULL, first_ms INTEGER NOT NULL, last_ms INTEGER NOT NULL,
                        uses INTEGER NOT NULL, PRIMARY KEY(uuid,ip)
                    ) WITHOUT ROWID
                    """);
            schema.execute("CREATE INDEX history_by_address ON ip_history(ip,uuid)");
            schema.execute("CREATE INDEX history_by_time ON ip_history(uuid,last_ms DESC,ip)");
            schema.execute("CREATE INDEX history_expiry ON ip_history(last_ms)");
            schema.execute("CREATE INDEX registered_by_address ON accounts(registered_ip)");
            schema.execute("CREATE INDEX last_by_address ON accounts(last_ip)");
            // Keep this UNION ungrouped so SQLite can push address and account filters into each index.
            // Queries deduplicate registration, last IP and rolling history after filtering.
            schema.execute("""
                    CREATE VIEW known_addresses AS
                    SELECT uuid,ip,last_ms AS seen FROM ip_history
                    UNION ALL SELECT uuid,registered_ip,created_ms FROM accounts WHERE registered_ip IS NOT NULL
                    UNION ALL SELECT uuid,last_ip,last_auth_ms FROM accounts WHERE last_ip IS NOT NULL
                    """);
            schema.execute("PRAGMA user_version = " + SCHEMA);
        }
    }

    private static String validate(Connection connection, int version) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            if (!Integer.toString(APPLICATION_ID).equals(scalar(statement, "PRAGMA application_id"))
                    || !Integer.toString(version).equals(scalar(statement, "PRAGMA user_version"))) {
                throw new SQLException("Unrecognized LoongAuth database or unsupported schema version");
            }
            if (!"ok".equals(scalar(statement, "PRAGMA quick_check"))) {
                throw new SQLException("Account database integrity check failed");
            }
            statement.execute("SELECT " + COLUMNS + ",name_key,created_ms,last_auth_ms,reset_expires_ms FROM accounts LIMIT 0");
            statement.execute("SELECT id,name,name_key,digest,expires_ms,status FROM invitations LIMIT 0");
            if (version == SCHEMA) {
                statement.execute("SELECT auth_count,registered_ip,last_ip FROM accounts LIMIT 0");
                statement.execute("SELECT uuid,ip,first_ms,last_ms,uses FROM ip_history LIMIT 0");
                statement.execute("SELECT uuid,ip,seen FROM known_addresses LIMIT 0");
            }
            String id = scalar(statement, "SELECT database_id FROM metadata");
            if (id == null || id.length() != 36) {
                throw new SQLException("Invalid account database identity");
            }
            return id;
        }
    }

    private static String scalar(Statement statement, String sql) throws SQLException {
        try (ResultSet rows = statement.executeQuery(sql)) {
            if (!rows.next()) {
                throw new SQLException("Missing database metadata");
            }
            String result = rows.getString(1);
            if (rows.next()) {
                throw new SQLException("Ambiguous database metadata");
            }
            return result;
        }
    }

    private void ensurePresent() throws SQLException {
        try {
            if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || Files.size(file) == 0
                    || !Files.isRegularFile(marker, LinkOption.NOFOLLOW_LINKS)
                    || Files.size(marker) != databaseId.length() || !databaseId.equals(Files.readString(marker))) {
                throw new SQLException("Account database or initialization marker missing or mismatched");
            }
        } catch (IOException ex) {
            throw new SQLException("Cannot verify account database files", ex);
        }
    }

    @Override
    public Optional<Account> find(UUID uuid, String name) throws SQLException {
        ensurePresent();
        try (PreparedStatement query = db.prepareStatement(
                "SELECT " + COLUMNS + " FROM accounts WHERE uuid=? OR name_key=?")) {
            query.setString(1, uuid.toString());
            query.setString(2, key(name));
            try (ResultSet rows = query.executeQuery()) {
                if (!rows.next()) {
                    return Optional.empty();
                }
                Account account = readAccount(rows);
                if (!uuid.equals(account.uuid()) || !name.equals(account.name()) || rows.next()) {
                    throw new IdentityConflictException();
                }
                return Optional.of(account);
            }
        }
    }

    @Override
    public Optional<Account> byName(String name) throws SQLException {
        ensurePresent();
        try (PreparedStatement query = db.prepareStatement(
                "SELECT " + COLUMNS + " FROM accounts WHERE name_key=?")) {
            query.setString(1, key(name));
            try (ResultSet rows = query.executeQuery()) {
                return rows.next() ? Optional.of(readAccount(rows)) : Optional.empty();
            }
        }
    }

    private static Account readAccount(ResultSet rows) throws SQLException {
        try {
            return new Account(UUID.fromString(rows.getString("uuid")), rows.getString("name"),
                    rows.getString("password_hash"), rows.getBoolean("resetting"));
        } catch (IllegalArgumentException ex) {
            throw new SQLException("Malformed stored account identity", ex);
        }
    }

    @Override
    public void register(UUID uuid, String name, String hash, String inviteOrNull, String ip,
                         boolean autoLogin, int maxAddresses) throws SQLException {
        ensurePresent();
        String nameKey = key(name);
        transaction(() -> {
            long now = clock.millis();
            if (inviteOrNull != null && update("""
                    UPDATE invitations SET status='USED'
                    WHERE digest=? AND name=? AND status='OPEN' AND expires_ms>?
                    """, digest("invite", inviteOrNull), name, now) != 1) {
                throw new InvalidInviteException();
            }
            if (find(uuid, name).isPresent()) {
                throw new IdentityConflictException();
            }
            update("INSERT INTO accounts(uuid,name,name_key,password_hash,created_ms,registered_ip) VALUES(?,?,?,?,?,?)",
                    uuid.toString(), name, nameKey, hash, now, ip.isEmpty() ? null : ip);
            if (autoLogin) recordSuccess(uuid, ip, maxAddresses);
            // Older unused invitations must not authorize a new claim after an administrator deletes the account.
            update("UPDATE invitations SET status='REVOKED' WHERE name_key=? AND status='OPEN'", nameKey);
        });
    }

    @Override
    public void markAuthenticated(UUID uuid, String ip, int maxAddresses) throws SQLException {
        ensurePresent();
        transaction(() -> recordSuccess(uuid, ip, maxAddresses));
    }

    private void recordSuccess(UUID uuid, String ip, int maxAddresses) throws SQLException {
        long now = clock.millis();
        String id = uuid.toString();
        if (update("""
                UPDATE accounts SET last_auth_ms=?, last_ip=?, auth_count=auth_count+1
                WHERE uuid=? AND reset_digest IS NULL
                """, now, ip.isEmpty() ? null : ip, id) != 1) {
            throw new SQLException("Account no longer available for authentication");
        }
        if (ip.isEmpty()) return;
        update("""
                INSERT INTO ip_history(uuid,ip,first_ms,last_ms,uses) VALUES(?,?,?,?,1)
                ON CONFLICT(uuid,ip) DO UPDATE SET last_ms=excluded.last_ms,uses=uses+1
                """, id, ip, now, now);
        if (maxAddresses > 0) update("""
                DELETE FROM ip_history WHERE uuid=? AND ip IN (
                    SELECT ip FROM ip_history WHERE uuid=? ORDER BY last_ms DESC,ip LIMIT -1 OFFSET ?
                )
                """, id, id, maxAddresses);
    }

    @Override
    public void pruneHistory(int days, int maxAddresses) throws SQLException {
        ensurePresent();
        transaction(() -> {
            if (days > 0) update("DELETE FROM ip_history WHERE last_ms < ?", clock.millis() - days * 86_400_000L);
            if (maxAddresses > 0) update("""
                    DELETE FROM ip_history WHERE (uuid,ip) IN (
                        SELECT uuid,ip FROM (
                            SELECT uuid,ip,row_number() OVER (PARTITION BY uuid ORDER BY last_ms DESC,ip) AS rn
                            FROM ip_history
                        ) WHERE rn>?
                    )
                    """, maxAddresses);
        });
    }

    @Override
    public Profile profile(String name) throws SQLException {
        ensurePresent();
        try (var query = db.prepareStatement("""
                SELECT uuid,name,reset_digest IS NOT NULL,created_ms,last_auth_ms,auth_count,registered_ip,last_ip
                FROM accounts WHERE name_key=?
                """)) {
            query.setString(1, key(name));
            try (var r = query.executeQuery()) {
                return !r.next() ? null : new Profile(UUID.fromString(r.getString(1)),r.getString(2),
                        r.getBoolean(3),r.getLong(4),r.getLong(5),r.getLong(6),r.getString(7),r.getString(8));
            }
        }
    }

    @Override
    public Page history(String name, int page) throws SQLException {
        return page("""
                SELECT ip,first_ms,last_ms,uses FROM ip_history
                WHERE uuid=(SELECT uuid FROM accounts WHERE name_key=?) ORDER BY last_ms DESC,ip
                """,key(name),page);
    }

    @Override
    public Page lookup(String address, int page) throws SQLException {
        return page("""
                SELECT a.name,0,max(k.seen),0 FROM known_addresses k JOIN accounts a USING(uuid)
                WHERE k.ip=? GROUP BY a.uuid ORDER BY 3 DESC,a.name
                """,address,page);
    }

    @Override
    public Page related(String name, int page) throws SQLException {
        return page("""
                WITH mine AS (
                    SELECT uuid,ip,max(seen) AS seen FROM known_addresses
                    WHERE uuid=(SELECT uuid FROM accounts WHERE name_key=?) GROUP BY uuid,ip
                ), other AS (
                    SELECT uuid,ip,max(seen) AS seen FROM known_addresses
                    WHERE ip IN (SELECT ip FROM mine) GROUP BY uuid,ip
                )
                SELECT a.name,0,max(min(mine.seen,other.seen)),count(*) AS shared
                FROM mine JOIN other ON mine.ip=other.ip AND mine.uuid<>other.uuid
                JOIN accounts a ON a.uuid=other.uuid
                GROUP BY a.uuid ORDER BY shared DESC,3 DESC,a.name
                """,key(name),page);
    }

    private Page page(String sql, String target, int page) throws SQLException {
        ensurePresent();
        if (page < 1) throw new IllegalArgumentException("Invalid page");
        try (var q = db.prepareStatement(sql + " LIMIT ? OFFSET ?")) {
            q.setString(1,target);
            q.setInt(2,PAGE_SIZE + 1);
            q.setLong(3,(page - 1L) * PAGE_SIZE);
            var rows = new java.util.ArrayList<Entry>();
            try (var r = q.executeQuery()) {
                while (r.next()) {
                    if (rows.size() == PAGE_SIZE) return new Page(List.copyOf(rows),true);
                    rows.add(new Entry(r.getString(1),r.getLong(2),r.getLong(3),r.getLong(4)));
                }
            }
            return new Page(List.copyOf(rows),false);
        }
    }

    @Override
    public boolean change(UUID uuid, String oldHash, String newHash) throws SQLException {
        ensurePresent();
        return update("UPDATE accounts SET password_hash=? WHERE uuid=? AND password_hash=? AND reset_digest IS NULL",
                newHash, uuid.toString(), oldHash) == 1;
    }

    @Override
    public void beginReset(UUID uuid, String rawCode, long expiresMillis) throws SQLException {
        ensurePresent();
        if (expiresMillis <= clock.millis() || update(
                "UPDATE accounts SET reset_digest=?,reset_expires_ms=? WHERE uuid=?",
                digest("reset", rawCode), expiresMillis, uuid.toString()) != 1) {
            throw new SQLException("Unable to start account reset");
        }
    }

    @Override
    public boolean reset(UUID uuid, String rawCode, String newHash) throws SQLException {
        ensurePresent();
        // An expired reset requires reissue. It must never re-enable the old password.
        return update("""
                UPDATE accounts SET password_hash=?,reset_digest=NULL,reset_expires_ms=NULL
                WHERE uuid=? AND reset_digest=? AND reset_expires_ms>?
                """, newHash, uuid.toString(), digest("reset", rawCode), clock.millis()) == 1;
    }

    @Override
    public boolean resetAndAuthenticate(UUID uuid, String rawCode, String hash, String ip, int maxAddresses)
            throws SQLException {
        boolean[] changed = {false};
        transaction(() -> {
            changed[0] = reset(uuid,rawCode,hash);
            if (changed[0]) recordSuccess(uuid,ip,maxAddresses);
        });
        return changed[0];
    }

    @Override
    public boolean delete(UUID uuid) throws SQLException {
        ensurePresent();
        return update("DELETE FROM accounts WHERE uuid=?", uuid.toString()) == 1;
    }

    @Override
    public long count() throws SQLException {
        ensurePresent();
        try (Statement query = db.createStatement()) {
            return Long.parseLong(scalar(query, "SELECT COUNT(*) FROM accounts"));
        }
    }

    @Override
    public long invite(String name, String rawCode, long expiresMillis) throws SQLException {
        ensurePresent();
        if (expiresMillis <= clock.millis() || byName(name).isPresent()) {
            throw new SQLException("Cannot issue this invitation");
        }
        update("DELETE FROM invitations WHERE expires_ms<=?", clock.millis());
        update("INSERT INTO invitations(name,name_key,digest,expires_ms) VALUES (?,?,?,?)",
                name, key(name), digest("invite", rawCode), expiresMillis);
        try (Statement query = db.createStatement()) {
            return Long.parseLong(scalar(query, "SELECT last_insert_rowid()"));
        }
    }

    @Override
    public List<String> invitations() throws SQLException {
        ensurePresent();
        try (PreparedStatement query = db.prepareStatement("""
                SELECT id,name,expires_ms FROM invitations WHERE status='OPEN' AND expires_ms>? ORDER BY id
                """)) {
            query.setLong(1, clock.millis());
            try (ResultSet rows = query.executeQuery()) {
                var items = new java.util.ArrayList<String>();
                while (rows.next()) {
                    items.add("#" + rows.getLong(1) + " " + rows.getString(2) + " " + Instant.ofEpochMilli(rows.getLong(3)));
                }
                return List.copyOf(items);
            }
        }
    }

    @Override
    public boolean revoke(long id) throws SQLException {
        ensurePresent();
        return update("UPDATE invitations SET status='REVOKED' WHERE id=? AND status='OPEN' AND expires_ms>?",
                id, clock.millis()) == 1;
    }

    @Override
    public Path backup(int keep) throws IOException, SQLException {
        if (keep < 1) {
            throw new IllegalArgumentException("Retain at least one backup");
        }
        ensurePresent();
        Path snapshot = snapshot("accounts-", SCHEMA);
        Path backups = snapshot.getParent();
        pruneBackups(backups, snapshot, keep);
        return snapshot;
    }

    private Path snapshot(String prefix, int version) throws IOException, SQLException {
        Path backups = Files.createDirectories(file.resolveSibling("backups"));
        Path temp = Files.createTempFile(backups, "accounts-", ".partial");
        Path snapshot = backups.resolve(prefix + clock.millis() + "-" + UUID.randomUUID() + ".db");
        try {
            // VACUUM INTO includes committed pages even when SQLite is operating in WAL mode.
            try (PreparedStatement copy = db.prepareStatement("VACUUM INTO ?")) {
                copy.setString(1, temp.toString());
                copy.execute();
            }
            try (Connection check = connect(temp, "ro")) {
                if (!databaseId.equals(validate(check, version))) {
                    throw new SQLException("Backup identity mismatch");
                }
            }
            Files.move(temp, snapshot);
        } finally {
            Files.deleteIfExists(temp);
        }

        return snapshot;
    }

    private static void pruneBackups(Path backups, Path snapshot, int keep) throws IOException {
        // Do not prune other tools' files, or the new snapshot if the system clock moved backwards.
        try (var listing = Files.list(backups)) {
            List<Path> obsolete = listing.filter(p -> !p.equals(snapshot))
                    .filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS))
                    .filter(p -> p.getFileName().toString().matches("accounts-[0-9]+-[a-f0-9-]{36}[.]db"))
                    .sorted(Comparator.reverseOrder()).skip(keep - 1L).toList();
            for (Path old : obsolete) {
                Files.deleteIfExists(old);
            }
        }
    }

    private int update(String sql, Object... values) throws SQLException {
        try (PreparedStatement statement = db.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) {
                statement.setObject(i + 1, values[i]);
            }
            return statement.executeUpdate();
        }
    }

    private void transaction(SqlWork action) throws SQLException {
        db.setAutoCommit(false);
        try {
            action.run();
            db.commit();
        } catch (SQLException | RuntimeException ex) {
            try {
                db.rollback();
            } catch (SQLException rollbackFailure) {
                ex.addSuppressed(rollbackFailure);
                // Do not risk an implicit commit when restoring auto-commit after a failed rollback.
                db.close();
            }
            throw ex;
        } finally {
            if (!db.isClosed()) {
                db.setAutoCommit(true);
            }
        }
    }

    private static String key(String name) {
        if (name == null || name.isBlank() || name.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Invalid player name");
        }
        return Normalizer.normalize(name, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
    }

    /** The caller generates independent high-entropy random codes. Passwords use a separate slow KDF. */
    private static String digest(String purpose, String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Missing one-time code");
        }
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            sha256.update(purpose.getBytes(StandardCharsets.US_ASCII));
            sha256.update((byte) 0);
            return HexFormat.of().formatHex(sha256.digest(code.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @Override
    public void close() throws SQLException {
        db.close();
    }

    @FunctionalInterface
    private interface SqlWork {
        void run() throws SQLException;
    }
}
