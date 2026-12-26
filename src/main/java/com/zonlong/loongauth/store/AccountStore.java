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
    void register(UUID uuid, String name, String hash, String inviteOrNull) throws SQLException;
    void markAuthenticated(UUID uuid) throws SQLException;
    boolean change(UUID uuid, String oldHash, String newHash) throws SQLException;
    void beginReset(UUID uuid, String rawCode, long expiresMillis) throws SQLException;
    boolean reset(UUID uuid, String rawCode, String newHash) throws SQLException;
    boolean delete(UUID uuid) throws SQLException;
    long count() throws SQLException;

    long invite(String name, String rawCode, long expiresMillis) throws SQLException;
    List<String> invitations() throws SQLException;
    boolean revoke(long id) throws SQLException;
    Path backup(int keep) throws IOException, SQLException;

    @Override
    void close() throws SQLException;
}
