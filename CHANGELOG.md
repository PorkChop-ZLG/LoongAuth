# 更新日志 · Changelog

## 1.1.1 · 未发布 / Unreleased

- 启用认证时，玩家完成登录前会拦截游戏阶段发往服务端的 NeoForge 模组自定义消息。登录后放行，登出后重新拦截。无需新增配置。感谢 [@wuhanhao456](https://github.com/wuhanhao456) 贡献 [#1](https://github.com/PorkChop-ZLG/LoongAuth/pull/1)。
- With authentication enabled, LoongAuth blocks serverbound NeoForge mod payloads during play until the player signs in. Signing out restores the restriction. No new configuration is required. Thanks to [@wuhanhao456](https://github.com/wuhanhao456) for [#1](https://github.com/PorkChop-ZLG/LoongAuth/pull/1).

## 1.1.0 · 未发布 / Unreleased

### 更新

- 新装默认给注册和登录各 5 分钟，普通玩家同地址免密重连 10 分钟，OP 默认排除。升级保留已有设置。
- 聊天指令可点击填入前缀，三种语言分别提供标题、提示和分色倒计时。每 tick 只检查待认证玩家。
- 新增精简与详细认证日志、账号认证统计和 `ip`、`iphistory`、`iplookup`、`alts` 查询。默认不在 LoongAuth 认证日志显示地址。
- 账号库自动备份并升级到版本 2，保留 LoongAuth 1.0 账号。启用认证时记录 IP，升级前请阅读[保留和回退说明](docs/服主手册.md)。

### Changes

- New installs allow five minutes for registration and login, with ten-minute same-address reconnects for non-operators. Existing values take precedence.
- Clickable command hints, localized countdowns and delayed verification feedback. Only pending players receive authentication ticks.
- Added optional detailed logs, account counters and the `ip`, `iphistory`, `iplookup` and `alts` queries. Authentication logs omit addresses by default.
- The automatic schema upgrade creates a verified backup and keeps LoongAuth 1.0 accounts. Authentication stores IPs. Review [retention and rollback](docs/Setup.md) before upgrading.

## 1.0.0

### 新增

- 将 AuthShield 标记为不兼容模组，避免两套登录指令同时生效。
- 支持独立服和局域网。房主直接游玩，访客无须安装 LoongAuth。
- 提供自由注册、关闭注册、绑定玩家名的一次性邀请码，以及改密、登出、重置和注销命令。
- 等待认证时原地冻结，允许转头。支持简中、繁中和英文大标题、快捷栏倒计时及聊天提示。
- 登录成功时清除提示并还原标题动画。直接断开后，旧文字在客户端 HUD 恢复更新后最多保留 20 tick，动画设置仍可能延续。
- 支持限时免密重连和首次注册出生点，两者默认关闭。
- 使用 SQLite 保存账户和 Argon2id 密码校验记录，支持定期和手动备份。提供供其他模组查询的认证 API 和服务端事件。

**老服升级提醒**　首次启动默认开放注册。旧密码不会导入。先限制外部访问，按照[服主手册](docs/服主手册.md)设置邀请注册，再让原玩家认领账号。

### Added

- Declared AuthShield incompatible to prevent conflicting login commands.
- Server-side login for dedicated servers and LAN guests. The local host is exempt.
- Open, closed and invite-only registration, password changes, in-place logout, account resets and removal.
- Movement and interaction limits while waiting, with titles, countdowns and chat prompts in English, Simplified Chinese and Traditional Chinese.
- Title cleanup and animation reset on authentication. After an abrupt disconnect, old text can linger for up to 20 advancing HUD ticks and animation settings may persist.
- Optional timed reconnects and a first-registration spawn point, both disabled by default.
- SQLite account storage, Argon2id password hashing, scheduled and manual backups, and server-side integration events and queries.

**Existing servers**　Registration starts open and previous passwords are not imported. Restrict access and follow the [invite-only setup guide](docs/Setup.md) before admitting returning players.
