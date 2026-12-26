# LoongAuth 认证 API

[English](API.en.md) · [查询接口](../src/main/java/com/zonlong/loongauth/api/LoongAuthAPI.java) · [状态](../src/main/java/com/zonlong/loongauth/api/AuthState.java) · [事件](../src/main/java/com/zonlong/loongauth/api/AuthEvents.java)

适用于 LoongAuth 1.1.0、Minecraft 1.21.1、NeoForge 21.1.236 起及 Java 21。公共类型都在 `com.zonlong.loongauth.api`。从逻辑服务端线程查询，每次实际使用技能或发放奖励前检查当前玩家。不要把认证结果长期缓存在 UUID 上。

## 接入方式

将 LoongAuth 作为编译期可选依赖。可以先从源码构建，再将生成的 JAR 放到下游工程的 `libs/`，在下游的 Groovy 构建脚本中添加以下声明。不要将 LoongAuth 或其数据库驱动重复打入自己的模组。

```groovy
dependencies {
    compileOnly files('libs/loongauth-1.1.0.jar')
}
```

在测试服务器的 `mods/` 目录中安装 LoongAuth 验证联动，再移除它检查可选路径。房主测试局域网时安装在房主端。访客无需安装。若你的玩法必须依赖认证，请声明强制依赖并删除示例中的缺席放行分支。

## 四个查询

| 调用 | 返回值及用途 |
| --- | --- |
| `getAuthState(player)` | 返回 `AuthState`。不在逻辑服务端线程、服务器未就绪或找不到匹配连接时可能返回 `UNKNOWN`。 |
| `isAuthenticated(player)` | 仅 `AUTHENTICATED` 和 `EXEMPT` 为真。玩法放行用此方法。 |
| `isPending(player)` | 查库、等待或验证时为真。`UNKNOWN` 也会返回假，切勿用它的反值放行。 |
| `isRegistered(server, uuid, name)` | 返回 `CompletionStage<Boolean>`，可查离线账户。使用原始名称及准确大小写。仅数据库确认无匹配账户才返回假。 |

`CHECKING` 表示查库中。`PENDING_REGISTER`、`PENDING_LOGIN`、`PENDING_RESET` 分别等待注册、登录、重置。`AUTHENTICATING` 表示提交后正在验证。`EXEMPT` 包括本地房主、NeoForge 模拟玩家和按当前策略关闭认证的情况。若奖励仅限真实玩家，请另行过滤模拟玩家。

身份冲突、存储异常、认证关闭、服务不可用或线程错误可能使异步查询异常完成。将未知结果显示为不可用，保留失败分支。禁止在服务器线程用 `join()` 或 `get()` 等待结果。账户存在也不能证明当前连接已登录。

## 事件顺序

以下事件是 `AuthEvents` 的嵌套类，在逻辑服务端线程通过 `NeoForge.EVENT_BUS` 发布。所有事件均通过 `player()` 取玩家。完成与登出事件通过 `reason()` 取原因。

| 情况 | 事件顺序 |
| --- | --- |
| 注册并自动登录 | `PlayerRegisterEvent` → 首次出生点处理 → `PlayerAuthenticatedEvent(REGISTER)` |
| 关闭自动登录 | 注册时仅发 `PlayerRegisterEvent`，首次出生点处理后等待手动登录 |
| 密码登录 | `PlayerLoginEvent` → `PlayerAuthenticatedEvent(LOGIN)` |
| 免密重连 | `PlayerSessionRestoreEvent` → `PlayerAuthenticatedEvent(SESSION)` |
| 完成密码重置 | `PlayerAuthenticatedEvent(RESET)` |
| 已认证玩家退出认证状态 | `PlayerLogoutEvent`，原因为 `LOGOUT`、`ADMIN`、`DISCONNECT` 或 `SHUTDOWN` |

注册事件发生时账户已经写入，玩家仍可能受限。完成事件触发前已经清理本模组的提示并解除冻结。每次重新放行都会再次触发完成事件。房主等豁免玩家直接通过进服查询。等待中的玩家离服不会触发认证登出事件，清理通用连接资源还要监听 NeoForge 原生离服事件。

## 首次剧情、技能检查与异步查询示例

把以下代码保存为下游工程的 `StoryGate.java`，按工程需要添加包名。只在初始化时调用一次 `StoryGate.install(Story::startIfNeeded)`，传入你自己的剧情方法。按普通优先级处理原生进服事件，使 LoongAuth 先建立连接状态。所有直接引用可选 API 的方法都在单独的 `AuthBridge` 类中。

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

- 在服务端技能处理器里检查 `StoryGate.canUseSkill(player)`。失败就直接返回。延迟任务执行时重新检查。该示例允许没有安装 LoongAuth 的服务器沿用原玩法。
- 在模组存在且玩家在线时调用 `AuthBridge.showAccountStatus`，传入展示结果和失败处理函数。示例用 `server` 将回调送回服务端线程，并丢弃重连或重生前的旧玩家对象。
- 首次奖励只从 `startIfNeeded` 这一处处理，先查下游存档中持久化的任务或领取标记。用同一个进度键覆盖重连与再次登录。涉及物品发放时，在下游处理保存失败与发放中断的恢复，避免事件重放导致重复领取。

建议用未装模组、本地房主、注册后手动登录、免密重连以及 `/logout` 再登录这几条路径回归。首次剧情只开始一次，主动登出后技能应立即锁定。
