package com.zonlong.loongauth.api;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;

/** Logical server thread, NeoForge.EVENT_BUS. Use PlayerAuthenticatedEvent for all successful paths. */
public final class AuthEvents {
    private AuthEvents() {}
    public enum Reason { LOGIN, REGISTER, SESSION, RESET }
    public enum Exit { LOGOUT, DISCONNECT, ADMIN, SHUTDOWN }

    public abstract static class PlayerEvent extends Event {
        private final ServerPlayer player;
        protected PlayerEvent(ServerPlayer player) { this.player = player; }
        public ServerPlayer player() { return player; }
    }
    public static final class PlayerRegisterEvent extends PlayerEvent {
        public PlayerRegisterEvent(ServerPlayer p) { super(p); }
    }
    public static final class PlayerLoginEvent extends PlayerEvent {
        public PlayerLoginEvent(ServerPlayer p) { super(p); }
    }
    public static final class PlayerSessionRestoreEvent extends PlayerEvent {
        public PlayerSessionRestoreEvent(ServerPlayer p) { super(p); }
    }
    public static final class PlayerAuthenticatedEvent extends PlayerEvent {
        private final Reason reason;
        public PlayerAuthenticatedEvent(ServerPlayer p, Reason reason) { super(p); this.reason = reason; }
        public Reason reason() { return reason; }
    }
    public static final class PlayerLogoutEvent extends PlayerEvent {
        private final Exit reason;
        public PlayerLogoutEvent(ServerPlayer p, Exit reason) { super(p); this.reason = reason; }
        public Exit reason() { return reason; }
    }
}
