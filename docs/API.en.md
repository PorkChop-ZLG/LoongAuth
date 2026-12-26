# LoongAuth authentication API

[简体中文](API.md) · [Queries](../src/main/java/com/zonlong/loongauth/api/LoongAuthAPI.java) · [States](../src/main/java/com/zonlong/loongauth/api/AuthState.java) · [Events](../src/main/java/com/zonlong/loongauth/api/AuthEvents.java)

For LoongAuth 1.0.0 on Minecraft 1.21.1 with NeoForge and Java 21. Public types live in `com.zonlong.loongauth.api`. Query on the logical server thread and check the current player again when executing a skill or granting a reward. Avoid caching access by UUID.

## Optional integration

Build LoongAuth, copy the resulting JAR to the consuming project’s `libs/` directory and add this Groovy dependency to that project. Keep LoongAuth and its embedded libraries out of your own JAR.

```groovy
dependencies {
    compileOnly files('libs/loongauth-1.0.0.jar')
}
```

Put LoongAuth in the test server’s `mods/` folder for integration testing. Remove it to check the optional path. For LAN testing, install it on the host. Guests do not need it. If your feature requires LoongAuth, declare a required dependency and remove the example’s fallback for absent installations.

## Queries

| Call | Contract |
| --- | --- |
| `getAuthState(player)` | Returns `AuthState`. Calls off the server thread, missing servers and unmatched connections can yield `UNKNOWN`. |
| `isAuthenticated(player)` | True only for `AUTHENTICATED` or `EXEMPT`. Use this to allow gameplay. |
| `isPending(player)` | True during lookup, waiting and verification. It also returns false for `UNKNOWN`, so never grant access by negating it. |
| `isRegistered(server, uuid, name)` | Returns `CompletionStage<Boolean>`. Works for offline accounts. Supply the exact case-sensitive name. False means the database confirmed no account matched. |

`CHECKING` means an account lookup is running. `PENDING_REGISTER`, `PENDING_LOGIN` and `PENDING_RESET` wait for registration, login and password reset respectively. `AUTHENTICATING` means a submission is being checked. `EXEMPT` covers the local owner, NeoForge fake players and servers where the current policy disables authentication. Filter fake players separately for real-player rewards.

Identity conflicts, storage errors, disabled authentication, unavailable services or calls from the wrong thread can complete the lookup exceptionally. Show an unavailable state on failure. Never block the server thread with `get()` or `join()`. Registration alone does not authorize the current connection.

## Event order

These nested classes of `AuthEvents` are posted to `NeoForge.EVENT_BUS` on the logical server thread. Each exposes `player()`. Authentication and logout events also expose `reason()`.

| Flow | Events in order |
| --- | --- |
| Automatic login after registration | `PlayerRegisterEvent` → first spawn handling → `PlayerAuthenticatedEvent(REGISTER)` |
| Manual login required after registration | Only `PlayerRegisterEvent` at registration. First spawn handling precedes waiting for a password. |
| Password login | `PlayerLoginEvent` → `PlayerAuthenticatedEvent(LOGIN)` |
| Reconnect with session | `PlayerSessionRestoreEvent` → `PlayerAuthenticatedEvent(SESSION)` |
| Completed password reset | `PlayerAuthenticatedEvent(RESET)` |
| Authenticated player leaves the authenticated state | `PlayerLogoutEvent` with `LOGOUT`, `ADMIN`, `DISCONNECT` or `SHUTDOWN` |

Registration fires after the account has been saved. Restrictions can still apply then. Completion follows prompt cleanup and removal of restrictions. Each subsequent login fires a new completion event. Handle exempt players at join. Pending players who leave do not receive the authentication logout event. Use NeoForge’s own leave event for general connection cleanup.

## Example for a story, skill checks and account lookup

Save this as `StoryGate.java` in your mod and add your package declaration. Call `StoryGate.install(Story::startIfNeeded)` once during initialization, substituting your own story method. A normal-priority join listener lets LoongAuth establish state first. Only the separate `AuthBridge` class directly uses the optional API.

```java
import com.zonlong.loongauth.api.AuthEvents;
import com.zonlong.loongauth.api.LoongAuthAPI;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public final class StoryGate {
    private static final boolean INSTALLED = ModList.get().isLoaded("loongauth");

    public static boolean canUseSkill(ServerPlayer player) {
        if (!player.server.isSameThread() || player.hasDisconnected()) return false;
        if (player.server.getPlayerList().getPlayer(player.getUUID()) != player) return false;
        return !INSTALLED || AuthBridge.allowed(player);
    }

    public static void install(Consumer<ServerPlayer> startIfNeeded) {
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL,
            (PlayerEvent.PlayerLoggedInEvent event) -> {
                if (event.getEntity() instanceof ServerPlayer player && canUseSkill(player)) {
                    startIfNeeded.accept(player);
                }
            });
        if (INSTALLED) AuthBridge.listen(startIfNeeded);
    }
}

final class AuthBridge {
    static boolean allowed(ServerPlayer player) {
        return LoongAuthAPI.isAuthenticated(player);
    }

    static void listen(Consumer<ServerPlayer> startIfNeeded) {
        NeoForge.EVENT_BUS.addListener((AuthEvents.PlayerAuthenticatedEvent event) -> {
            ServerPlayer player = event.player();
            if (StoryGate.canUseSkill(player)) startIfNeeded.accept(player);
        });
    }

    static void showAccountStatus(ServerPlayer player, Consumer<Boolean> show,
                                  Consumer<Throwable> unavailable) {
        var server = player.server;
        UUID id = player.getUUID();
        String name = player.getGameProfile().getName();
        LoongAuthAPI.isRegistered(server, id, name).whenCompleteAsync((found, failure) -> {
            if (server.getPlayerList().getPlayer(id) != player || player.hasDisconnected()) return;
            if (failure != null) unavailable.accept(failure);
            else show.accept(found);
        }, server);
    }
}
```

- Check `StoryGate.canUseSkill(player)` in the server-side skill handler. Return on failure and repeat the check when delayed work runs. The sample keeps existing gameplay available on servers without LoongAuth.
- Call `AuthBridge.showAccountStatus` only when the mod is present and the player is online. Supply separate display and failure handlers. The server executor returns the callback to the server thread. It discards stale player objects after a reconnect or respawn.
- Grant first-time rewards only through `startIfNeeded`. Check a persistent quest or claim flag in your own world data. Use the same progress key for reconnects and repeated logins. Plan recovery for interrupted item grants or failed saves in your own reward system.

Test with LoongAuth absent, a LAN host, registration requiring manual login, session restoration and a fresh login after `/logout`. A first-time story should start once. Skills should lock immediately on logout.
