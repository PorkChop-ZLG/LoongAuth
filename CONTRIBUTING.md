# 参与开发 · Contributing

[反馈问题 / Issue forms](https://github.com/PorkChop-ZLG/LoongAuth/issues/new/choose) · [私密报告 / Security policy](SECURITY.md) · [中文 API](docs/API.md) · [English API](docs/API.en.md)

## 中文

欢迎用中文或英文提交修复、翻译和功能建议。普通问题先搜索已有 Issue。涉及账号安全或隐私时请阅读 [SECURITY.md](SECURITY.md)，先私下沟通。

### 本地开发

安装 JDK 21，确认 `java -version` 与 `JAVA_HOME` 对应同一版本。从仓库根目录使用自带的 Gradle Wrapper。首次构建需联网获取依赖。工程以 Minecraft 1.21.1、NeoForge 21.1.236 为基线。

| 工作 | Windows | Linux / macOS |
| --- | --- | --- |
| 完整构建与测试 | `.\gradlew.bat clean build` | `sh ./gradlew clean build` |
| 只跑语言测试 | `.\gradlew.bat test --tests "*MessagesTest"` | `sh ./gradlew test --tests '*MessagesTest'` |
| 开发服 | `.\gradlew.bat runServer` | `sh ./gradlew runServer` |
| 开发客户端 | `.\gradlew.bat runClient` | `sh ./gradlew runClient` |

启动开发服前请阅读并接受 Minecraft EULA。运行目录为 `runs/server` 和 `runs/client`。测试报告位于 `build/reports/tests/test/index.html`。完整构建会运行 `verifyModJar`，检查模组元信息、依赖、许可文件、图标和语言资源。使用隔离世界及测试账号。验证访客免安装时另用未装 LoongAuth 的客户端。

### 改动位置

- [认证流程](src/main/java/com/zonlong/loongauth) 中的 `Login` 管理连接，`AuthServer` 管理逻辑服务器。存储和密码计算使用有界后台队列，回到服务端线程时重新核对当前连接。
- `guard`、`mixin` 和 `hooks` 处理游戏限制与连接生命周期。保持访客免安装和本地房主豁免，避免引入客户端类依赖。
- `store` 管理账户与事务，`config` 处理配置与语言，`api` 提供对外查询和事件。遵循现有 Java 21 风格，尽量把同一项行为的改动放在一个 PR 内。

### 翻译

复制 [en_us.json](src/main/resources/loongauth/lang/en_us.json) 到同目录，例如 `ja_jp.json`。使用 UTF-8，翻译值，保留键、命令和必需占位符。允许额外使用 `{server}`、`{max_attempts}`。不要增加未知键、重复键或空白值。

新增内置语言时同步更新 [Messages.BUILT_INS](src/main/java/com/zonlong/loongauth/config/Messages.java) 和 [MessagesTest](src/test/java/com/zonlong/loongauth/config/MessagesTest.java) 的语言列表，检查打包校验与双语文档。用全新测试目录检查首次生成。已有的服主语言文件会保留。只想在自己服务器试译时，把文件放到 `config/loongauth/lang/`，运行 `/la reload` 即可。

### 提交 PR

1. 从最新的 `main` 创建主题分支。修复缺陷时优先补充回归测试，按[验收清单](docs/验收清单.md)选择相关场景。
2. 构建并检查 `git diff --check` 和 `git status --short`。排除运行目录、日志、账号库、备份和个人信息。涉及命令、配置或 API 时同步更新中英文说明。
3. 在 PR 中说明原因、改动和验证结果，列出未测场景及升级影响。提交前请确认你有权按本项目的 [MIT 许可](LICENSE) 提供贡献，注明第三方材料的来源和许可。

## English

Use the [issue forms](https://github.com/PorkChop-ZLG/LoongAuth/issues/new/choose) for ordinary reports. Follow [SECURITY.md](SECURITY.md) for anything affecting accounts or privacy. English and Chinese contributions are welcome.

### Build and test

Use JDK 21 and the wrapper commands in the table above. Match `JAVA_HOME` to your JDK. The project targets Minecraft 1.21.1 and NeoForge 21.1.236. The first build downloads dependencies. Read and accept the Minecraft EULA before starting a development server. Use disposable worlds and accounts under `runs/server` and `runs/client`. Check guest compatibility with a separate client without LoongAuth.

A full build runs the tests and `verifyModJar`. Check `build/reports/tests/test/index.html` for results and `build/libs/` for the mod. A successful Actions run produces a temporary test build. Use trusted commits for testing.

### Project layout and conventions

In [the Java sources](src/main/java/com/zonlong/loongauth), `Login` owns a connection and `AuthServer` owns a logical server. Keep storage and password work on the bounded background queue. Recheck the connection on the server thread before applying results. Preserve server-only installation and local host exemption when editing `guard`, `mixin` or `hooks`. Use `store` for persistence, `config` for settings and text, and `api` for public integrations. Follow existing Java 21 conventions.

### Translations

Copy [en_us.json](src/main/resources/loongauth/lang/en_us.json) alongside the original under a locale name such as `ja_jp.json`. Use UTF-8. Translate values, preserving keys, commands and required placeholders. Optional additions are `{server}` and `{max_attempts}`. Avoid unknown or duplicate keys and empty values.

For a bundled language, update `Messages.BUILT_INS` and the locale list in `MessagesTest`. Review the archive check and both READMEs. Verify first-run generation in a fresh directory. Existing operator translations are preserved. To test a local translation, put it in `config/loongauth/lang/` and run `/la reload`.

### Pull requests

Start a focused branch from current `main`. Include a regression test for a fix where practical. Run the build, `git diff --check` and `git status --short`. Exclude runtime data, logs, databases, backups and identifying information. Update both languages for command, configuration or API changes. Describe your motivation, test results, remaining gaps and upgrade impact in the PR. Ensure you can contribute under the project's [MIT License](LICENSE) and document sources and licenses for third-party material.
