# LoongAuth 1.0 setup

LoongAuth adds password authentication to Minecraft Java 1.21.1 on NeoForge. Use Java 21. Install the JAR in the dedicated server’s `mods` directory or on the host of a LAN world. Guests need no LoongAuth installation. Other mods can still have their own requirements.

**Upgrading an existing offline server** requires a private setup window. Back up the world, permissions, old authentication files and settings. Remove the former login mod. Keep the existing identity and UUID settings. LoongAuth uses a new SQLite database and does not import old passwords.

1. Start with outside access restricted. The default policy allows open registration.
2. Edit `config/loongauth/config.toml`. Set `mode = "INVITE"` under `[registration]`. Run `loongauth reload` from the server console and check the response.
3. Verify each returning player independently. Run `loongauth invite create ExactPlayerName` and deliver the one-time code privately. Invitations expire after 24 hours by default. Keep invite mode while old names remain unclaimed.
4. Test one returning player’s inventory, permissions and progress before opening access. Use a unique password. Game command history, the network, console capture and third-party logging may expose credentials.

## Players

- `/register <password> <confirm> [code]` or `/reg`
- `/login <password>` or `/l`
- `/changepassword <old> <new>` or `/cp`
- `/logout` locks you in place until you log back in.
- `/loongauth help` or `/la help` shows the commands available in your current state.

The initial limits are 8 to 128 Unicode code points, no whitespace. The game’s command length limit still applies. Registration times out after 120 seconds and login after 60 seconds.

## Operators

- The default `server.mode` is `AUTO`. Offline dedicated servers require authentication. Set `ON` to require passwords on online-mode servers or `OFF` to disable dedicated authentication. Restart after changes.
- LAN hosts are exempt. Use `<world>/serverconfig/loongauth.toml` for overrides. Guest accounts are local to each world.
- Reconnection without a password is disabled by default. Enable `sessions.enabled` and set `sessions.timeoutMinutes` to the desired window from disconnect. Leave it disabled for shared addresses and proxies. Operators are excluded by default.
- Customize `config/loongauth/lang/*.json` and run `/la reload`. The bundled locales are English, Simplified Chinese and Traditional Chinese. Short titles expire within 20 advancing HUD ticks. An abrupt disconnect can leave the animation settings in the next world.
- For a forgotten password, verify the owner first. Issue `loongauth resetpassword <name>` and confirm within 30 seconds by repeating the command with ` confirm` appended. Send the code privately. The player has 15 minutes to use `/la reset <code> <new> <confirm>`. An expired reset needs a new code.
- Run `/la backup` from the host or console. Keep a separate copy of the snapshot, settings and `accounts.initialized` marker. Dedicated data lives in `loongauth/` at the server root. LAN data lives under `<world>/loongauth/`. Remove sensitive files before sharing a world.
- Stop the server before recovery. Keep the original folder. On a copy, check the SQLite snapshot with `PRAGMA quick_check` and compare `SELECT database_id FROM metadata` with the matching marker. Restore the verified database as `accounts.db` alongside that marker in a clean directory. Test authentication privately and review rolled-back resets and invitations before reopening.

See the [operator manual in Chinese](服主手册.md) and [test scope](验收清单.md).
