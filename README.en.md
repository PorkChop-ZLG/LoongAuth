# LoongAuth · 龙之登录

[![Build and test](https://github.com/PorkChop-ZLG/LoongAuth/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/PorkChop-ZLG/LoongAuth/actions/workflows/build.yml)

**Author** PorkChop-ZLG　·　**Special thanks** ChatGPT　·　[简体中文](README.md)

<img src="src/main/resources/loongauth.png" width="128" alt="A black padlock with a silver shackle and a gold dragon curled around the keyhole">

**AuthMe-style password login for large modded servers and worlds shared over LAN.**

Only the host installs LoongAuth. Players register and sign in through Minecraft chat, with prompts in their own language, one-time invitations and quick reconnects.

[Installation](#getting-started) · [Commands](#commands) · [Configuration](#configuration) · [Screenshots](docs/Gallery.md) · [Server guide](docs/Setup.md)

## Getting started

**Minecraft 1.21.1 · NeoForge 21.1.236 or later for 1.21.1 · Java 21**

### Dedicated servers

Drop the JAR into the server’s `mods` folder and start the server. Players don’t need LoongAuth. There are no extra mod dependencies or database services to install.

Offline-mode servers ask players to sign in by default. Servers with online authentication skip the extra prompt unless you enable it in the config.

### Open to LAN

**You can use LoongAuth in a singleplayer world you open to LAN.** Install it on the host’s client. The host plays as usual, and guests register or sign in without installing the mod. Each world keeps its own accounts.

> **Moving an existing server?** Registration is open by default. Restrict access first, back up the world and your old accounts, and remove the previous login mod. Use invite-only registration while returning players claim their names. LoongAuth conflicts with AuthShield and cannot import passwords from other login mods.

## Features

### A familiar way to sign in

If you’ve played on a Minecraft server running AuthMe, you’ll feel right at home with `/reg` and `/l`.

![Login title, clickable chat hint and action bar timer](docs/images/01-login.png)

- **Large titles** tell you whether to register, log in or reset your password.
- **An action bar countdown** shows the time left above the hotbar. It turns yellow at 30 seconds and red at 10.
- **Clickable chat hints** fill in the command prefix. You type your own password. The host can adjust the reminder interval or turn off repeated hints.
- **Familiar commands** let you register with `/register` or `/reg` and sign in with `/login` or `/l`.
- **Language matching** follows each player’s client settings. English, Simplified Chinese and Traditional Chinese are included. Hosts can edit the translations or add their own.
- **Short-lived titles** clear as soon as you sign in. If you disconnect first, the last prompt expires within 20 ticks once the HUD starts updating again, so it won’t linger over your next world.

### While you’re signing in

- **Stay in place.** You can look around, but the server limits movement, block interactions, item use, chat and most commands until you sign in.
- **Separate time limits.** Registration and login each allow five minutes by default. The server disconnects players who run out of time.
- **Failed attempts.** By default, five consecutive failures for the same player and IP result in a disconnect and a ten-minute cooldown.
- **Password storage.** The database stores Argon2id hashes and never saves plaintext passwords.

Use a password unique to this server. Commands can travel in plain text over an unencrypted connection. Client history, other mods or hosting panels may also record them.

### Quick reconnects

![The title clears and a welcome message appears above the hotbar](docs/images/06-welcome.png)

Just entered your password and lost your connection? You can usually jump straight back in.

By default, a signed-in player who leaves normally can reconnect within **10 minutes** using the same name, UUID and IP address. Operators are excluded by default.

Hosts can change the time limit or disable the feature. Logging out, being kicked by an admin or restarting the server requires a fresh login. Disable quick reconnects if a proxy or shared network makes multiple players appear to have the same IP.

### Three ways to handle registration

![An invitation code goes after the repeated password](docs/images/03-invitation.png)

| Mode | Who can join |
| --- | --- |
| `OPEN` | New players can register freely. This is the default. |
| `INVITE` | New players need a one-time code issued for their exact name. |
| `CLOSED` | Existing accounts can sign in, but new accounts cannot register. |

Invitations expire after 24 hours by default. When moving an existing community, verify each player through a trusted channel and send their code privately so someone else can’t claim their name first.

### Account management

- Check account details, registration dates and sign-in status. Enable detailed authentication logs when needed.
- Look up current, registration, last successful and historical IP addresses, or find accounts by IP. A shared address alone doesn’t prove two accounts belong to the same person.
- Sign players out, clear reconnect sessions and lift login cooldowns.
- Issue one-time password reset codes or remove an account after a backup.

### Built for modpacks

- **First spawn.** Send newly registered players to a starter village, lobby or the opening scene of your story.
- **Custom prompts and rules.** Edit titles, chat hints and translations. Adjust time limits, password rules, registration and backups.
- **Developer API.** Other mods can check authentication status and listen for registration, login and logout events. Integrations can wait until sign-in to start a cutscene, offer a quest or grant a reward. Custom interactions need support from the mod that provides them.

## Commands

`/la` is short for `/loongauth`. Angle brackets mark required arguments and square brackets mark optional ones. Omit the leading `/` in the server console.

<details>
<summary>Player commands</summary>

| Command | Alias | What it does |
| --- | --- | --- |
| `/register <password> <confirm>` | `/reg` | Register an account |
| `/register <password> <confirm> <code>` | `/reg` | Register with an invitation |
| `/login <password>` | `/l` | Sign in |
| `/changepassword <old> <new>` | `/cp` | Change your password |
| `/logout` | — | Lock your character and restart the login timer without disconnecting |
| `/loongauth reset <code> <new> <confirm>` | `/la reset` | Set a new password with a reset code |
| `/loongauth help` | `/la help` | Show help for your current state |

Passwords default to 8–128 characters without whitespace. The full command must fit Minecraft’s input limit. Registration signs you in automatically by default.

</details>

<details>
<summary>Admin commands · Accounts and server</summary>

Available to signed-in players with permission level 3 or higher, the LAN host and the server console.

| Command | What it does |
| --- | --- |
| `/la info <name>` | View account details and sign-in status |
| `/la stats` | Count accounts, online players and players waiting to sign in |
| `/la version` | Show the installed version |
| `/la logout <name>` | Force a player to sign out in place |
| `/la clearsession <name>` | Clear a player’s reconnect session |
| `/la clearsession all` | Clear all reconnect sessions |
| `/la unlock <name>` | Lift a login cooldown |
| `/la setfirstspawn` | Save your position and facing direction as the first spawn |
| `/la clearfirstspawn` | Remove the first spawn point |

To set the first spawn, run the command in game while standing on safe ground. Enable `firstSpawn.enabled` in the config.

</details>

<details>
<summary>Admin commands · IP lookups</summary>

The same admin permissions apply. Paged results show eight entries at a time. The current connection may still be waiting for authentication.

| Command | What it does |
| --- | --- |
| `/la ip <name>` | Show current, registration and last successful sign-in IPs |
| `/la iphistory <name> [page]` | List past IPs with first use, last use and sign-in count |
| `/la iplookup <IP> [page]` | Find accounts by IPv4 or IPv6 address |
| `/la alts <name> [page]` | Find accounts that share recorded IPs |

</details>

<details>
<summary>Host and console commands</summary>

Only the server console or local LAN host can run these commands. Operator permissions alone are insufficient.

| Command | What it does |
| --- | --- |
| `/la reload` | Reload settings and translations |
| `/la backup` | Create a database snapshot |
| `/la invite create <name>` | Issue a one-time code for a player |
| `/la invite list` | List invitations |
| `/la invite revoke <id>` | Revoke an invitation by numeric ID |
| `/la resetpassword <name>` | Issue a one-time password reset code |
| `/la unregister <name>` | Remove the login account |

For a password reset or account removal, repeat the command from the same source within 30 seconds with `confirm` added as the last argument. Send the single-use reset code privately to the verified player. It expires after 15 minutes.

Account removal requires a successful automatic backup. It preserves inventories, advancements and other world data. With open registration, someone else can register the name again.

</details>

## Database and backups

LoongAuth uses an embedded SQLite database. There’s no separate database server to run.

- **Dedicated servers** keep accounts in `loongauth/` at the server root. Keep that folder when switching maps and your players can use their existing accounts.
- **LAN worlds** keep a separate `loongauth/` folder inside each save.

```text
Server root or world save/
└── loongauth/
    ├── accounts.db
    ├── accounts.initialized
    └── backups/
```

You can inspect a snapshot in DB Browser for SQLite or DBeaver. Use the built-in commands for account changes whenever possible. Before editing the database manually, stop the server and back up the whole account folder, including the matching `accounts.initialized` file.

By default, LoongAuth takes a snapshot every 24 hours of continuous uptime and keeps the last seven regular backups. Both settings are configurable. Use `/la backup` to take a snapshot at any time.

> **Privacy** — The database and its backups contain password hashes, registration IPs and successful sign-in addresses. Hiding IPs in logs does not stop database recording. Before sharing a world or modpack, remove the account folder from the copy you plan to share and check its logs.

## Configuration

- General settings — `config/loongauth/config.toml`
- Translations — `config/loongauth/lang/`
- LAN world overrides — `<world>/serverconfig/loongauth.toml`

Use `/la reload` for most changes. Restart after changing dedicated server authentication mode or command aliases. Reopen a LAN world after changing guest authentication. Upgrades preserve explicit settings.

<details>
<summary>Default settings for a fresh 1.1.0 installation</summary>

| Setting | Default |
| --- | --- |
| Registration mode | Open |
| Sign in after registration | On |
| Registration timeout | 5 minutes |
| Login timeout | 5 minutes |
| Quick reconnects | On |
| Reconnect window | 10 minutes |
| Quick reconnects for operators | Off |
| Minimum password length | 8 characters |
| Consecutive failures allowed before disconnect | 5 attempts |
| Cooldown after failed attempts | 10 minutes |
| Invitation lifetime | 24 hours |
| Chat reminder interval | 30 seconds |
| Match the client language | On |
| Detailed authentication logs | Off |
| IP history retention | 365 days |
| IP history limit per account | 50 addresses |
| First spawn on registration | Off |

</details>

## Compatibility

Runs on Minecraft 1.21.1 with NeoForge on dedicated servers and LAN worlds. Guests can join without LoongAuth. Your modpack’s other client requirements still apply.

**Incompatible with AuthShield.** Avoid running multiple mods that handle registration and login at the same time.

## Server owners and developers

- [Setup guide](docs/Setup.md) · Invitations, password resets, translations, backups and recovery
- [Authentication API and Java examples](docs/API.en.md) · [Design in Chinese](docs/1.1.0-设计文档.md) · Start quests or grant rewards after login
- [Login records and privacy](docs/Setup.md#login-records) · [Test results in Chinese](docs/验收清单.md)
- [Changelog](CHANGELOG.md) · [Contributing](CONTRIBUTING.md) · [Report an issue](https://github.com/PorkChop-ZLG/LoongAuth/issues/new/choose)
- [Report security issues privately](SECURITY.md) · Keep vulnerability details, passwords, one-time codes and account databases private.

### Download a test build

Sign in to GitHub and choose a successful, trusted `main` run in [Actions](https://github.com/PorkChop-ZLG/LoongAuth/actions/workflows/build.yml). Under **Artifacts**, download `loongauth-test-<commit>`. Extract the JAR into your test server’s `mods/` folder. Test builds are kept for 14 days. Official releases are published separately.

### Building from source

Use Java 21. Run `.\gradlew.bat clean build` on Windows or `sh ./gradlew clean build` on Linux and macOS from the project root. The build runs the tests, checks the packaged mod and writes the JAR to `build/libs/`.

IntelliJ IDEA users can open the project and use the shared `build` configuration. The `runServer` and `runClient` tasks use `runs/server` and `runs/client` respectively. Read and accept the Minecraft EULA before starting the development server.

[MIT License](LICENSE) · [Third-party notices](THIRD_PARTY_NOTICES.md)
