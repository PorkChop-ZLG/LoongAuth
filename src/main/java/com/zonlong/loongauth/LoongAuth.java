package com.zonlong.loongauth;

import com.zonlong.loongauth.api.AuthState;
import com.zonlong.loongauth.guard.Guard;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod("loongauth")
public final class LoongAuth {
    private static volatile AuthServer current;

    public LoongAuth() {
        var bus = NeoForge.EVENT_BUS;
        Guard.install(LoongAuth::restricted);
        bus.addListener((RegisterCommandsEvent e) -> AuthCommands.register(e.getDispatcher()));
        bus.addListener((ServerStartingEvent e) -> current = new AuthServer(e.getServer()));
        bus.addListener((ServerStoppingEvent e) -> {
            var s = get(e.getServer());
            if (s != null) s.stop();
        });
        bus.addListener((ServerStoppedEvent e) -> {
            if (get(e.getServer()) != null) current = null;
        });
        bus.addListener(EventPriority.HIGHEST, (PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && get(p.server) != null) current.join(p);
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && get(p.server) != null) current.leave(p);
        });
        bus.addListener((PlayerEvent.PlayerRespawnEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && get(p.server) != null) current.respawn(p);
        });
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && restricted(p)) Guard.freeze(p);
        });
        bus.addListener((ServerTickEvent.Post e) -> {
            if (get(e.getServer()) != null) current.tick();
        });
        bus.addListener(EventPriority.HIGHEST, (ServerChatEvent e) -> {
            if (restricted(e.getPlayer())) e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGHEST, (CommandEvent e) -> {
            var context = e.getParseResults().getContext();
            if (context.getSource().getEntity() instanceof ServerPlayer p && restricted(p)
                    && !(context.getCommand() instanceof AuthCommands)) {
                e.setCanceled(true);
                current.tell(p,"denied");
            }
        });
    }

    static AuthServer get(MinecraftServer server) {
        var s = current;
        return s != null && s.server == server ? s : null;
    }

    public static AuthState state(ServerPlayer p) {
        var s = get(p.server);
        if (s == null || !p.server.isSameThread()) return AuthState.UNKNOWN;
        return s.state(p);
    }

    private static boolean restricted(ServerPlayer p) {
        return !(p instanceof FakePlayer) && get(p.server) != null && !state(p).allowed();
    }

    public static CompletionStage<Boolean> lookup(MinecraftServer server, UUID id, String name) {
        var s = get(server);
        if (s == null || !server.isSameThread()) return CompletableFuture.failedFuture(new IllegalStateException("Inactive server"));
        return s.submit(db -> db.find(id,name).isPresent());
    }

    public static boolean rejectDuplicate(MinecraftServer server, UUID id, String name) {
        var s = get(server);
        return s != null && s.enabled && server.isSameThread()
            && (server.getPlayerList().getPlayer(id) != null || server.getPlayerList().getPlayerByName(name) != null);
    }

    public static boolean blockModdedPayload(MinecraftServer server, ServerGamePacketListenerImpl listener) {
        var s = get(server);
        return s != null && s.payloads.blocked(listener);
    }

    public static void kicked(ServerPlayer p) {
        var s = get(p.server);
        if (s != null && s.enabled && p.connection != null) s.kicked.add(p.connection);
    }
}
