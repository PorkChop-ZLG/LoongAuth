package com.zonlong.loongauth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PayloadAccessTest {
    @Test void connectionsAreBlockedUntilAllowedAndAgainAfterRevocation() {
        var access = new PayloadAccess<Object>(true);
        var connection = new Object();
        assertTrue(access.blocked(connection));
        access.allow(connection);
        assertFalse(access.blocked(connection));
        access.revoke(connection);
        assertTrue(access.blocked(connection));
    }

    @Test void equalButDistinctConnectionsDoNotShareAccess() {
        record Listener(int id) {}
        var access = new PayloadAccess<Listener>(true);
        var first = new Listener(1);
        var second = new Listener(1);
        access.allow(first);
        assertTrue(access.blocked(second));
        access.allow(second);
        access.revoke(first);
        assertFalse(access.blocked(second));
    }

    @Test void clearingOneServerRevokesOnlyItsOwnGrants() {
        var server = new PayloadAccess<Object>(true);
        var other = new PayloadAccess<Object>(true);
        var first = new Object();
        var second = new Object();
        server.allow(first);
        server.allow(second);
        assertTrue(other.blocked(first));
        other.allow(first);
        server.clear();
        assertTrue(server.blocked(first));
        assertTrue(server.blocked(second));
        assertFalse(other.blocked(first));
    }

    @Test void disabledAuthenticationNeverBlocksConnections() {
        var access = new PayloadAccess<Object>(false);
        var connection = new Object();
        assertFalse(access.blocked(connection));
        access.revoke(connection);
        assertFalse(access.blocked(connection));
    }
}
