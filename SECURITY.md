# 安全问题报告 · Security policy

## 私下报告

如果有人可能在未认证时操作角色、接管账号，或能看到本应保密的数据，请使用 [GitHub 私密漏洞报告](https://github.com/PorkChop-ZLG/LoongAuth/security/advisories/new)。也可以在[仓库安全页面](https://github.com/PorkChop-ZLG/LoongAuth/security)选择 **Report a vulnerability**。

如果没有私密入口，请先登录 GitHub。仍无法使用时，只需在公开 Issue 中请求维护者开启私密报告，标题可写「请开启私密漏洞报告」。请把漏洞细节留到私密渠道可用后再发送。

当前维护目标为 Minecraft 1.21.1 上的 LoongAuth 1.0 系列。测试构建请附提交编号。报告可用中文或英文，建议包含以下信息。

- LoongAuth、NeoForge、Minecraft、Java 版本，独立服或局域网环境，以及是否启用正版验证、代理或免密重连。
- 影响范围、预期行为和实际结果。能安全复现时，提供在自己控制的隔离测试环境中使用虚构账号的最短步骤。
- 必要且已脱敏的日志片段。即使私下提交，也请移除密码、校验记录、重置码、邀请码、密钥、IP 和玩家身份信息。请勿附上账号库、备份或整份存档。

维护者会在私密报告中核实影响、沟通修复和验证结果，并与报告者协调公开时间。修复公开前，请勿在 Issue、公开 PR 或提交信息里披露细节。一般使用问题请走[普通反馈](https://github.com/PorkChop-ZLG/LoongAuth/issues/new/choose)。

## Report privately

For suspected unauthorized actions, account takeover or exposure of private data, use [GitHub private vulnerability reporting](https://github.com/PorkChop-ZLG/LoongAuth/security/advisories/new) or select **Report a vulnerability** on the [Security tab](https://github.com/PorkChop-ZLG/LoongAuth/security).

If the option is missing, sign in to GitHub first. If it is still unavailable, open a public issue asking only to enable private reporting. Keep all details private until the channel is available.

Maintenance currently targets LoongAuth 1.0.x for Minecraft 1.21.1. Reports in English or Chinese are welcome. Include the following where possible.

- LoongAuth, NeoForge, Minecraft and Java versions, plus the commit ID for a test build. Mention dedicated or LAN hosting, online mode, proxies and session settings.
- Impact, expected behavior and observed results. If safe, describe the smallest reproduction using fictitious accounts in an isolated environment you control.
- Only the relevant sanitized log lines. Even in private, omit passwords, hashes, reset and invitation codes, keys, IP addresses and identifying information. Never attach a database, backup or world save.

Maintainers will assess impact, discuss fixes and verification in the private report, and coordinate disclosure with the reporter. Keep details out of public issues, pull requests and commits until disclosure. For ordinary questions, use the [issue forms](https://github.com/PorkChop-ZLG/LoongAuth/issues/new/choose).
