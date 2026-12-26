# Third-party notices · 第三方依赖声明

LoongAuth 使用 [MIT 许可](LICENSE)。随包分发的第三方组件保留各自的版权和许可。原始依赖 JAR 位于 `META-INF/jarjar/`，下列许可文本随模组一同放在 `META-INF/licenses/`。

LoongAuth is distributed under the [MIT License](LICENSE). The following components retain their own copyright notices and licenses. Their original JARs are embedded under `META-INF/jarjar/`. The linked license texts are also included under `META-INF/licenses/` in the mod JAR.

## SQLite JDBC 3.49.1.0

[SQLite JDBC](https://github.com/xerial/sqlite-jdbc) · `org.xerial:sqlite-jdbc:3.49.1.0`

SQLite database driver and native libraries for account storage. The driver includes the following notices under `META-INF/maven/org.xerial/sqlite-jdbc/` in its JAR.

- [Apache License 2.0](licenses/Apache-2.0.txt) — `LICENSE`
- [Zentus SQLite JDBC notice](licenses/Zentus.txt) — `LICENSE.zentus`, copyright © 2006 David Crawshaw

## Bouncy Castle 1.84

[Bouncy Castle Java](https://github.com/bcgit/bc-java) · `org.bouncycastle:bcprov-jdk18on:1.84`

LoongAuth uses the Argon2id implementation for password hashing. The [Bouncy Castle license](licenses/BouncyCastle.txt) reproduces the notice printed by `org.bouncycastle.LICENSE` in the bundled version.

## Build tooling · 构建工具

The repository includes the [Gradle Wrapper](https://github.com/gradle/gradle) under the [Apache License 2.0](licenses/Apache-2.0.txt). Its scripts carry their own notices. The wrapper is used only for building the project and is excluded from the mod JAR.
