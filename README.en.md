# LoongAuth · 龙之登录

[![Build and test](https://github.com/PorkChop-ZLG/LoongAuth/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/PorkChop-ZLG/LoongAuth/actions/workflows/build.yml)

**Author** PorkChop-ZLG　·　**Special thanks** ChatGPT　·　[简体中文](README.md)

<img src="src/main/resources/loongauth.png" width="128" alt="A black padlock with a silver shackle and a gold dragon curled around the keyhole">

Password login for offline servers and LAN worlds. **Only the host installs LoongAuth. Guests can join without it.**

I like the big title that tells me whether to register or log in when I join a server. It gets a little awkward when you leave before entering your password, open a singleplayer world, and still see “Log in” on the screen.

LoongAuth keeps the big title but gives it a short lifetime. The server refreshes it while you wait. Once you log in, LoongAuth clears the prompt and resets the animation timing so the next welcome message or story title plays normally.

## Installation

Minecraft 1.21.1 · NeoForge 21.1.236 or later · Java 21

- **Dedicated server** — Put `loongauth-1.1.0.jar` in the server’s `mods` folder. Offline servers require passwords by default. Online-mode servers skip the extra login by default.
- **Open to LAN** — Install the mod on the host’s client. The host plays as usual. Guests log in, and each world has its own accounts.

> **Incompatible mod · AuthShield**　Both mods handle registration and login commands. NeoForge blocks startup if both are installed on the same dedicated server or LAN host. Keep only one.

> **Moving an existing server?** Registration starts open. LoongAuth does not import AuthShield passwords. Restrict access, back up the world and old accounts, then follow the [invite-only setup guide](docs/Setup.md). Verify each returning player before sending a code so someone else cannot claim their name.

## Login records

When authentication is active, LoongAuth stores registration and successful sign-in IPs in the local account database. Authorized operators can check `/la ip <name>` and `/la iphistory <name>`. Addresses can be shared by families, schools or proxies. See [access and retention](docs/Setup.md#login-records).

## Joining a server

Follow the title to register on your first visit. Log in on later visits. You can look around while waiting, but movement, item interactions and chat are restricted. Prompts follow your game language, with English, Simplified Chinese and Traditional Chinese included.

You have five minutes by default to register or log in. Click the command in chat to fill in its prefix, then type the remaining arguments yourself.

| What you want to do | Command |
| --- | --- |
| Register | `/reg <password> <confirm>` |
| Register with an invitation | `/reg <password> <confirm> <code>` |
| Log in | `/l <password>` |
| Change your password | `/cp <old> <new>` |
| Step away briefly | `/logout` locks you in place and restarts the login timer |
| See available commands | `/la help` |

Use a password unique to this server. Client command history, other mods and hosting panels may retain what you type.

## Do I have to log in again after a disconnect?

Fresh installs allow a short reconnect window by default. Upgrades keep existing values. Check `[sessions]` in `config/loongauth/config.toml`.

```toml
[sessions]
enabled = true
timeoutMinutes = 10
allowOperators = false
```

Run `loongauth reload` in the server console. With these settings, signed-in players who are not operators can reconnect within 10 minutes of leaving, using the same identity and network address. Logging out, getting kicked or restarting the server requires a fresh login. Set `enabled = false` if a proxy or shared network makes player addresses indistinguishable.

## Can the title still appear in singleplayer?

Briefly. If you disconnect before logging in, the last clear message may never reach your client. The text expires within 20 ticks once the HUD starts updating again. The animation settings can still carry over. [Test results in Chinese](docs/验收清单.md)

## Server owners and developers

- [Setup guide](docs/Setup.md) · Invitations, password resets, translations, backups and recovery
- [Authentication API and Java examples](docs/API.en.md) · [Design in Chinese](docs/1.1.0-设计文档.md) · Start quests or grant rewards after login
- [Changelog](CHANGELOG.md) · [Contributing](CONTRIBUTING.md) · [Report an issue](https://github.com/PorkChop-ZLG/LoongAuth/issues/new/choose)
- [Report security issues privately](SECURITY.md) · Keep vulnerability details, passwords, one-time codes and account databases private.

### Download a test build

Sign in to GitHub and choose a successful, trusted `main` run in [Actions](https://github.com/PorkChop-ZLG/LoongAuth/actions/workflows/build.yml). Under **Artifacts**, download `loongauth-test-<commit>`. Extract the JAR into your test server’s `mods/` folder. Test builds are kept for 14 days. Official releases are published separately.

### Building from source

Use Java 21. Run `.\gradlew.bat clean build` on Windows or `sh ./gradlew clean build` on Linux and macOS from the project root. The build runs the tests, checks the packaged mod and writes the JAR to `build/libs/`.

IntelliJ IDEA users can open the project and use the shared `build` configuration. The `runServer` and `runClient` tasks use `runs/server` and `runs/client` respectively. Read and accept the Minecraft EULA before starting the development server.

[MIT License](LICENSE) · [Third-party notices](THIRD_PARTY_NOTICES.md)
