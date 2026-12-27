# LoongAuth 1.1.0

- New installations give players five minutes to register or log in. Clickable chat hints fill in the command prefix, and the countdown changes color at 30 and 10 seconds.
- Same-address reconnects are enabled for 10 minutes by default for non-operators. Disable them on shared networks and proxies.
- Added optional detailed authentication logs and four admin commands for address records — `/la ip`, `/la iphistory`, `/la iplookup` and `/la alts`.
- Authentication ticks now check only players waiting to sign in.

**Upgrading from LoongAuth 1.0** — Back up the account folder first. The mod creates a verified snapshot before upgrading the database. Existing accounts and explicit settings carry over. Registration and sign-in addresses are stored locally, even when address logging is off.

Minecraft 1.21.1 · NeoForge 21.1.236+ for 1.21.1 · Java 21 · Incompatible with AuthShield.
