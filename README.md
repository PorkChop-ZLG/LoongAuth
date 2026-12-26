# LoongAuth · 龙之登录

[![构建与测试](https://github.com/PorkChop-ZLG/LoongAuth/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/PorkChop-ZLG/LoongAuth/actions/workflows/build.yml)

**作者** PorkChop-ZLG　·　**鸣谢** ChatGPT　·　[English](README.en.md)

<img src="src/main/resources/loongauth.png" width="128" alt="银色锁环下，黑色锁面上的金龙盘绕着钥匙孔">

给离线服务器和局域网联机加一道登录锁。**只要服主装，来玩的朋友不用装。**

我一直很喜欢进服时的大标题，一眼就能看出该注册还是登录。可要是没输密码就退了服，转头打开自己的单人存档，屏幕上还挂着「请登录」，就有点尴尬了。

所以做龙之登录时，我给大标题加了个很短的显示时限。你还没登录，服务器就定时刷新提示。一旦登录成功，服务器会清掉提示，恢复默认动画时长，方便接着播放剧情或欢迎语。

## 怎么装

Minecraft 1.21.1 · NeoForge 21.1.236 起 · Java 21

- **开独立服**，把 `loongauth-1.1.0.jar` 放进服务端的 `mods` 目录。离线服默认启用，开启正版验证的服务器默认跳过。
- **单人存档开放局域网**，房主把模组装在自己的客户端里就行。房主直接玩，来访的朋友需要登录，每个存档的账号分开保存。

> **不兼容模组 · AuthShield**　两者都会接管注册和登录指令。独立服或局域网房主同时安装两者时，NeoForge 会阻止启动。请只保留一个。

> **老服换装前先看这里。** 默认允许自由注册，LoongAuth 不会导入 AuthShield 的旧密码。先限制外部连接，备份存档和旧账号库，再按[服主手册](docs/服主手册.md)开启邀请注册，核实身份后给原玩家发码，避免旧名字被抢注。

## 进服以后怎么用

第一次进服按标题提示注册，以后用密码登录。等待时可以转头看周围，暂时不能走动、操作物品或聊天。提示会跟随玩家的游戏语言，内置简体中文、繁体中文和英语。

默认有 5 分钟完成注册或登录。点聊天提示里的指令，游戏会帮你填好命令开头，剩下的内容自己输入。

| 想做什么 | 输入命令 |
| --- | --- |
| 注册账号 | `/reg <密码> <确认密码>` |
| 拿到了服主的邀请码 | `/reg <密码> <确认密码> <邀请码>` |
| 登录 | `/l <密码>` |
| 修改密码 | `/cp <旧密码> <新密码>` |
| 临时离开电脑，回来再登录 | `/logout`，角色会留在原地，登录倒计时重新开始 |
| 看当前能用的命令 | `/la help` |

请给游戏服单独设一个密码。客户端命令历史、其他模组或服主使用的面板可能保留输入内容。

## 掉线重连也得输密码吗？

1.1.0 新装默认允许普通玩家免密重连。升级保留原来的设置。服主可以在 `config/loongauth/config.toml` 检查下面这几项。

```toml
[sessions]
enabled = true
timeoutMinutes = 10
allowOperators = false
```

在控制台执行 `loongauth reload` 后，已经登录的普通玩家离服 10 分钟内，用同一身份、同一来源地址重连就能继续玩。主动登出、被踢或重启服务器后仍要登录。共享出口或代理使玩家地址难以区分时，请把 `enabled` 设为 `false`。

## 直接退服，标题还会跟到单人存档吗？

可能短暂闪一下。直接断线时，最后的清屏消息可能送不到。旧文字会在客户端界面恢复更新后的 20 个 tick 内消失，标题动画时长仍可能延续到下个世界。[查看实际测试记录](docs/验收清单.md)

## 服主能查到哪些登录记录？

启用认证后，LoongAuth 会把注册和成功认证的 IP 写入本服账号库。管理员可以用 `/la ip 玩家名` 查看当前、注册和最后认证地址，用 `/la iphistory 玩家名` 查看历史。共享 IP 可能来自同一学校、家庭或代理。详见[权限与保留规则](docs/服主手册.md#登录记录与隐私)。

## 服主和开发者

- [服主手册](docs/服主手册.md) · 邀请注册、重置密码、首次出生点、语言文件和 SQLite 备份恢复
- [认证 API 与 Java 示例](docs/API.md) · [1.1.0 设计文档](docs/1.1.0-设计文档.md) · 让其他模组在玩家登录后再开始剧情或发放奖励
- [更新日志](CHANGELOG.md) · [贡献指南](CONTRIBUTING.md) · [问题反馈](https://github.com/PorkChop-ZLG/LoongAuth/issues/new/choose)
- [安全问题私密报告](SECURITY.md) · 请勿公开漏洞细节、密码、验证码或账号库

### 下载测试版

在 [Actions](https://github.com/PorkChop-ZLG/LoongAuth/actions/workflows/build.yml) 选择可信的 `main` 分支成功构建，登录 GitHub 后从 **Artifacts** 下载 `loongauth-test-<提交编号>`，解压后将 JAR 放进测试服的 `mods/`。测试包保留 14 天，正式版本另行发布。

### 从源码构建

使用 Java 21，在工程根目录运行 `.\gradlew.bat clean build`，Linux 或 macOS 使用 `sh ./gradlew clean build`。构建会运行测试并检查发行 JAR，成品在 `build/libs/`。

IDEA 可直接打开工程并使用共享的 `build` 配置。开发任务 `runServer` 和 `runClient` 分别使用 `runs/server` 和 `runs/client`。启动开发服前请阅读并接受 Minecraft EULA。

[MIT 开源许可](LICENSE) · [第三方依赖声明](THIRD_PARTY_NOTICES.md)
