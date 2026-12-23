# Testing and Release

This document specifies the JUnit 5 matrix, resource pack validation, the headless Paper 1.21.x smoke test, GitHub Actions workflows, release artifacts, and open-source governance files.

## Quality bar

A change is releasable only when:

- `./gradlew build` succeeds on Java 21 with zero errors and zero compiler warnings.
- `./gradlew :plugin-dist:shadowJar` succeeds.
- Every JUnit 5 test passes. Skipped and disabled tests are forbidden.
- Pack validation passes.
- Headless Paper 1.21.x smoke test passes.
- No committed file contains task IDs, planning language, emojis, `TODO`, `FIXME`, or AI attribution.

## JUnit 5 matrix

### physics

- Vector and quaternion identities, normalization, and slerp stability.
- Free-fall position after `t` seconds matches `0.5 * g * t^2` within integrator tolerance.
- Drag reduces speed monotonically in still air.
- Each surface brings a rolling ball to rest within a documented distance band.
- Bounce apex decreases according to restitution.
- Magnus curve direction matches the right-hand rule for topspin, backspin, and both sidespin signs.
- Post collision rebound keeps the ball outside the cylinder.
- Crossbar collision rebound.
- Net capture damps speed and keeps the ball inside the net box.
- Goal-line: ball on the line is not a goal; whole ball across is a goal; ball wide of the post is not a goal; ball over the crossbar is not a goal.
- Determinism: two runs with the same inputs match within `1e-9 m`.
- Preset switch changes sub-step count and drag as specified.

### core

- Arena validator accepts a legal IFAB pitch and rejects inverted bounds, overlapping goals, short net depth, missing lobby, and missing role spawns.
- Arena YAML schema version `1` loads. Unknown keys fail. Missing keys fail.
- Match state machine accepts every legal transition in the arena document and rejects illegal ones.
- Two arena instances do not share score, ball state, or audiences.
- Queue fills a `3v3` match and balances teams.
- Reconnect reserve expires after 45 seconds.
- Official Rules restart selection: touchline throw-in, attacking last touch goal kick, defending last touch corner.
- Halftime swaps defending ends.
- Shootout order and sudden death.
- AFK warning and spectator move.
- ELO win, loss, and draw deltas.
- Charge-to-impulse mapping and finesse sidespin sign.
- Tackle cooldown and keeper catch envelope.

### api

- DTO immutability: mutating a returned collection throws or does not affect the snapshot.
- Event accessors return the values supplied at construction.

### storage

- SQLite migrations apply from empty to current.
- Player upsert and leaderboard order.
- Match insert writes participants.
- Re-running migrations is idempotent.

### resource pack

- Generated JSON parses.
- PNG decode and expected sizes.
- OGG magic bytes.
- SHA-1 stability across two generator runs.
- Manifest matches zip hash.

### platform

- Capability band selection for representative version strings: `1.8.9`, `1.12.2`, `1.16.5`, `1.19.3`, `1.19.4`, `1.20.4`, `1.21.1`, `1.21.4`.
- Scheduler adapter unit tests use fakes. Live Folia is not required in CI, but no runtime code path may call the legacy Bukkit scheduler on Paper when Folia schedulers exist.

## Headless Paper smoke test

Gradle task: `:plugin-dist:smokeTestPaper`

Behavior:

1. Depend on `shadowJar` and `validatePack`.
2. Download an official Paper `1.21.x` server JAR into a Gradle cache directory if absent. Pin the exact build in the version catalog. Verify the download hash if Paper publishes one; otherwise verify the file is a non-empty JAR.
3. Create a temporary server directory.
4. Write `eula.txt` with `eula=true` in that temporary directory only.
5. Write `server.properties` with `online-mode=false`, a free local port, and `level-type` default.
6. Copy the shadow JAR into `plugins/`.
7. Start `java -jar paper.jar --nogui` with Java 21.
8. Wait until the log contains the Velin enable line and `Done`.
9. Send console commands:
   - `velin version`
   - `velin admin arena list`
   - `velin admin arena validate` against a bundled test arena if one is installed by the test harness, or accept a clear "arena not found" response that proves the command is registered.
10. If pack HTTP is enabled for the test profile, fetch `http://127.0.0.1:<port>/velin-pack.zip` and compare SHA-1.
11. Send `stop`.
12. Fail if the process exits non-zero, if enable never happens, if any `ERROR` stack trace appears, or if disable logs an exception.
13. Delete the temporary directory. Keep the cached Paper JAR.

The smoke test is required locally before a runtime task is marked done, and in CI on every push and pull request to `main`.

Warnings that Paper itself prints about offline mode are allowed. Plugin stack traces are not allowed.

## GitHub Actions

Workflow file: `.github/workflows/ci.yml`

Triggers: push to `main`, pull request to `main`.

Job `build`:

- `actions/checkout`
- Java 21 Temurin
- Gradle cache
- `./gradlew build`
- `./gradlew :plugin-dist:shadowJar`
- `./gradlew validatePack` or the equivalent lifecycle task
- `./gradlew :plugin-dist:smokeTestPaper`
- Upload the shadow JAR and pack zip as workflow artifacts for inspection

The workflow must not commit, and must not upload `CLAUDE.md`, `AGENTS.md`, `GEMINI.md`, or `PROGRESS.md`. Those files are local-only and should not exist on the runner checkout.

Release workflow: `.github/workflows/release.yml`

Trigger: push of tag `v*`.

Steps:

- Run the same build, test, pack validation, and smoke test.
- Create a GitHub Release with `gh` or the official release action.
- Attach `Velin-<version>.jar`, `Velin-Pack-<version>.zip`, `Velin-<version>.jar.sha1`, and `Velin-Pack-<version>.zip.sha1`.
- Release notes are generated from commits. Notes must stay free of task IDs and AI attribution.

The repository remains public, single branch `main`, MIT licensed. Git and `gh` are already authenticated for `Leo-Galli` in local sessions.

## Release artifact checklist

- Plugin JAR named `Velin-<version>.jar`
- Shaded PacketEvents relocated under `io.github.leogalli.velin.libs.packetevents`
- Embedded pack hash matches the uploaded zip
- `README.md` capability matrix matches runtime detection
- Commands and permissions table is current
- API snippet compiles against the published `api` artifact
- `LICENSE` is MIT
- `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, and `SECURITY.md` exist
- No secrets in the repository
- Version in Gradle, plugin metadata, and tag agree

## Open-source documentation

### README.md

Must include:

- What Velin is: association football for Minecraft
- Version capability matrix
- Quick start: drop the JAR, start the server, create an arena, join
- Resource pack hosting options
- Commands and permissions
- Config overview
- API dependency snippet
- Build from source with Java 21 and `./gradlew build`
- MIT license notice

### CONTRIBUTING.md

- Java 21, Gradle wrapper, English commit messages
- How to run tests and the smoke test
- Code style: no emojis, no dead code, wire every feature
- Pull requests target `main`

### CODE_OF_CONDUCT.md

Contributor Covenant style, English, contact through GitHub issues.

### SECURITY.md

- Supported versions
- How to report a vulnerability privately through GitHub security advisories
- No public issue for an unfixed exploit

## Commit protocol for implementation sessions

- Stage with explicit `git add <path>` only.
- Never `git add -A` or `git add .`.
- After staging, run `git status --short` and `git diff --cached --name-only`.
- Local-only files listed in `CLAUDE.md` must never be staged, committed, pushed, or added to `.gitignore`.
- Commit messages are concise English, imperative mood, no task IDs.

## Local-only reminder

Planning files and agent directories stay on disk only. Release engineering never treats them as repository content.
