# LoongAuth 1.1 setup

## Upgrading from LoongAuth 1.0

Stop the server and save the entire account directory, including `accounts.initialized`, the configuration and the old JAR. Replace the old JAR and start privately. Before upgrading schema 1 to 2, LoongAuth verifies a snapshot in `loongauth/backups/before-v2-*.db`. It remains separate from rotating backups. Existing LoongAuth passwords, invitations and identities carry over. For rollback, stop the server and restore the old JAR, matching marker, configuration and pre-upgrade database together. Later changes will be lost.

Explicit settings and language files remain in place. Missing options use current defaults. The three bundled languages supply missing `v11.*` messages from the matching locale. Clickable chat hints fill only the command prefix. The countdown turns yellow at 30 seconds and red at 10 seconds. Verification feedback appears after 300 ms.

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

The initial limits are 8 to 128 Unicode code points, no whitespace. The game’s command length limit still applies. Registration and login each allow 300 seconds by default. Chat reminders repeat every 30 seconds unless configured otherwise.

## Operators

- The default `server.mode` is `AUTO`. Offline dedicated servers require authentication. Set `ON` to require passwords on online-mode servers or `OFF` to disable dedicated authentication. Restart after changes.
- LAN hosts are exempt. Use `<world>/serverconfig/loongauth.toml` for overrides. Guest accounts are local to each world.
- Fresh installs allow passwordless reconnects for 10 minutes after a normal disconnect from the same identity and address. Set `sessions.enabled = false` when players share an address or proxy. Set `sessions.timeoutMinutes` to adjust the window. Operators are excluded by default.
- Customize `config/loongauth/lang/*.json` and run `/la reload`. The bundled locales are English, Simplified Chinese and Traditional Chinese. Short titles expire within 20 advancing HUD ticks. An abrupt disconnect can leave the animation settings in the next world.
- For a forgotten password, verify the owner first. Issue `loongauth resetpassword <name>` and confirm within 30 seconds by repeating the command with ` confirm` appended. Send the code privately. The player has 15 minutes to use `/la reset <code> <new> <confirm>`. An expired reset needs a new code.
- Run `/la backup` from the host or console. Keep a separate copy of the snapshot, settings and `accounts.initialized` marker. Dedicated data lives in `loongauth/` at the server root. LAN data lives under `<world>/loongauth/`. Remove sensitive files before sharing a world.
- Stop the server before recovery. Keep the original folder. On a copy, check the SQLite snapshot with `PRAGMA quick_check` and compare `SELECT database_id FROM metadata` with the matching marker. Restore the verified database as `accounts.db` alongside that marker in a clean directory. Test authentication privately and review rolled-back resets and invitations before reopening.

## Login records

The console, LAN owner and authenticated operators with permission level 3 or higher can run the following queries. Only the caller receives the results. Pages contain up to eight entries.

| Command | Result |
| --- | --- |
| `/la info <name>` | Identity, state, creation time, last authentication and count since upgrade |
| `/la ip <name>` | Current connection, registration and last authenticated addresses. Check the current authentication state before interpreting the connection. |
| `/la iphistory <name> [page]` | First and last authentication and count per address |
| `/la iplookup <IP> [page]` | Accounts associated with an IPv4 or IPv6 literal |
| `/la alts <name> [page]` | Other accounts sharing addresses, counts and most recent association. A shared address cannot establish ownership. |

While authentication is active, the database always stores registration and successful authentication addresses. An old registration address may be unknown. Automatic sign-in at registration counts once. Failed attempts do not count. Registration without automatic sign-in saves the registration address only.

History defaults to 365 days since last use and 50 distinct addresses per account. Each limit can be disabled independently with zero. Cleanup runs on startup, after policy changes and daily. The registration and most recent authenticated addresses remain on the account and participate in lookups after history expires. Removing an account removes its active records. Backups can retain old data.

```toml
[logging]
detailed = false

[ipHistory]
retentionDays = 365
maxEntriesPerAccount = 50
showInLogs = false
```

Compact logs record authentication methods, administrative actions, timeouts, lockouts, logouts and password changes. Detailed logging adds stages, failures, early departures and worker timings. Address logging is independent. Minecraft, other mods and hosting panels may capture addresses or console output. Restrict access to logs, terminal output and backups.

See the [operator manual in Chinese](服主手册.md) and [test scope](验收清单.md).
