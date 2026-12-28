package com.zonlong.loongauth;

import com.google.common.collect.MapMaker;
import java.util.Collections;
import java.util.Set;

/**
 * One server's PLAY listeners. Netty can receive payloads before the join event and
 * must not consult the server-thread login table. A listener survives respawn but
 * never grants access to a new connection, even for the same account.
 */
final class PayloadAccess<C> {
    private final boolean enabled;
    private final Set<C> allowed = Collections.newSetFromMap(new MapMaker().weakKeys().makeMap());

    PayloadAccess(boolean enabled) {
        this.enabled = enabled;
    }

    boolean blocked(C connection) {
        return enabled && !allowed.contains(connection);
    }

    void allow(C connection) { allowed.add(connection); }
    void revoke(C connection) { allowed.remove(connection); }
    void clear() { allowed.clear(); }
}
