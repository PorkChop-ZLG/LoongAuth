package com.zonlong.loongauth.store;

import java.util.UUID;

/** Internal authentication record. Never expose it in the public event API or command output. */
public record Account(UUID uuid, String name, String hash, boolean resetting) {
    @Override
    public String toString() {
        return "Account[uuid=" + uuid + ", name=" + name + ", resetting=" + resetting + "]";
    }
}
