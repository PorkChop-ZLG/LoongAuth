package com.zonlong.loongauth;

import com.google.common.net.InetAddresses;
import com.mojang.logging.LogUtils;
import com.zonlong.loongauth.api.AuthEvents.*;
import com.zonlong.loongauth.api.AuthState;
import com.zonlong.loongauth.config.Messages;
import com.zonlong.loongauth.config.Settings;
import com.zonlong.loongauth.guard.Guard;
import com.zonlong.loongauth.store.*;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.slf4j.Logger;
import static com.zonlong.loongauth.api.AuthState.*;

final class AuthServer {
    static final Logger LOG = LogUtils.getLogger();
    final MinecraftServer server;
    final boolean enabled, aliases;
    final Path spawnFile;
    final Sessions sessions = new Sessions();
    final PayloadAccess<ServerGamePacketListenerImpl> payloads;
    final Set<ServerGamePacketListenerImpl> kicked = Collections.newSetFromMap(
            new com.google.common.collect.MapMaker().weakKeys().makeMap());
    final Map<UUID, Login> online = new HashMap<>();
    // Server-thread only. Guard ticks never need to visit authenticated connections.
    final Set<Login> pending = new LinkedHashSet<>();
    final Admin admin;
    private final Path configDir, worldConfig, dataDir;
    private final ThreadPoolExecutor worker = new ThreadPoolExecutor(1,1,0,TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(64), Thread.ofPlatform().name("LoongAuth-DB").daemon().factory());
    private AccountStore database; // accessed on worker only
    private long nextBackup, nextPrune, nextHistoryPrune;
    private boolean started;
    boolean stopping;
    volatile Settings cfg;
    Messages lang;
    FirstSpawn firstSpawn;

    AuthServer(MinecraftServer server) {
        this.server = server;
        configDir = FMLPaths.CONFIGDIR.get().resolve("loongauth");
        Path root = server.isDedicatedServer() ? server.getServerDirectory() : server.getWorldPath(LevelResource.ROOT);
        worldConfig = server.isDedicatedServer() ? null : root.resolve("serverconfig/loongauth.toml");
        dataDir = root.resolve("loongauth");
        spawnFile = dataDir.resolve("first-spawn.json");
        try {
            settings(true);
        } catch (Exception ex) {
            throw new IllegalStateException("LoongAuth could not load configuration. Check " + configDir,ex);
        }
        enabled = !server.isDedicatedServer() ? cfg.guests() :
                cfg.mode().equals("ON") || (cfg.mode().equals("AUTO") && !server.usesAuthentication());
        payloads = new PayloadAccess<>(enabled);
        aliases = cfg.aliases();
        admin = new Admin(this);
        if (enabled && server.isDedicatedServer()) initialize();
        LOG.info("LoongAuth authentication {} for {}", enabled ? "enabled" : "disabled",
            server.isDedicatedServer() ? "dedicated server" : "LAN guests");
    }

    private void initialize() {
        started = true;
        submit(AccountStore::count).whenComplete((count,error) -> {
            if (error != null) LOG.error("LoongAuth storage unavailable at {}. Access denied until repaired ({})",
                    dataDir, cause(error).getClass().getSimpleName());
            else LOG.info("LoongAuth database ready, {} accounts",count);
        });
    }

    void settings(boolean initial) throws Exception {
        Settings candidate = initial ? Settings.load(configDir,worldConfig) : Settings.reload(configDir,worldConfig);
        Messages messages = Messages.load(configDir,candidate);
        FirstSpawn point = FirstSpawn.read(spawnFile);
        if (initial || candidate.retentionDays() != cfg.retentionDays()
                || candidate.maxEntriesPerAccount() != cfg.maxEntriesPerAccount()) nextHistoryPrune = 0;
        cfg = candidate;
        lang = messages;
        firstSpawn = point;
        sessions.restrict(candidate.sessions() ? candidate.timeoutMinutes() : 0);
        nextBackup = now() + candidate.intervalHours()*3600000L;
    }

    static long now() { return TimeUnit.NANOSECONDS.toMillis(System.nanoTime()); }
    static Throwable cause(Throwable t) {
        return t instanceof CompletionException && t.getCause() != null ? t.getCause() : t;
    }
    interface Query<T> { T run(AccountStore db) throws Exception; }

    <T> CompletableFuture<T> submit(Query<T> query) {
        var future = new CompletableFuture<T>();
        if (stopping || !enabled) return CompletableFuture.failedFuture(new IllegalStateException("No active store"));
        try {
            worker.execute(() -> {
                try {
                    if (database == null) database = new SqliteStore(dataDir);
                    future.complete(query.run(database));
                } catch (Exception | LinkageError ex) {
                    future.completeExceptionally(ex);
                }
            });
        } catch (RejectedExecutionException e) {
            future.completeExceptionally(e);
        }
        return future;
    }

    boolean owner(ServerPlayer p) {
        return !server.isDedicatedServer() && p.connection != null && p.connection.getConnection().isMemoryConnection()
                && server.isSingleplayerOwner(p.getGameProfile());
    }

    AuthState state(ServerPlayer p) {
        if (!enabled || owner(p) || p instanceof FakePlayer) return EXEMPT;
        Login l = online.get(p.getUUID());
        return l != null && l.player == p ? l.state : UNKNOWN;
    }

    void join(ServerPlayer p) {
        if (!enabled) return;
        if (state(p) == EXEMPT) {
            payloads.allow(p.connection);
            return;
        }
        if (!started) initialize();
        Login l = new Login(this,p);
        if (online.putIfAbsent(p.getUUID(),l) != null) {
            p.connection.disconnect(message(p,"duplicate"));
            return;
        }
        pending.add(l);
        l.check();
    }

    void respawn(ServerPlayer p) {
        Login l = online.get(p.getUUID());
        if (l == null || l.player.connection != p.connection) return;
        Guard.release(l.player);
        l.player = p;
        if (!l.state.allowed()) Guard.freeze(p);
    }

    void leave(ServerPlayer p) {
        payloads.revoke(p.connection);
        boolean forced = kicked.remove(p.connection);
        Login l = online.get(p.getUUID());
        if (l == null || l.player != p) return;
        online.remove(l.id);
        pending.remove(l);
        if (!l.closed && !l.state.allowed() && cfg.detailed()) l.log("disconnected while " + l.state);
        l.closed = true;
        Guard.release(p);
        if (l.state == AUTHENTICATED) {
            if (!forced && !l.noTicket && !stopping && l.canResume())
                sessions.issue(l.id,l.ip,now(),cfg.timeoutMinutes());
            NeoForge.EVENT_BUS.post(new PlayerLogoutEvent(p,stopping ? Exit.SHUTDOWN : Exit.DISCONNECT));
        }
    }

    void tick() {
        if (!enabled || stopping) return;
        if (!started && server.isPublished()) initialize();
        long time = now();
        if (!pending.isEmpty()) {
            // A disconnect during tick may synchronously remove its Login.
            for (Login l : List.copyOf(pending)) l.tick(time);
        }
        if (started && time >= nextHistoryPrune) {
            nextHistoryPrune = time + 86_400_000L;
            submit(db -> {
                Settings policy = cfg;
                db.pruneHistory(policy.retentionDays(),policy.maxEntriesPerAccount());
                return true;
            }).whenComplete((ok,error) -> {
                if (error != null) LOG.warn("IP history cleanup failed ({})",cause(error).getClass().getSimpleName());
            });
        }
        if (time >= nextPrune) {
            nextPrune = time + 60000;
            sessions.prune(time);
            admin.prune(time);
        }
        if (started && cfg.intervalHours()>0 && time >= nextBackup) {
            nextBackup = time + cfg.intervalHours()*3600000L;
            submit(db -> db.backup(cfg.keep())).whenComplete((path,error) -> {
                if (error != null) LOG.error("Automatic backup failed ({})", cause(error).getClass().getSimpleName());
                else LOG.info("Automatic backup saved to {}",path.getFileName());
            });
        }
    }

    void stop() {
        stopping = true;
        payloads.clear();
        for (Login l : List.copyOf(online.values())) leave(l.player);
        pending.clear();
        kicked.clear();
        worker.shutdown();
        try {
            if (!worker.awaitTermination(30,TimeUnit.SECONDS)) {
                worker.shutdownNow();
                LOG.error("Storage worker did not stop in time");
            } else if (database != null) database.close();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception ex) {
            LOG.error("Closing database failed ({})",ex.getClass().getSimpleName());
        }
    }

    Component message(ServerPlayer player, String key, Object... args) {
        return Component.literal(lang.text(player == null ? cfg.fallback() : player.getLanguage(),key,args));
    }
    void tell(ServerPlayer p,String key,Object... args) { p.sendSystemMessage(message(p,key,args)); }

    static String address(ServerPlayer p) {
        return p.connection.getRemoteAddress() instanceof InetSocketAddress socket && socket.getAddress() != null
                ? InetAddresses.toAddrString(socket.getAddress()) : "";
    }
}
