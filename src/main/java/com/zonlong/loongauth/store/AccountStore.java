package com.zonlong.loongauth.store;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Blocking operations for the database worker. Backend implementations must keep registration
 * and invitation redemption atomic. All expiration instants are Unix epoch milliseconds.
 */
public interface AccountStore extends AutoCloseable {
    /** Empty only if neither identifier exists. Conflicts throw IdentityConflictException. */
    Optional<Account> find(UUID uuid, String name) throws SQLException;
    Optional<Account> byName(String name) throws SQLException;

    /** The caller passes null only after an explicit open-registration policy decision. */
    default void register(UUID uuid, String name, String hash, String inviteOrNull) throws SQLException {
        register(uuid, name, hash, inviteOrNull, "", false, 0);
    }
    void register(UUID uuid, String name, String hash, String inviteOrNull, String ip,
                  boolean autoLogin, int maxAddresses) throws SQLException;
    default void markAuthenticated(UUID uuid) throws SQLException {
        markAuthenticated(uuid, "", 0);
    }
    void markAuthenticated(UUID uuid, String ip, int maxAddresses) throws SQLException;

    record Profile(UUID uuid, String name, boolean resetting, long created, long lastAuth,
                   long count, String registeredIp, String lastIp) {}
    record Entry(String label, long first, long last, long count) {}
    record Page(List<Entry> entries, boolean more) {}
    int PAGE_SIZE = 8;
    Profile profile(String name) throws SQLException;
    Page history(String name, int page) throws SQLException;
    Page lookup(String address, int page) throws SQLException;
    Page related(String name, int page) throws SQLException;
    void pruneHistory(int days, int maxAddresses) throws SQLException;
    boolean change(UUID uuid, String oldHash, String newHash) throws SQLException;
    void beginReset(UUID uuid, String rawCode, long expiresMillis) throws SQLException;
    boolean reset(UUID uuid, String rawCode, String newHash) throws SQLException;
    boolean resetAndAuthenticate(UUID uuid, String rawCode, String newHash, String ip, int maxAddresses) throws SQLException;
    boolean delete(UUID uuid) throws SQLException;
    long count() throws SQLException;

    long invite(String name, String rawCode, long expiresMillis) throws SQLException;
    List<String> invitations() throws SQLException;
    boolean revoke(long id) throws SQLException;
    Path backup(int keep) throws IOException, SQLException;

    @Override
    void close() throws SQLException;
}
