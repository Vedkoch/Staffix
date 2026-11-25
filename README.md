# Staffix 1.5.0

A staff control panel for **Paper 26.2**. One command, `/staff <player>`, opens a menu with everything staff need:
bans, mutes, warns, kicks, freeze, alt checking, punishment history, inventory snapshots, live inventory editing, staff roles,
reports, chat / command / transaction / spawner history, a weekly staff leaderboard and Discord logs.

* All commands and permissions are **operator only by default**.
* Non-operators get access **only** through permissions you give them in **LuckPerms**.
* Every ban / mute length is its own permission, so a trial staff member can never perm-ban anyone.
* The look of every menu (slots, items, names, lore) is editable in `menus.yml`.

> This source has **not been compiled or tested on a server yet**. Build it with the steps below and test on a copy of your server first.

## Contents
1. [Build and install](#build)  2. [Commands](#commands)  3. [Control panel](#the-control-panel-staff-player)
4. [Transactions and spawner history](#transactions-and-spawner-history)  5. [Staff roles](#staff-roles-staff-manage-operators-only)
6. [Discord logs and leaderboard](#discord-logs-and-the-weekly-leaderboard)  7. [Staff mode, freeze, combat](#frozen-players)
8. [Permissions](#permissions-and-luckperms)  9. [Data files](#data-files)  10. [Changelog](#changelog)  11. [License](#license)

---

## Build

Requirements: **Java 25** (Paper 26.x needs it) and either Maven or Gradle.

**Maven**
```
mvn clean package
```
The jar is `target/Staffix-1.5.0.jar`.

**Gradle**
```
gradle wrapper        # one time only, creates ./gradlew
./gradlew build       # Windows: gradlew.bat build
```
The jar is `build/libs/Staffix-1.5.0.jar`. Gradle needs to be version 9.1 or newer to run on Java 25.

Put the jar in your server's `plugins/` folder and start the server. Files created in `plugins/Staffix/`:

| File | Purpose |
|---|---|
| `config.yml` | Messages, ban/mute ladders, freeze text, snapshot settings, other-plugin commands |
| `menus.yml` | The "skin" of every menu: slot, material, name, lore |
| `data/` | Player data, IP index, snapshots, logs, roles, reports, leaderboard (don't edit while the server runs). See [Data files](#data-files) |

If the build says it cannot find `paper-api`, open `pom.xml` and replace `[26.2.build,)` with an exact build number
(for example `26.2.build.56-alpha`). Use `build.gradle.kts` the same way.

---

## Commands

| Command | What it does | Permission |
|---|---|---|
| `/punish <player>` | Opens the control panel (main command) | `staffix.menu` |
| `/staff <player>` | Same as `/punish` | `staffix.menu` |
| `/staff leave` | Leave staff mode and teleport back to where you entered it | `staffix.staffmode` |
| `/spectator` | While in staff mode: switch spectator mode on / off | `staffix.staffmode` |
| `/freeze <player>` / `/unfreeze <player>` | Freeze / unfreeze | `staffix.freeze` / `staffix.unfreeze` |
| `/staffban <player> <offence> <duration>` (alias `/sban`) | Ban from the ladder | tier permission |
| `/staffmute <player> <offence> <duration>` (alias `/smute`) | Mute from the ladder | tier permission |
| `/staffunban <player>` (alias `/sunban`) | Unban | `staffix.unban` |
| `/staffunmute <player>` (alias `/sunmute`) | Unmute | `staffix.unmute` |
| `/punishhistory <player>` | Punishment history menu | `staffix.history` |
| `/alts <player>` | Linked accounts and IPs | `staffix.alts` |
| `/invsnap <player>` | Join / leave / playing / death snapshots | `staffix.snapshots` |
| `/deathsnap <player>` | Death snapshots | `staffix.deathsnapshots` |
| `/liveinv <player>` | Edit live inventory | `staffix.liveinv` |
| `/staff manage` | Create staff roles, hierarchy, commands and members | server operators only |
| `/stafftop` | Weekly staff leaderboard menu | `staffix.leaderboard` |
| `/staffix discord test` | Send a test message to both Discord channels | `staffix.admin` |
| `/staffix discord board` | Refresh the Discord leaderboard message now | `staffix.admin` |
| `/sc [message]` | Staff chat (message once, or toggle) | `staffix.staffchat` |
| `/warn <player> <reason>` | Warn a player (shows in history) | `staffix.warn` |
| `/kick <player> [reason]` | Kick a player with a reason (shows in history) | `staffix.kick` |
| `/transactions <player>` | A player's shop / auction / coinflip / order / payment history | `staffix.transactions` |
| `/spawner history <player>` (alias `/spawnerhistory <player>`) | Where a player broke and placed spawners | `staffix.spawners` |
| `/report <player> <reason>` | Report a player to the staff | everyone |
| `/reports` | List of reports (not a player panel) | `staffix.reports` |
| `/staffix reload` | Reload config and menus | `staffix.admin` |

Offline players work for everything except the live inventory. Names are tab-completed from players who have joined.

---

## The control panel (`/staff <player>`)

Grey stained glass forms the outer layer. Buttons the viewer has no permission for are shown as a red barrier marked "locked".

| Item | Action |
|---|---|
| Player head | Status: online, banned, muted, frozen, linked accounts |
| **Anvil** | Linked alts and IPs menu. Click an alt to open their panel |
| **Soul torch** | Freeze. The player gets a "You are frozen" title that repeats. When frozen the item changes to a redstone torch to unfreeze |
| **Netherite sword** | Ban menu: pick the offence, then the duration |
| **Netherite axe** | Mute menu: pick the offence, then the duration |
| **Totem of undying** | Unban |
| **Shield** | Unmute |
| **Book** | Punishment history: Bans, Mutes, Unbans, Unmutes |
| **Chest** | Inventory snapshots: On Join, On Leave, While Playing, On Death, Backups |
| **Ender chest** | Death snapshots |
| **Bundle** | Live inventory: edit or clear the player's real inventory |
| **Ender eye** | Live ender chest: take, add or clear items |
| **Emerald** | Transaction history (shop, auction house, coinflip, orders, payments) |
| **Spawner** | Spawner history: where and when the player broke / placed spawners |
| **Oak sign** | Chat history: last 50 messages and private messages |
| **Command block** | Command history: last 50 commands |
| **Torch** | Report history of the player |
| **Diamond pickaxe / hoe** | Warn / kick (ready-made reasons or a typed one) |
| **Ender pearl** | Teleports you to the player in **staff mode** (see below) |
| **Door** | Runs the homes command for the player |
| **Shulker box** | Runs the vault command for the player |

### Ban ladder
| Offence | Durations |
|---|---|
| Alting | 1d, 3d, 7d, 15d, 30d, permanent |
| Hacking / Cheating | 7d, 15d, 30d, 2 months, permanent |
| Minor Cheats | 1d, 3d, 7d, 15d, 30d, permanent |

### Mute ladder (all offences: Swearing, Spamming, Abusing, Advertising)
10 min, 1 hour, 10 hours, 1 day, 3 days, 10 days, permanent.

The next step on the ladder is highlighted in the duration menu, based on how many times the player was already
punished for that offence. Permanent punishments ask for a confirm click (`confirm-permanent` in `config.yml`).
Banned players see a ban screen with reason, length, expiry and ban ID. Bans and mutes expire on their own.

### Snapshots
* Taken automatically **on join**, **on leave**, **every 15 minutes** (`snapshots.interval-minutes`) and **on death**.
* Each snapshot is a read-only replica of the inventory, laid out like a real inventory (armor and offhand included).
* **Death snapshots** also store: the player's ping, the server's average ping, average TPS, death coordinates,
  reason of death, killer, and a combat flag. The flag says **Yes** when the player was still in PvP combat (20 second timer), logged out in combat, or was killed by any entity.
* Old snapshots are deleted when a type goes over its limit (`snapshots.max-per-type`).

### Live inventory, ender chest and restore
* **Live inventory** (bundle) shows the player's real inventory; anything you move, take or add is applied to the player instantly and the player's own changes show up in your view. The player must be online. You can take anything out, put things in, or press **Clear Inventory** (lava bucket) to remove
  everything including armor. Clearing asks for confirmation and saves a **Backup** snapshot first.
  Permission to clear: `staffix.liveinv.clear`.
* **Live ender chest** (ender eye in the panel, or the ender chest button inside the live inventory): the player's real
  ender chest. Take, add or clear items any time. Permission: `staffix.enderchest`. The player must be online.
* **Restore:** open any snapshot (join, leave, playing, death or backup) and press **Restore to player** (green dye).
  It replaces the player's whole inventory, armor included, with that snapshot. The inventory they had is saved as a
  **Backup** snapshot first, so a restore can be undone. Permission: `staffix.snapshots.restore`. The player must be online.
* **Vault:** the shulker box only runs the command of your vault plugin (`external-commands.vault`). Whether staff can
  take items from or clear someone's vault is decided by that plugin and its permissions, not by Staffix.

### Transactions and spawner history
Both are **read-only, paged menus** (45 entries per page, newest first) that open from the panel (`/punish <player>`) or by command,
and both work for **offline** players too. The Back button returns to the panel (or closes the menu when opened by command).
The menu items are hidden from staff without the permission (`hide-locked-buttons`).

**Transactions (emerald, `/transactions <player>`, `staffix.transactions`)**
* Staffix does not depend on any shop plugin. It records every **command** a player runs that is listed under
  `transactions.commands` in `config.yml`: by default `/shop /buy /sell /sellall /ah /auction /auctionhouse /bid /cf /coinflip /order /orders /pay /bazaar /market /trade`.
* Each entry shows the label (Shop, Auction House, Coinflip ...), the full command text typed, the time and how long ago, and the world / coordinates.
* Add your own plugin's commands (one line per command or alias): `transactions.commands.<command>: "<label>"`, then `/staffix reload`.
* **Limit:** this is a log of commands the server *accepted*. It cannot see whether the other plugin then completed the sale (for example
  "not enough money"), and purchases clicked inside a shop GUI are not separate commands. For exact money movement a hook into your
  economy / shop plugin would be needed.
* Cancelled commands (muted, frozen, blocked in staff mode) are not recorded. Last `transactions.max-entries` (200) per player.

**Spawner history (spawner, `/spawner history <player>`, `staffix.spawners`)**
* **Broke:** spawner type, the exact block coordinates and world, the time, and the tool used (`Hand`, `Diamond Pickaxe (Silk Touch)` ...).
* **Placed:** spawner type, the exact block coordinates and world, and the time.
* Only spawners the server really allowed are recorded (cancelled breaks / places, for example in protected claims, are skipped).
  Spawners destroyed by explosions or other plugins are not recorded. Last `spawners.max-entries` (200) per player.
* If another plugin (Essentials, for example) already owns `/spawner`, use `/staffix:spawner history <player>` or `/spawnerhistory <player>`.

**With roles:** in `/staff manage` > a role > **Commands**, there are two toggles, **Transactions** (emerald) and **Spawner history**
(spawner). Roles created before this version have them **off** until you switch them on (or press *Enable all*).

### Staff roles (`/staff manage`, operators only)
Roles replace a permission plugin for Staffix: permissions are given only through this menu.
* The chest **is** the hierarchy: slot 1 (top-left) is the highest role, then left to right, top to bottom. Click an empty slot,
  type a name in chat, and the role is created. **Shift-click** a role, then click any slot to move it (a role there swaps places).
* Click a role to see its **members**. Click **Add a player** (type their name; one role per player) or click a member head:
  **Promote** / **Demote** (one rank up or down), **Remove from staff**, **Staff logs** and **Commands used** (their 50 latest commands).
  The **Role settings** button opens the role itself: **Commands** (toggle what it may use - green and glowing = enabled,
  plus Enable all / Disable all), **Rename** and **Remove staff role** (click twice to confirm).
* Staff logs record bans, mutes, unbans, unmutes, warns, kicks, freezes, report reviews and role changes
  (`data/staff-log.yml`, last 3000 entries).
* Role members get their permissions through a permission attachment, updated instantly. In the `/punish <player>` panel
  they only see the buttons they can use (`hide-locked-buttons: false` shows locked barriers again).
* Hierarchy: a role member can only warn, kick, ban, mute or freeze staff in a **lower** role. Equal or higher roles are protected
  (operators and `staffix.target.staff` still bypass). Roles live in `plugins/Staffix/data/roles.yml`.
* Ban and mute give every offence and duration; if you need per-duration tiers for one rank, use the `staffix.ban.<offence>.<duration>`
  permissions in LuckPerms (both systems work together).

### Discord logs and the weekly leaderboard
**What goes to Discord (staff-logs channel, one embed each):** bans, mutes, unbans, unmutes, warns, kicks, freezes / unfreezes
(who froze whom and when), staff mode on/off and spectator on/off with how long it lasted, report reviews, role changes,
automatic bans (logged out while frozen) and, if enabled, staff coming online / going offline. Every embed shows the staff
member, the player, details and the time (it shows in each viewer's own time zone).
No bot is needed: Staffix posts through **channel webhooks**.

**Leaderboard:** every ban, mute, warn or kick is worth **3 points** (`leaderboard.points-per-punishment`). `/stafftop` opens the
menu (gold / silver / bronze heads, points, ban/mute/warn/kick counts, all-time punishments, time until reset, **last week** toggle;
operators also get the **staff activity feed** button). The same board lives in Discord as one message that Staffix edits in place.
Once a week (default Monday 00:00 UTC, change `leaderboard.reset`) the finished week is posted as **Weekly Staff Winners**,
every point is removed and the board starts again. Data: `data/leaderboard.yml`.

**Setup**
1. Put `Staffix-<version>.jar` in `plugins/` and start the server once. `plugins/Staffix/config.yml` is created.
2. In Discord make two channels (for example `#staff-logs` and `#staff-leaderboard`) and make them staff-only.
3. For each channel: Edit Channel > Integrations > Webhooks > New Webhook > Copy Webhook URL.
4. Open `plugins/Staffix/config.yml` in the file manager. In the `discord:` section set `enabled: true`, paste the first link into
   `activity-webhook` and the second into `leaderboard-webhook`. Set `leaderboard.reset.timezone` to your time zone.
   (If your config.yml is older, copy the `discord:` and `leaderboard:` blocks from this README's config or delete the file to regenerate it.)
5. In game or console run `/staffix reload`, then `/staffix discord test`. Both channels should show "Staffix is connected".
6. `/staff manage`: give your roles the **Staff leaderboard** permission (and the others they need). Done.

Notes: the leaderboard message is created automatically the first time; if someone deletes it Staffix posts a new one.
The server must be allowed to reach `discord.com` over HTTPS. Webhook links are secrets - do not share them.

### Staff chat, chat history and command history
* `/sc <message>` sends one message to everyone with `staffix.staffchat`; `/sc` alone toggles staff chat so everything you type
  goes to staff (and is not shown or logged as public chat). Format: `staffchat.format`.
* The panel has an **oak sign** (last 50 messages: public chat and private messages such as `/msg`) and a **command block**
  (last 50 commands). Both open from `/punish <player>` and go back to it. Data lives in `data/activity/<uuid>.yml`.
  Commands in `activity.hidden-commands` (login, register...) are stored as `/login ***`. Muted or cancelled messages are not logged.

### Warn and kick
* `/warn <player> <reason>` and the **diamond pickaxe** in the panel; `/kick <player> [reason]` and the **diamond hoe**.
  From the panel a menu offers ready-made reasons (`warn.reasons` / `kick.reasons` in `config.yml`) or a custom reason typed in chat.
* The target must be online. Both are saved in the player's punishment history (new Warnings and Kicks categories).
* Note: these commands replace vanilla `/kick` for everyone with the permission.

### Reports
* Any player can use `/report <player> <reason>`. There is a per-player cooldown, a reason length limit and no duplicate open
  reports on the same player (`reports:` in `config.yml`).
* Everyone with `staffix.reports` gets an alert in chat (click it to open `/reports`).
* A player's panel (`/staff <player>`) shows `Reports: N open` in the head item.
* `/reports` lists all open reports. Click one: **green concrete = resolved, red concrete = denied**. The reporter is told the result
  if they are online.
* A reviewed report stays in the list (greyed out, with a countdown) for `reports.keep-minutes` (60) and then disappears from `/reports`.
* The **torch** in a player's panel (`/punish <player>`) opens that player's full report history (open, resolved and denied);
  reports are never deleted, so the history is permanent.
  Reports are stored in `plugins/Staffix/data/reports.yml`.
* Existing servers: add `- "<gray>Reports: <white>{reports}"` to `main.items.info.lore` in your own `menus.yml` (or delete it to
  regenerate), because existing lore lists are not merged automatically.

### Frozen players
* Take **no damage** (including fall, fire, drowning, hunger), and armor and tools lose **no durability**.
* Cannot drop, swap, eat, pick up, move or click items, so their inventory and armor can't be emptied or lost.
  If something still kills them (for example `/kill`), they **keep their inventory** and nothing drops.
* **Logging out while frozen bans them for 1 hour automatically.** Staff with `staffix.notify` are told.
  They are still frozen when they rejoin. Change this under `freeze.logout-ban` in `config.yml`.
  Server shutdowns and kicks never trigger it.

### Combat log
A small countdown such as `⚔ 17s` appears just **above the hotbar** for 20 seconds after a player-vs-player hit (no boss bar).
It changes to `✔ safe` when it ends. Minecraft cannot resize or move a title, so the exact centre of the screen
(`combat.display: SUBTITLE`) is bigger and fixed. The text itself can be changed with `combat.format`.
* **Logging out in combat counts as a death:** the player is killed, items drop as normal, a death snapshot is saved,
  and everyone sees the message from `combat.logout-message`.
* **You can't put yourself in combat:** your own ender pearl, your own wind charge or your own arrow never starts it.
  Only a hit from a different player does. Staff in staff mode never take part.
* Combat logouts are **not** written to the staff log or to Discord; the only record is the death snapshot and the public message.
* It has no button in the `/punish` menu. Everything is in the `combat:` section of `config.yml`.

### Staff mode (ender pearl)
Click the ender pearl to teleport to the player. Your location, game mode and flight state are saved first.

* You stay **visible** to everyone, are **invulnerable** (god mode) and can **fly**.
* You **cannot** break or place blocks, use buckets, hit or damage anything, shoot projectiles, drop or pick up
  items, or trample crops / press plates. Mobs ignore you.
* You can **only use Staffix commands** (`/punish`, `/staff`, `/freeze`, `/staffban`, `/spectator` ...).
  Normal commands such as `/tpa` are blocked. Extra allowed commands can be listed in `config.yml`
  under `staff-mode.allowed-commands`. Anyone with `staffix.staffmode.commandbypass` ignores this limit.
* `/spectator` switches to real spectator mode and back (only works in staff mode).
* `/staff leave` restores your old game mode and teleports you back to where you first entered staff mode.
  Clicking the pearl again on another player keeps the original return point.
* Logging out or stopping the server also takes you out of staff mode and back to the saved spot.

**Limit:** the F3 debug screen is a client feature and the server cannot switch it off for one player, so it can't be
blocked by a plugin. The only server option is the `reducedDebugInfo` game rule, which hides coordinates for everyone in
that world, so Staffix does not touch it.

### Door and shulker box
These run a command from another plugin **as the staff member**, so the button only works if you have a plugin that
provides it. Set the commands in `config.yml`:
```yaml
external-commands:
  homes: "homes {player}"
  vault: "vault {player}"
```
`{player}` is the target's name and `{uuid}` their UUID. Change them to match your plugins, for example
`pv {player} 1` for PlayerVaults. The staff member also needs that plugin's own permission.

---

## Permissions and LuckPerms

Everything defaults to **OP**. Operators can do everything. Everyone else needs the permission in LuckPerms.

### Feature permissions
`staffix.menu` (open `/staff`), `staffix.alts`, `staffix.alts.ip` (see IP addresses),
`staffix.freeze`, `staffix.unfreeze`, `staffix.unban`, `staffix.unmute`, `staffix.history`,
`staffix.snapshots`, `staffix.deathsnapshots`, `staffix.liveinv`, `staffix.liveinv.clear`, `staffix.enderchest`, `staffix.snapshots.restore`, `staffix.reports`, `staffix.warn`, `staffix.kick`, `staffix.staffchat`, `staffix.leaderboard`, `staffix.chatlog`, `staffix.cmdlog`, `staffix.transactions`, `staffix.spawners`, `staffix.staffmode`, `staffix.homes`, `staffix.vault`,
`staffix.notify` (see punishment alerts and alt alerts), `staffix.admin` (reload).

### Ban and mute tier permissions
Format: `staffix.ban.<offence>.<duration>` and `staffix.mute.<offence>.<duration>`.

Offence ids: bans `alting`, `hacking`, `minor_cheats`. Mutes `swearing`, `spamming`, `abusing`, `advertising`.
Duration keys: `10m`, `1h`, `10h`, `1d`, `3d`, `7d`, `10d`, `15d`, `30d`, `60d`, `perm`.

Wildcards: `staffix.ban.hacking.*`, `staffix.ban.*`, `staffix.mute.*`, `staffix.*`.
Tiers you don't hold appear as locked barriers in the menu and are refused in the commands.

### Protecting the owner
* `staffix.exempt` makes a player impossible to punish or freeze by staff. Give it to owners and admins.
  It is part of `staffix.*`, so anyone holding `staffix.*` is exempt too.
* `exempt-players` in `config.yml` does the same by name or UUID.
* Staff cannot punish other staff (anyone with `staffix.menu`) unless they have `staffix.target.staff`.
* Nobody can punish themselves. The console is never blocked.

### Example LuckPerms setup
```
# Trial staff: short mutes, short bans, no permanent anything
/lp group trial permission set staffix.menu true
/lp group trial permission set staffix.notify true
/lp group trial permission set staffix.freeze true
/lp group trial permission set staffix.unfreeze true
/lp group trial permission set staffix.history true
/lp group trial permission set staffix.alts true
/lp group trial permission set staffix.mute.swearing.10m true
/lp group trial permission set staffix.mute.swearing.1h true
/lp group trial permission set staffix.mute.spamming.10m true
/lp group trial permission set staffix.mute.spamming.1h true
/lp group trial permission set staffix.ban.minor_cheats.1d true

# Moderator: everything below permanent
/lp group mod parent add trial
/lp group mod permission set staffix.mute.* true
/lp group mod permission set staffix.mute.*.perm false
/lp group mod permission set staffix.ban.alting.* true
/lp group mod permission set staffix.ban.minor_cheats.* true
/lp group mod permission set staffix.ban.hacking.* true
/lp group mod permission set staffix.ban.alting.perm false
/lp group mod permission set staffix.ban.hacking.perm false
/lp group mod permission set staffix.ban.minor_cheats.perm false
/lp group mod permission set staffix.unban true
/lp group mod permission set staffix.unmute true
/lp group mod permission set staffix.snapshots true
/lp group mod permission set staffix.deathsnapshots true
/lp group mod permission set staffix.alts.ip true

# Owner: everything, and protected from staff
/lp group owner permission set staffix.* true
/lp group owner permission set staffix.exempt true
/lp group owner permission set staffix.target.staff true
```
If LuckPerms does not understand a wildcard in the middle of a node, set each tier on its own. For example
`/lp group mod permission set staffix.mute.spamming.1d true`.

---

## Other behaviour

* **Freeze**: the player cannot move, build, break, interact, drop or pick up items, attack, use commands or click
  their inventory. The frozen state survives a relog. If they log out, online staff are alerted.
* **Mute**: blocks chat and the commands listed in `mute.blocked-commands`.
* **Alt detection**: every IP a player joins from is recorded. Alts are all accounts sharing at least one IP. Staff with
  `staffix.notify` get an alert when a player with linked accounts joins (`alt-alert`).
* **Messages**: all text uses MiniMessage (`<red>`, `<bold>`, `<gradient:...>`) and can be changed in `config.yml`.
* **Reload**: `/staffix reload` reloads `config.yml` and `menus.yml`. It also rebuilds the tier permissions, so
  new durations or offences you add take effect.

## Customising the menus

Open `menus.yml`. Each button has `slot`, `material`, `name`, `lore` and optional `glow: true`. The grey glass frame is
the `filler` section at the top. Slots count from 0 at the top-left (row 1 = 0-8, row 2 = 9-17 ... row 6 = 45-53).
Add or rename offences in `config.yml` under `bans:` and `mutes:`, and the menus and permissions follow.

## Data files
All in `plugins/Staffix/data/` (do not edit while the server runs):

| File / folder | Content |
|---|---|
| `players/<uuid>.yml` | Bans, mutes, warns, kicks, history, IPs, frozen flag |
| `index.yml` | Name and IP index (alt detection) |
| `snapshots/<uuid>.yml` | Inventory snapshots |
| `activity/<uuid>.yml` | Last 50 chat messages and 50 commands |
| `transactions/<uuid>.yml` | Transaction history (capped) |
| `spawners/<uuid>.yml` | Spawner break / place history (capped) |
| `roles.yml` | Staff roles, hierarchy, commands, members |
| `staff-log.yml` | Last 3000 staff actions |
| `reports.yml` | All reports |
| `leaderboard.yml` | Weekly points, all-time counts, last week, Discord message id |

## Changelog
* **1.5.0** - Transactions (emerald, `/transactions`) and spawner history (spawner, `/spawner history`), both with role toggles in `/staff manage`
  and permissions `staffix.transactions` / `staffix.spawners`. Staff activity logs to Discord, weekly staff leaderboard (menu and Discord),
  3 points per punishment. Staff roles and hierarchy, reports, warn / kick, staff chat, chat and command history, combat log, staff mode.
* **Earlier** - Bans / mutes ladder, freeze, alts, snapshots, live inventory and ender chest, restore.

## Project layout

```
Staffix/
  pom.xml, build.gradle.kts, settings.gradle.kts
  src/main/resources/  plugin.yml, config.yml, menus.yml
  src/main/java/dev/staffix/
    Staffix.java, Perms.java, Durations.java, Text.java, Items.java, Util.java
    command/   StaffCommands
    data/      DataManager, PlayerData, Punishment, Snapshot
    listener/  PlayerListener, FreezeListener, StaffModeListener, ActivityListener, HistoryListener
    manager/   PunishmentService, FreezeManager, SnapshotManager, CombatTracker, StaffModeManager,
               PlayerHistory (transactions + spawners), ActivityLog, StaffLog, Leaderboard, ReportManager, RoleManager, StaffChat, PromptManager
    menu/      MainMenu, AltsMenu, OffenceMenu, DurationMenu, ConfirmMenu, HistoryMenu, HistoryListMenu,
               SnapshotTypeMenu, SnapshotListMenu, SnapshotViewMenu, LiveInventoryMenu, ...
```

---

## License

Copyright (C) 2026 **Vedkoch**

Staffix is free software, released under the **GNU General Public License v3.0 or later** (GPL-3.0-or-later). The full text is in the
[`LICENSE`](LICENSE) file. In short:

* You may use, study, modify and share Staffix, and you may **sell** copies of it.
* Anyone who shares a copy or a modified version (free or paid) must give the buyer / receiver the **source code** under the same GPL license
  and must keep the copyright notice and the name of the original author.
* There is **no warranty**. The software is provided as is.

The official, supported builds are the ones published by Vedkoch. Selling a build does not stop others from sharing it,
because the GPL gives every owner of a copy the right to redistribute it.
