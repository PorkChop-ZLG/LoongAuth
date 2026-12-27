<!-- Summary -->
Server-side password login for offline-mode servers and LAN guests, with multilingual titles, invite-only registration and local accounts.

<!-- Description -->
## A login prompt that knows when to leave

With LoongAuth, players choose a password for their name on your server. New players see **Register**. Returning players see **Log in**. They can click the hint in chat to start the command, then fill in their own details.

While a player is waiting, the server holds them in place and restricts item use, chat and most commands. The title clears when they sign in. If they disconnect first, it expires within 20 ticks once the HUD starts updating again, so it won’t sit over their next world indefinitely.

## Installation

Requires **Minecraft 1.21.1**, **NeoForge 21.1.236+ for 1.21.1** and **Java 21**. SQLite JDBC and Bouncy Castle are bundled. Guests do not install LoongAuth.

- **Dedicated** — Add the JAR to the server’s `mods` folder. With the default `AUTO` setting, offline-mode servers require a password. Servers with online authentication skip the extra prompt.
- **LAN** — Install on the host’s client before opening the world to LAN. Only remote guests sign in. Accounts stay with that world.

## First visit and reconnects

1. Register with `/register <password> <confirm>`. If the host gave you an invitation code, append it after the confirmation.
2. Use `/login <password>` on later visits. Use `/logout` to lock your character without disconnecting.
3. On a fresh install, non-operators can reconnect from the same IP with the same identity for 10 minutes after leaving. Disable `sessions.enabled` if players share an address or proxy.

## Bringing an existing community over?

**Restrict access before the first start.** Registration defaults to open. Back up the world and accounts, remove AuthShield if installed, and use `INVITE` registration until returning players have claimed their names. AuthShield conflicts with LoongAuth and its passwords cannot be imported.

Edit `config/loongauth/config.toml` to change registration, timeouts and sessions. English, Simplified Chinese and Traditional Chinese prompts are included. Other mods can use the [authentication API](https://github.com/PorkChop-ZLG/LoongAuth/blob/main/docs/API.en.md) to wait for sign-in before starting a quest or cutscene.

## Account data

Use a unique server password. Commands can be visible to the client, network or logging tools. LoongAuth stores Argon2id password hashes and registration and sign-in IPs locally. Authorized admins can query address history. Restrict access to the database and backups, especially before sharing a LAN world.

[Setup and recovery](https://github.com/PorkChop-ZLG/LoongAuth/blob/main/docs/Setup.md) · [Source](https://github.com/PorkChop-ZLG/LoongAuth) · [Library credits](https://github.com/PorkChop-ZLG/LoongAuth/blob/main/THIRD_PARTY_NOTICES.md) · [Issues](https://github.com/PorkChop-ZLG/LoongAuth/issues)

By **PorkChop-ZLG** · MIT. ChatGPT generated substantial portions of the implementation and helped write this page.
