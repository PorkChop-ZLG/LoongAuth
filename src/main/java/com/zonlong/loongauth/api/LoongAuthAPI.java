package com.zonlong.loongauth.api;

import com.zonlong.loongauth.LoongAuth;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Query from the logical server thread. Database callbacks can complete off-thread. */
public final class LoongAuthAPI {
    private LoongAuthAPI() {}

    public static AuthState getAuthState(ServerPlayer player) { return LoongAuth.state(player); }
    public static boolean isAuthenticated(ServerPlayer player) { return getAuthState(player).allowed(); }
    public static boolean isPending(ServerPlayer player) {
        AuthState s = getAuthState(player);
        return s != AuthState.UNKNOWN && !s.allowed();
    }
    public static CompletionStage<Boolean> isRegistered(MinecraftServer server, UUID uuid, String name) {
        return LoongAuth.lookup(server, uuid, name);
    }
}
