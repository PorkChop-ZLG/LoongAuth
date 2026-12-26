# 龙之登录 · LoongAuth

Minecraft Java 1.21.1 · NeoForge · Java 21 · 服务端登录模组

把 `loongauth-1.0.0.jar` 放进独立服务端的 `mods` 目录，或放进局域网房主的客户端 `mods` 目录。访客不需要安装 LoongAuth 或资源包。SQLite JDBC 和 Bouncy Castle 已随包提供。其他模组的连接要求仍然有效。

**老服请先限制外部访问。** 首次生成的配置允许自由注册。LoongAuth 不导入 AuthShield 账户或密码。老服必须先核实身份，以免原玩家名被抢注。具体步骤见[服主手册](docs/服主手册.md)。

## 默认体验

- 独立离线服需要登录，包括远程 OP。开启正版验证的独立服默认跳过，可改为强制认证。
- 单人房主直接游玩，开放局域网后访客单独认证。每个存档有自己的访客账户库。
- 等待时玩家可以转头，服务端限制位移、交互、聊天和指令。内置简体中文、繁体中文和英语提示。
- 注册用 `/register <密码> <确认密码> [邀请码]`，登录用 `/login <密码>`，改密用 `/changepassword <旧密码> <新密码>`。输入 `/logout` 会原地重新锁定，连接保持在线。
- 免密重连默认关闭。首次出生点默认关闭。数据库使用 SQLite，MySQL 留待后续版本。

登录大标题每次仅存活 20 个客户端 HUD tick。认证成功时主动清屏并重置动画。直接断线再进单人世界时，文字可能短暂出现，动画时长也可能延续。详见[实测记录](docs/验收清单.md)。

## 开发

在工程根目录使用自带的 Gradle Wrapper。开发基线为 NeoForge 21.1.236，独立服打包验证使用 21.1.268。

```powershell
.\gradlew.bat clean build
.\gradlew.bat runServer
.\gradlew.bat runClient
```

首次构建需要下载依赖。构建会运行 JUnit 和 `verifyModJar`，输出到 `build/libs/`。IDEA 可直接打开工程并使用共享的 `build` 配置。服务端与客户端分别使用 `runs/server` 和 `runs/client`。启动开发服前请自行阅读并接受 Minecraft EULA。

- [服主手册](docs/服主手册.md) · [English setup guide](docs/Setup.md)
- [设计文档和扩展 API](docs/设计文档.md) · [验收清单与结果](docs/验收清单.md)

当前版本供本地测试。尚未对外发布。模组元数据暂用 All Rights Reserved，正式发布前另定许可并复核所带依赖。
