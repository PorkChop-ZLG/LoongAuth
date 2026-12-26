package com.zonlong.loongauth;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Owned by one logical server thread. All durations use a monotonic time source. */
final class Sessions {
    private record Ticket(String ip, long created, long expires) {}
    private record Origin(UUID id, String address) {}
    private record Limit(String name, int failures, long expires) {}
    private final Map<UUID,Ticket> tickets = new HashMap<>();
    private final Map<Origin,Limit> limits = new HashMap<>();

    void issue(UUID id, String ip, long now, int minutes) {
        tickets.remove(id);
        if (minutes > 0 && !ip.isBlank()) tickets.put(id, new Ticket(ip, now, now + minutes * 60000L));
    }

    boolean consume(UUID id, String ip, long now) {
        Ticket t = tickets.remove(id);
        return t != null && now < t.expires && t.ip.equals(ip);
    }

    void restrict(int minutes) {
        if (minutes == 0) tickets.clear();
        else tickets.replaceAll((id,t) -> new Ticket(t.ip, t.created, Math.min(t.expires,t.created+minutes*60000L)));
    }

    void revoke(UUID id) { tickets.remove(id); }
    void unlock(UUID id) { limits.keySet().removeIf(k -> k.id.equals(id)); }

    int failures(UUID id, String ip, long now) {
        Limit l = limits.get(new Origin(id,ip));
        return l == null || now >= l.expires ? 0 : l.failures;
    }

    boolean unlockName(String name) {
        // A pending invitation can reach its limit before there is any account to query.
        return limits.values().removeIf(l -> l.name.equalsIgnoreCase(name));
    }

    int fail(UUID id, String name, String ip, long now, int minutes) {
        int count = failures(id,ip,now) + 1;
        limits.put(new Origin(id,ip), new Limit(name,count,now+minutes*60000L));
        return count;
    }

    void prune(long now) {
        tickets.values().removeIf(t -> now >= t.expires);
        limits.values().removeIf(l -> now >= l.expires);
    }
}
