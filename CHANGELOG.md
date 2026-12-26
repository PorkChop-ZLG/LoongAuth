# 更新日志 · Changelog

## 1.0.0 · 未发布 / Unreleased

### 新增

- 支持独立服和局域网。房主直接游玩，访客无须安装 LoongAuth。
- 提供自由注册、关闭注册、绑定玩家名的一次性邀请码，以及改密、登出、重置和注销命令。
- 等待认证时原地冻结，允许转头。支持简中、繁中和英文大标题、快捷栏倒计时及聊天提示。
- 登录成功时清除提示并还原标题动画。直接断开后，旧文字在客户端 HUD 恢复更新后最多保留 20 tick，动画设置仍可能延续。
- 支持限时免密重连和首次注册出生点，两者默认关闭。
- 使用 SQLite 保存账户和 Argon2id 密码校验记录，支持定期和手动备份。提供供其他模组查询的认证 API 和服务端事件。

**老服升级提醒**　首次启动默认开放注册。旧密码不会导入。先限制外部访问，按照[服主手册](docs/服主手册.md)设置邀请注册，再让原玩家认领账号。

### Added

- Server-side login for dedicated servers and LAN guests. The local host is exempt.
- Open, closed and invite-only registration, password changes, in-place logout, account resets and removal.
- Movement and interaction limits while waiting, with titles, countdowns and chat prompts in English, Simplified Chinese and Traditional Chinese.
- Title cleanup and animation reset on authentication. After an abrupt disconnect, old text can linger for up to 20 advancing HUD ticks and animation settings may persist.
- Optional timed reconnects and a first-registration spawn point, both disabled by default.
- SQLite account storage, Argon2id password hashing, scheduled and manual backups, and server-side integration events and queries.

**Existing servers**　Registration starts open and previous passwords are not imported. Restrict access and follow the [invite-only setup guide](docs/Setup.md) before admitting returning players.
