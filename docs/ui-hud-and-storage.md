# UI, HUD, and Storage

This document specifies the MiniMessage design system, inventory menus, in-match HUD cadence, SQL schema, ELO math, and PlaceholderAPI plus Vault contracts.

## Design system

All player-facing text uses Adventure MiniMessage. Default language is English. `messages.yml` holds every string. Code never hardcodes player-facing sentences except as a last-resort fallback if a key is missing, and a missing key is logged.

Palette:

| Token | Hex | Use |
| --- | --- | --- |
| `pitch` | `#1F8A4C` | positive football accent, Team A default |
| `away` | `#D7263D` | Team B default |
| `gold` | `#E0B225` | trophies, MVP, charge peak |
| `ice` | `#E8EEF2` | primary text |
| `muted` | `#8A97A3` | secondary text |
| `warn` | `#E09F3E` | warnings, yellow card |
| `danger` | `#C0392B` | errors, red card, fouls |
| `panel` | `#1B242C` | GUI titles and dark chrome |

Typography:

- Titles use `ice` and bold for the product name `Velin`.
- Body text uses `ice`.
- Hints use `muted`.
- No italic walls of text.
- No emojis.
- Custom glyphs use font `velin:hud` only when the pack is loaded.

Prefix: `<#1F8A4C>Velin</#1F8A4C> <muted>|</muted> `

Hex colors require client `1.16+`. On older clients, MiniMessage hex is downsampled by Adventure to the nearest legacy color.

## Localization

`messages.yml` keys are dotted English identifiers, for example:

- `command.no-permission`
- `command.player-only`
- `match.goal`
- `match.kickoff`
- `hud.bossbar`
- `gui.arena-browser.title`

Reload with `/velin admin reload` re-reads messages without restarting matches. Missing keys fall back to the bundled English defaults inside the JAR.

## Inventory GUI framework

Shared behavior:

- Holder object identifies the menu type, page, and arena context.
- All clicks in the top inventory are cancelled.
- Player inventory clicks that would shift items into the menu are cancelled.
- Pagination uses previous and next items on the bottom row.
- Back returns to the parent menu.
- Open and refresh run on the player's entity scheduler.
- Menus close on match start for that player, except the spectator path which may keep the arena browser closed already.

Six menus:

### Arena Browser

Command: `/velin arenas` or `/velin menu` then arenas.

Each arena icon shows name, format, player count, phase, and enabled state. Click quick-joins if a slot exists. Shift-click spectates. Pages of 21 arenas. Live refresh every 20 ticks while open.

### Team and Tactical Position Selector

Opens from the waiting lobby. Roles: `GOALKEEPER`, `DEFENDER`, `MIDFIELDER`, `FORWARD`. Shows current team counts and the player's selected role. Clicking a role stores the preference used by the balancer.

### Ball Skin and Cosmetic Picker

Shows the five ball skins with lock state and matches-played requirement. Click selects an unlocked skin. Locked skins send a muted requirement message. Preview uses the skin item model when the pack is loaded.

### Match Settings and Format Vote

Available in the waiting lobby. Players vote for rules preset, duration option, and surface if the arena allows votes. The majority at countdown wins. Ties keep the arena default. Admins can lock settings.

### Live Admin Arena Editor

Command: `/velin admin editor <arena>`  
Permission: `velin.admin.setup`

Click-to-set entries start the corresponding wizard step. Toggles visualizer layers. Runs the validator and shows failures as lore. Save and reload buttons call the same services as the commands. The editor cannot enable an invalid arena.

### Stats and Leaderboards

Command: `/velin stats`  
Shows the viewer's stats and global leaderboards for goals, assists, saves, wins, and ELO. Seasonal boards use the current season id from config, defaulting to the calendar year.

## In-match HUD

Audience: match players and spectators of that arena only.

### BossBar

- One BossBar per match, adventure mode.
- Title: Team A color and name, score, Team B color and name, clock, period.
- Progress: remaining fraction of the current period, or full during shootout.
- Color: green in play, yellow during restart, red during goal pause.
- Update cadence: every 10 ticks, and immediately on goal or period change.
- Hidden in Free-Play unless more than one player is present. Free-Play uses ActionBar telemetry instead.

### ActionBar

Update cadence: every 2 ticks while charging, diving, or holding; otherwise every 10 ticks.

Content priority:

1. Goalkeeper hold countdown
2. Kick charge meter and shot mode
3. Tackle or dive cooldown
4. Free-Play telemetry after a shot
5. Restart instruction for the restart taker

### Sidebar

Flicker-free packet scoreboard:

- Paper path may use the modern scoreboard API if it does not flicker.
- Packet path sends team and score packets without resetting the objective every tick.
- Lines: goals, assists, saves, touches for the viewer, plus team fouls in Official Rules.
- Lobby sidebar shows queue position and party size.
- Update on stat change, at most every 10 ticks.

### Titles

On goal:

- Title: `GOAL`
- Subtitle: scorer, assister if present, shot speed in km/h, distance in metres.
- Duration: 10 tick fade in, 40 tick stay, 10 tick fade out.
- Optional fireworks and particles, configurable, default on.

Full time title shows the winner or draw.

### MVP card

After `POST_MATCH`, arena chat receives a compact card:

- MVP name
- Goals, assists, saves
- Fastest shot of the match in km/h
- ELO delta for ranked matches

MVP formula: `goals * 5 + assists * 3 + saves * 3 + shotsOnTarget * 1 - fouls * 2`. Ties break by goals, then assists, then lower uuid string for determinism.

## HUD thread rules

- BossBar show, hide, and title updates run on each viewer's entity scheduler.
- Sidebar packets run on the viewer's entity scheduler.
- Creating a BossBar can happen on the arena region thread, then per-player show calls hop to entity schedulers.

## Storage

Default: SQLite file `plugins/Velin/data/velin.db`.

Optional: MySQL or MariaDB through HikariCP.

Config:

- `storage.type`: `sqlite` or `mysql`
- `storage.mysql.host`, `port`, `database`, `username`, `password`, `pool-size`
- `storage.season-id`

All SQL runs on the async scheduler. Match threads enqueue stat events. The async writer batches them. On disable, the plugin waits up to 5 seconds for the queue to flush.

Prepared statements only. Schema migrations live in code as ordered version steps. Table `velin_schema` stores the current version.

### Schema

`velin_schema`

- `version` integer primary key
- `applied_at` timestamp

`velin_players`

- `uuid` char(36) primary key
- `name` varchar(16)
- `goals` integer
- `assists` integer
- `saves` integer
- `wins` integer
- `losses` integer
- `draws` integer
- `matches` integer
- `win_streak` integer
- `best_win_streak` integer
- `fastest_goal_kmh` double
- `longest_goal_m` double
- `elo` integer
- `selected_skin` varchar(32)
- `updated_at` timestamp

`velin_matches`

- `id` char(36) primary key
- `arena_id` varchar(32)
- `format` varchar(16)
- `preset` varchar(16)
- `started_at` timestamp
- `ended_at` timestamp
- `score_a` integer
- `score_b` integer
- `ranked` boolean

`velin_match_players`

- `match_id` char(36)
- `uuid` char(36)
- `team` varchar(8)
- `role` varchar(16)
- `goals` integer
- `assists` integer
- `saves` integer
- `touches` integer
- primary key `(match_id, uuid)`

`velin_unlocks`

- `uuid` char(36)
- `skin_id` varchar(32)
- primary key `(uuid, skin_id)`

SQLite uses `TEXT` for uuid and timestamps. MySQL uses `VARCHAR` and `TIMESTAMP`. Migrations hide dialect differences behind a small SQL helper.

Indexes: `velin_players(elo)`, `velin_players(goals)`, `velin_matches(arena_id)`.

## ELO math

Default rating `1000`. K-factor `32` for the first 20 ranked matches, then `24`.

Expected score for team A against team B, using team average ratings:

```
Ea = 1 / (1 + 10 ^ ((Rb - Ra) / 400))
```

Actual score `Sa` is `1` for a win, `0.5` for a draw, `0` for a loss.

Each player on a team receives the same delta:

```
delta = round(K * (Sa - Ea))
```

Shootout results count as wins and losses, not draws. Abandoned unranked matches do not change ELO. A ranked leave that causes a forfeit counts as a loss for the leaving player's team only if config `ranked.forfeit-on-leave` is true; default true for ranked queues.

Free-Play never changes ELO.

## PlaceholderAPI

Soft-depend. Expansion identifier: `velin`.

Required placeholders:

- `%velin_goals%`
- `%velin_assists%`
- `%velin_saves%`
- `%velin_wins%`
- `%velin_losses%`
- `%velin_matches%`
- `%velin_elo%`
- `%velin_streak%`
- `%velin_fastest_goal%`
- `%velin_longest_goal%`
- `%velin_arena%` current arena id or empty
- `%velin_arena_status_<id>%` `disabled`, `idle`, `waiting`, `live`, or `unknown`

Placeholders read cached snapshots. They never query SQL on the main thread. Cache refresh is async every 5 seconds and immediately after a match flush for the involved players.

## Vault

Soft-depend. If Vault economy is present and `rewards.enabled` is true:

- Win reward default `25`
- Goal reward default `5`
- Assist reward default `2`
- Save reward default `3`

Rewards apply only to ranked or configured casual matches, never to Free-Play. Economy calls run async when the provider allows it; otherwise they hop to the global scheduler because many Vault providers are main-thread bound. Folia uses the global region scheduler for those calls.

If Vault is absent, rewards stay disabled and the plugin enables normally.

## Failure handling

- SQLite open failure disables stats persistence, logs the error, and keeps matches playable with in-memory stats for the session.
- MySQL connection failure falls back to SQLite if `storage.fallback-sqlite` is true, default true.
- A failed migration disables persistence and leaves the previous database file untouched.
