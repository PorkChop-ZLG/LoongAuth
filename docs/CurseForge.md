<!-- Summary -->
Add password login to offline-mode servers and LAN worlds with clickable prompts, one-time invitations and quick reconnects.

<!-- Description -->
# LoongAuth

You open your world to friends. Someone joins under a familiar name. How do you know who’s about to open that player’s ender chest?

LoongAuth lets players set a password for their name on your server. **Only the host installs the mod.** Guests can use the chat box they already have.

## What players see

A large title tells you whether to **Register** or **Log in**. Click the command in chat to fill in the first part, then type the rest yourself. A countdown above the hotbar shows how much time you have left. On a fresh install, you have five minutes.

- First visit — `/register <password> <confirm>`
- Returning player — `/login <password>`
- Stepping away — `/logout` locks your character in place without leaving the world.

You can look around while you wait. LoongAuth restricts movement, item use, chat and most commands until you sign in. The title refreshes in short bursts and clears on success. If you leave early, the last prompt expires within 20 ticks once your HUD starts updating again.

Prompts follow the player’s language. English, Simplified Chinese and Traditional Chinese are included.

## Setting up your world

**Minecraft 1.21.1 · NeoForge 21.1.236 or later for 1.21.1 · Java 21**

- **Dedicated server** — Put the JAR in the server’s `mods` folder. By default, offline-mode servers ask for a password and online-mode servers skip the extra prompt.
- **Open to LAN** — Install the JAR on the host’s client. The host plays as usual. Each world keeps its own guest accounts.

**Already have players?** Registration is open by default. Before letting people back in, restrict access, back up your files and set `mode = "INVITE"` under `[registration]` in `config/loongauth/config.toml`. Reload from the console with `loongauth reload`. Verify each player, run `loongauth invite create ExactPlayerName` and send the code privately. The player adds it after the repeated password.

Remove **AuthShield** before starting. The two mods conflict, and LoongAuth cannot import AuthShield passwords.

## When a connection drops

By default, a signed-in player can reconnect with the same identity and IP within 10 minutes. Operators are excluded. If a proxy or shared network makes several players appear to have the same address, turn off `sessions.enabled`.

## Before you play

Use a password unique to this server. On an unencrypted connection, password commands can travel in plain text. They can also appear in client history or third-party logs. LoongAuth stores Argon2id password hashes and registration and sign-in IPs in a local SQLite database. Authorized admins can look up address history. Keep the database and its backups private. Use `/la backup` from the host or console to take a snapshot.

**PorkChop-ZLG** · MIT · Special thanks to ChatGPT for help with development and writing.

[Server setup and recovery](https://github.com/PorkChop-ZLG/LoongAuth/blob/main/docs/Setup.md) · [Source](https://github.com/PorkChop-ZLG/LoongAuth) · [Report an issue](https://github.com/PorkChop-ZLG/LoongAuth/issues)
