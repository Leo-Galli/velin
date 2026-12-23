# Velin Architecture

Velin is a multi-module Minecraft plugin for association football. This document defines module boundaries, Gradle layout, Java 21 conventions, Folia-aware scheduling, PacketEvents relocation, the version capability matrix, and the public API.

## Runtime goals

- One production JAR from `plugin-dist` runs on Paper, Purpur, Spigot, and Folia.
- First-class experience on Minecraft `1.21.4+` Paper with `ItemDisplay`, `Interaction`, MiniMessage, and the native resource pack API.
- Honest degradation on older servers and clients.
- Deterministic ball simulation independent of the server tick renderer.
- Unlimited concurrent arenas with no shared mutable match state.

## Module graph

```
                    +----------------------+
                    |     plugin-dist      |
                    | shadow + relocation  |
                    +----------+-----------+
                               |
          +--------------------+--------------------+
          |                                         |
+---------v----------+                   +----------v---------+
|  platform-paper    |                   |  platform-legacy   |
|  1.21+ display     |                   |  PacketEvents      |
+---------+----------+                   +----------+---------+
          |                                         |
          +--------------------+--------------------+
                               |
                        +------v------+
                        |    core     |
                        +--+-------+--+
                           |       |
                     +-----v-+   +-v------+
                     |  api  |   |physics |
                     +-------+   +--------+

resourcepack-generator runs at build time and feeds zip + SHA-1 into plugin-dist resources.
```

### api

Package root: `io.github.leogalli.velin.api`.

Responsibilities:

- Immutable public DTOs.
- Service interfaces obtained from the plugin services manager or a static `VelinApi` accessor registered on enable.
- Custom events.

Allowed dependencies: Java 21, Bukkit `Event` / `Cancellable` / `Player` types required by public events.

Forbidden dependencies: `core`, `physics` implementation classes, PacketEvents, HikariCP.

Public services:

- `ArenaService` — list arenas, get arena snapshot, validate, enable, disable.
- `MatchService` — get match by arena or player, join, leave, spectate.
- `BallPhysicsEngine` — read-only access to the last published ball snapshot and the active physics preset. Mutation of ball state goes through match controls, not through arbitrary API callers, except for a documented admin impulse method used by training tools.
- `StatsService` — player stats and leaderboard pages.

Public events:

| Event | Cancellable | Fired when |
| --- | --- | --- |
| `MatchStartEvent` | yes, before kickoff lock | A match leaves countdown and starts |
| `MatchEndEvent` | no | A match reaches full time or abandonment |
| `GoalScoredEvent` | yes, before score increment | The full ball has crossed the goal line in the goal mouth |
| `BallKickEvent` | yes | A player kick, header, volley, punt, or throw impulse is about to apply |
| `BallTackleEvent` | yes | A standing or sliding tackle wins or contests the ball |
| `GoalkeeperSaveEvent` | no | A goalkeeper catch, parry, or dive contact prevents a goal-bound ball |

All event payloads use immutable snapshots. Listeners must not retain live internal match objects.

### physics

Package root: `io.github.leogalli.velin.physics`.

Pure Java 21. No Bukkit. Owns vectors, quaternions, ball state, integrator, forces, collisions, goal-line geometry, and presets. Unit-tested without a server.

### core

Package root: `io.github.leogalli.velin.core`.

Owns arena persistence, match state machines, rules, queues, matchmaking, control orchestration, localization keys, HUD view-models, storage repositories, and integration adapters. Core talks to the world only through platform ports:

- `BallRenderer`
- `SoundBus`
- `HudSink`
- `WorldQuery`
- `PlatformScheduler`
- `PlayerGateway`

### platform-paper

Implements core ports for Paper `1.21+`. Uses real `ItemDisplay` and `Interaction` entities. Registers Paper lifecycle listeners. Detects Folia with `ServerBuildInfo.buildInfo().isBrandCompatible(Key.key("papermc", "folia"))` when that API is present, otherwise by class presence of Folia schedulers.

### platform-legacy

Implements the same ports with PacketEvents for servers or clients that cannot use the Paper display path, and for Spigot. Selects an adapter from the detected server version and per-player client version when ViaVersion is present.

### resourcepack-generator

Java application module executed by Gradle. Writes the pack tree, zips it with stable entry order and timestamps, hashes it, and copies the zip plus manifest into `plugin-dist` resources.

### plugin-dist

Depends on core and both platform modules. Shadow JAR relocates bundled libraries. Contains the JavaPlugin main class, `plugin.yml`, and `paper-plugin.yml`.

## Gradle setup

- Gradle Kotlin DSL.
- Version catalog: `gradle/libs.versions.toml`.
- Java 21 toolchain on every module.
- Wrapper committed.
- Repositories: Maven Central, PaperMC `https://repo.papermc.io/repository/maven-public/`, CodeMC `https://repo.codemc.io/repository/maven-releases/` and snapshots for PacketEvents, PlaceholderAPI repo, Vault repo as needed.
- Compiler arguments treat warnings as errors.
- JUnit 5 on every module that has tests.
- Shadow plugin on `plugin-dist` only.

Suggested catalog libraries, with versions resolved at implementation time against current releases:

- Paper API `1.21.x` compile-only for `platform-paper` and `plugin-dist`.
- Spigot API compile-only for `platform-legacy` where Paper API is unavailable.
- PacketEvents Spigot artifact, current 2.x line. As of December 2026 the current release is `2.15.1`. Implementation sessions must re-check the current release and pin it in the catalog.
- Adventure API is provided by Paper at runtime. Spigot fallback bundles MiniMessage relocated under `io.github.leogalli.velin.libs.kyori` when the server does not provide Adventure.
- HikariCP, SQLite JDBC, MariaDB or MySQL JDBC.
- Optional compile-only PlaceholderAPI and Vault.

`plugin-dist` archive name: `Velin-<version>.jar`.

## Java 21 conventions

- Packages match module purpose under `io.github.leogalli.velin`.
- Public API types are records or final classes with unmodifiable collections.
- No wildcard imports.
- No raw threads except the HTTP pack server and Hikari pool, both shut down on disable.
- Prefer `sealed` state types for match phases.
- Logging uses the plugin logger. No `System.out` in runtime modules.
- English identifiers. No abbreviations that hide football meaning: use `goalkeeper`, not `gk`, in public API names. Internal role enums may use `GOALKEEPER`, `DEFENDER`, `MIDFIELDER`, `FORWARD`.

## Platform abstraction and Folia

`PlatformScheduler` methods:

- `runGlobal(Runnable)` and `runGlobalLater(Runnable, ticks)` and `runGlobalTimer(...)` for plugin-wide bookkeeping that does not touch a world.
- `runAt(Location, Runnable)` and repeating location tasks for arena region work: ball spawn, particles, block snapshot restore.
- `runOn(Entity, Runnable)` and entity timers for display updates, player teleports, and inventory opens.
- `runAsync(Runnable)` and async repeating tasks for SQL, pack HTTP, and rating recalculation.

Paper and Folia mapping:

- Global -> `Server.getGlobalRegionScheduler()`
- Location -> `Server.getRegionScheduler()`
- Entity -> `Entity.getScheduler()`
- Async -> `Server.getAsyncScheduler()`

Folia rules encoded in core:

- Never use the region scheduler for entity mutations. Entity schedulers follow the entity across regions.
- Never use the global scheduler to edit blocks or entities.
- Match tick for an arena is a location task at the pitch centre. If the ball crosses a Folia region boundary, the next ball update is scheduled at the ball's new location.
- Player HUD updates run on the player's entity scheduler.
- Cross-arena communication uses immutable messages queued onto the target arena's location scheduler.

Spigot mapping: all non-async methods run on the Bukkit main thread. Async remains async. The plugin still functions, without region parallelism.

`plugin.yml` and `paper-plugin.yml` both set `folia-supported: true` after the scheduler abstraction is in place. Spigot ignores that flag.

Disable sequence:

1. Stop accepting commands that start matches.
2. End or freeze matches on their owning schedulers.
3. Remove ball displays, interactions, visualizers, and HUD elements.
4. Stop the pack HTTP server.
5. Flush storage and close Hikari.
6. Uninject PacketEvents if it was injected.
7. Cancel remaining scheduler tasks.

## PacketEvents relocation and soft-depends

PacketEvents is bundled, never assumed to exist as a standalone plugin.

Official bundling requires relocation of both roots:

- `com.github.retrooper.packetevents` is the API.
- `io.github.retrooper.packetevents` is the implementation. Without it PacketEvents cannot function.

Velin relocation targets:

- `com.github.retrooper` -> `io.github.leogalli.velin.libs.packetevents.retrooper`
- `io.github.retrooper` -> `io.github.leogalli.velin.libs.packetevents.retrooperimpl`

The public docs may describe the shaded namespace as `io.github.leogalli.velin.libs.packetevents`. The two child packages above keep API and implementation distinct after relocation.

Also relocate bundled Adventure on Spigot, HikariCP, and JDBC drivers if they are shaded:

- `net.kyori` -> `io.github.leogalli.velin.libs.kyori`
- `com.zaxxer.hikari` -> `io.github.leogalli.velin.libs.hikari`
- SQLite and MariaDB drivers -> `io.github.leogalli.velin.libs.jdbc`

Do not minimize PacketEvents. Official docs warn that minimization can break classloading.

`plugin.yml` soft-depends, required so the PacketEvents injector loads last:

- ProtocolLib
- ProtocolSupport
- ViaVersion
- ViaBackwards
- ViaRewind
- Geyser-Spigot
- PlaceholderAPI
- Vault

Load PacketEvents in `onLoad` or the Paper bootstrap, and terminate it in `onDisable`.

## Version capability matrix

Server version is detected at enable. Client version is detected per player through PacketEvents when available. Features degrade independently for visuals, hit detection, HUD glyphs, and pack delivery. Match rules, scoring, and physics remain the same on every supported band.

| Capability | 1.8.9 to 1.15.2 | 1.16.5 to 1.19.3 | 1.19.4 to 1.20.6 | 1.21 to 1.21.3 | 1.21.4 and newer |
| --- | --- | --- | --- | --- | --- |
| Server software target | Spigot via legacy adapter | Paper or Spigot | Paper or Spigot | Paper | Paper, Purpur, Folia first-class |
| Ball visual | Armor stand with football item or helmet | Armor stand or item packet | `ItemDisplay` with interpolation | `ItemDisplay` with interpolation | `ItemDisplay` with interpolation |
| Ball hit helper | Slime or virtual packet hitbox | Slime or virtual packet hitbox | `Interaction` entity plus server ray | `Interaction` entity plus server ray | `Interaction` entity plus server ray |
| Smooth client motion | Teleport packets at 20 TPS, limited interpolation | Teleport packets at 20 TPS | Display interpolation and teleport duration | Display interpolation and teleport duration | Display interpolation and teleport duration |
| Custom 3D ball model | Resource pack `custom_model_data` overrides on the held or stand item, if the client accepts packs | `custom_model_data` overrides | `custom_model_data` overrides | `custom_model_data` overrides; 1.21.2+ item model path differs | `item_model` component plus `assets/velin/items/` definitions |
| Custom HUD glyphs | ASCII fallback only | Custom font if pack accepted | Custom font if pack accepted | Custom font if pack accepted | Custom font if pack accepted |
| Custom sounds | Vanilla fallback unless pack accepted; legacy clients may need pack format matching | Custom sounds if pack accepted | Custom sounds if pack accepted | Custom sounds if pack accepted | Custom sounds if pack accepted |
| Resource pack prompt | Legacy setResourcePack path, hash recommended | UUID pack API as available | UUID pack API | Native UUID, hash, required flag | Native UUID, hash, required flag, Adventure request API |
| MiniMessage | Bundled Adventure if absent | Bundled or platform Adventure | Platform Adventure on Paper | Platform Adventure | Platform Adventure |
| Folia | Unsupported | Unsupported | Only if that Folia build exists; Paper scheduler abstraction still used | Folia-aware | Folia-aware |
| Hex colors in chat | Legacy color fallback | Hex supported from 1.16 | Hex supported | Hex supported | Hex supported |

Honest limits:

- `1.8.9` to `1.15.2` cannot show display-entity interpolation or custom fonts. The ball still uses the same physics. The visual is an armor stand updated every tick.
- `1.16.5` to `1.19.3` gain hex colors and modern packs, but still lack `ItemDisplay` and `Interaction`, which arrived in `1.19.4`.
- `1.21.2` and `1.21.3` changed item model lookup. The generator must emit both the `1.21.4+` `items/` definitions and the older override path so `1.21.0` to `1.21.3` still resolve models.
- Clients that decline the pack receive vanilla leather-like fallback items, vanilla sounds, and ASCII HUD glyphs.
- ViaVersion clients are rendered according to the client protocol, not only the server version.
- Velin does not claim Bedrock parity. Geyser players may join and play with fallback visuals. Soft-depend exists only so PacketEvents injection remains ordered.

`/velin version` prints plugin version, server brand, detected capability band, PacketEvents status, Folia status, and pack delivery mode.

## Public API design

Entry point:

- On Paper, register services with the Bukkit services manager.
- `VelinApi.get()` returns the loaded API or throws if the plugin is disabled.

DTO examples of required fields:

- `ArenaSnapshot`: id, display name, world name, enabled flag, format set, rules preset, pitch bounds, goal volumes, validation status.
- `MatchSnapshot`: match id, arena id, phase, score, clock seconds, period, team rosters, ball snapshot.
- `BallSnapshot`: position, velocity, angular velocity, surface, in-play flag.
- `PlayerStatsSnapshot`: uuid, goals, assists, saves, wins, losses, matches, streak, fastest goal km/h, longest goal metres, elo.

API methods that change match state must be called on the arena region thread or must schedule themselves onto it. The Javadoc of each mutating method states the required thread.

Maven publication:

- `api` publishes `io.github.leogalli.velin:velin-api:<version>` to Maven Local.
- GitHub Packages configuration uses the repository `Leo-Galli/velin` and the standard GitHub Packages Maven URL. Credentials come from CI environment variables, never from committed files.

## Command and permission skeleton

Root command `/velin`, aliases `/vl` and `/football`.

Player commands: `help`, `join`, `leave`, `queue`, `spectate`, `party`, `menu`, `arenas`, `stats`, `skin`, `version`.

Admin commands: `admin setup`, `admin editor`, `admin arena`, `admin reload`, `admin pack`.

Permissions:

- `velin.play` default true
- `velin.spectate` default true
- `velin.stats` default true
- `velin.admin` default op
- `velin.admin.setup` default op
- `velin.admin.reload` default op

Every command is registered on enable and unregistered or inert on disable. Paper Brigadier registration is preferred on Paper; `plugin.yml` command declarations remain for Spigot.

## Configuration files

Runtime config lives in the plugin data folder after first enable:

- `config.yml` — database, pack delivery, physics preset default, Folia-safe tick settings.
- `messages.yml` — MiniMessage strings.
- `arenas/<id>.yml` — one file per arena.
- `data/velin.db` — default SQLite file.

These files are created by the plugin at runtime. They are not part of the planning deliverable.

## Threading contract for the ball

1. Arena location task starts the tick.
2. Core gathers player capsules and intents on that region.
3. Physics integrates 4 to 8 sub-steps with no Bukkit calls.
4. Core publishes a `BallSnapshot`.
5. Renderer schedules display updates on the display entity scheduler.
6. Rules engine consumes the snapshot on the arena region task.

Lag compensation uses player ping to rewind capsule poses within a configured clamp, default 200 ms, then restores current poses after the hit test.

## Security notes

- Commands validate arena ids against the loaded arena map.
- Setup wands work only for players with `velin.admin.setup` inside the wizard session.
- The HTTP pack server serves only the generated zip path, with no directory listing and no write methods.
- SQL uses prepared statements only.
- Resource pack URLs must be `http` or `https` ASCII URLs.

## Non-goals for v1.0.0

- Cross-server matchmaking.
- Bedrock-native UI.
- Paid cosmetics stores.
- American football rules of any kind.
