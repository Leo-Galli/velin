# Textures and Resource Pack

Velin ships a 100 percent original resource pack generated at build time. No copyrighted textures, models, fonts, or sounds are downloaded or committed as third-party art. The generator is the `resourcepack-generator` module.

## Pack identity

- Namespace: `velin`
- Pack description: `Velin association football assets`
- Pack format: emit the format number required by the first-class `1.21.4+` target, and include overlay or legacy paths required by the capability matrix.
- Deterministic pack UUID: `UUID.nameUUIDFromBytes("io.github.leogalli.velin:resourcepack".getBytes(US_ASCII))`
- Zip name: `Velin-Pack-<pluginVersion>.zip`
- Hash: SHA-1 of the exact zip bytes, lowercase hex, also stored as 20 raw bytes for `Player.addResourcePack`.

The generator writes `pack.sha1` and `pack-manifest.json` containing plugin version, pack format, SHA-1, and file list. `plugin-dist` embeds the zip, the hash, and the UUID.

## Determinism rules

- File timestamps inside the zip are fixed to `2026-01-01T00:00:00Z`.
- Zip entries are sorted by path.
- PNG encoding uses a fixed compression level.
- OGG encoding uses a fixed serial seed.
- Procedural noise uses a fixed seed per asset id.
- Rebuilding twice must produce the same SHA-1.

## Output tree

```
pack.mcmeta
assets/velin/items/ball_classic_hex.json
assets/velin/items/ball_match_pro.json
assets/velin/items/ball_neon_turf.json
assets/velin/items/ball_gold_trophy.json
assets/velin/items/ball_night_glow.json
assets/velin/models/item/...
assets/velin/textures/item/...
assets/velin/textures/font/hud.png
assets/velin/font/hud.json
assets/velin/sounds.json
assets/velin/sounds/*.ogg
assets/minecraft/models/item/leather_horse_armor.json   legacy override host, or another unused host item documented in the generator
assets/minecraft/items/<host>.json                      1.21.4+ select on custom_model_data
```

The host item must be an item Velin actually places on the `ItemDisplay`. Default host: `minecraft:leather_horse_armor` tinted white, or `minecraft:paper` if the generator proves the football model displays more reliably on that host. The chosen host is recorded in the manifest and used by the renderer. Do not replace a gameplay-critical vanilla item model without keeping a fallback predicate.

## 3D football models

Each ball skin is a multi-element JSON model approximating a truncated icosahedron:

- Generate 12 pentagon centres from icosahedral vertices and 20 hexagon centres from face centres, projected onto a sphere.
- For each panel, emit a thin cuboid or a small set of cuboids whose outer face follows the panel plane.
- Panel thickness is small so the silhouette remains spherical at gameplay scale.
- UV maps sample the skin texture atlas.
- Display transforms:
  - `fixed` scale chosen so the ItemDisplay model diameter is `0.22 m` after entity scale.
  - `ground`, `gui`, and `thirdperson` transforms for the skin picker preview.

Skins:

| Skin id | Look |
| --- | --- |
| `classic_hex` | White panels, black pentagons, traditional football |
| `match_pro` | White panels, deep green seams, subtle gloss bands |
| `neon_turf` | Dark panels, lime seams, high-contrast night play |
| `gold_trophy` | Warm gold panels, dark seams, final-match cosmetic |
| `night_glow` | Charcoal panels, cyan seams, brighter seam texels |

Unlocks: `classic_hex` and `match_pro` unlocked by default. Other skins unlock through matches played thresholds stored with stats: `neon_turf` at 10 matches, `gold_trophy` at 50 matches, `night_glow` at 25 night-time or total matches as configured. Until storage exists, all skins are selectable in training.

## Kit, gloves, flags, trophies

Procedural models and textures:

- Team jersey item: leather chestplate recolor is not enough. Generate a simple 3D torso overlay model used as a cosmetic display in the picker. In-match team identity uses leather armor dyed to the team color plus optional trim. Armor trims use vanilla trim materials only.
- Goalkeeper gloves: handheld item model, two colorways matching team secondary color.
- Corner flag: small cloth-and-pole model placed as a non-persistent `ItemDisplay` at each corner during matches if the pack is loaded. Vanilla fallback is a banner or particle marker.
- Trophy and medal items for post-match presentation, shown in chat hover and the MVP card. They are not economy items unless Vault rewards are enabled.

All textures are generated from palettes and simple geometry. No photographic rips.

## Font atlas and HUD glyphs

Font key: `velin:hud`.

Private-use code points:

| Glyph | Code point | ASCII fallback |
| --- | --- | --- |
| Team A badge | U+E000 | `[A]` |
| Team B badge | U+E001 | `[B]` |
| Kick bar empty | U+E010 | `-` |
| Kick bar filled | U+E011 | `=` |
| Kick bar peak | U+E012 | `>` |
| Whistle | U+E020 | `*` |
| Trophy | U+E021 | `T` |
| Stamina pip | U+E030 | `:` |
| Tackle cooldown | U+E031 | `t` |
| Dive cooldown | U+E032 | `d` |
| Yellow card | U+E040 | `Y` |
| Red card | U+E041 | `R` |

Atlas generation:

- Cell size `16x16` for badges and icons, `8x16` for bar segments.
- PNG uses nearest-neighbor pixels only.
- `hud.json` bitmap providers map contiguous code points to atlas rows.
- MiniMessage uses `<font:velin:hud>` around glyph characters when the player's pack status is `SUCCESSFULLY_LOADED`. Otherwise the HUD uses ASCII fallbacks.

## Sound synthesis

All sounds are synthesized as PCM then encoded to Ogg Vorbis.

| Sound id | Event | Design |
| --- | --- | --- |
| `whistle_single` | kickoff, restart, foul | 2.8 kHz sine with short noise burst, 180 ms |
| `whistle_double` | halftime | two single whistles separated by 120 ms |
| `whistle_triple` | full time | three short whistles |
| `ball_thump_soft` | dribble, light pass | low thump 80 to 140 Hz, leather noise, 90 ms |
| `ball_thump_hard` | shot, volley | louder thump, faster attack, 120 ms |
| `post_clang` | post or crossbar | metallic partials near 620 Hz and 1240 Hz, 250 ms |
| `net_swish` | goal net | filtered noise sweep, 300 ms |
| `crowd_cheer` | goal | layered noise formants, 1.6 s, modest volume |

`sounds.json` maps these ids under the `velin` namespace with subtitle keys. Runtime plays custom sounds only for players whose pack loaded. Everyone else hears the vanilla fallback documented in the arena rules spec.

OGG integrity check: file length greater than 64 bytes and first four bytes equal `OggS`.

## Item model mapping

`1.21.4+`:

- Set the item `item_model` component to `velin:ball_<skin>` for picker icons.
- For the match ball display, either set `item_model` directly or use the host item with `custom_model_data` strings such as `classic_hex`.
- `assets/velin/items/ball_classic_hex.json` uses type `minecraft:model` pointing at `velin:item/ball_classic_hex`.
- Host item definition uses `minecraft:select` on `minecraft:custom_model_data` with a fallback vanilla model.

`1.21.2` and `1.21.3` used a different item model path. The generator also writes the legacy `custom_model_data` numeric overrides on the host item model for `1.21.3` and earlier.

Numeric CMD map, stable forever:

| Skin | CMD float |
| --- | --- |
| classic_hex | 21001 |
| match_pro | 21002 |
| neon_turf | 21003 |
| gold_trophy | 21004 |
| night_glow | 21005 |
| keeper gloves | 21101 |
| corner flag | 21102 |
| trophy | 21103 |
| medal | 21104 |

Paper `1.21.4` sets CMD through the `CustomModelData` component builder using floats and strings together so both selectors work.

## Pack format and validation

The generator task `generatePack` runs before `plugin-dist` resources are processed.

Validation task `validatePack`:

- `pack.mcmeta` parses as JSON and contains pack format and description.
- Every model JSON parses and references textures that exist.
- Every `items/` definition parses and has a fallback where `select` is used.
- Font JSON parses and atlas PNG dimensions match the declared cell grid.
- Every PNG decodes and is non-empty.
- Every OGG starts with `OggS`.
- Zip SHA-1 matches `pack.sha1`.
- Re-zip of the same tree matches the same hash.

## Delivery pipeline

Config keys:

- `resource-pack.enabled` default true
- `resource-pack.required` default false
- `resource-pack.prompt` MiniMessage prompt
- `resource-pack.url` external URL, empty by default
- `resource-pack.http.enabled` default false
- `resource-pack.http.bind` default `0.0.0.0`
- `resource-pack.http.port` default `8163`
- `resource-pack.http.public-url` the URL clients can reach

Send path on join, after the player is fully connected:

1. If pack delivery is disabled, mark the player as vanilla fallback.
2. Choose URL: configured external URL if present, otherwise the built-in HTTP public URL if the HTTP server is enabled.
3. If no URL exists, log a warning once and use vanilla fallback. Do not kick.
4. Send with UUID, SHA-1, prompt, and required flag.
   - Paper `1.21`: `Player.addResourcePack(uuid, url, hashBytes, prompt, force)` or Adventure `Audience.sendResourcePacks`.
   - Hash is mandatory. An empty hash is not acceptable for Velin.
5. Listen to `PlayerResourcePackStatusEvent`.
   - `SUCCESSFULLY_LOADED`: enable custom models, glyphs, and sounds for that player.
   - `DECLINED`, `FAILED_DOWNLOAD`, `FAILED_RELOAD`, `INVALID_URL`, `DISCARDED`: vanilla fallback.
   - Required packs disconnect vanilla clients that decline, which is vanilla behavior. Default remains optional.

Legacy clients that cannot receive the modern pack API get the legacy send path and still fall back cleanly if they ignore the pack.

## Built-in HTTP server

- JDK `com.sun.net.httpserver.HttpServer`, zero extra dependency.
- Serves only `GET /velin-pack.zip` and `HEAD` for the same path.
- Content type `application/zip`.
- `Cache-Control` allows client caching keyed by hash.
- No directory listing, no other paths, no uploads.
- Binds on plugin enable if enabled, stops on disable.
- Runs on its own executor, not on a region thread.
- The smoke test enables HTTP on localhost and checks that the downloaded bytes match the manifest SHA-1.

GitHub Releases hosting is the recommended public URL. The release workflow uploads `Velin-Pack-<version>.zip` and `Velin-Pack-<version>.zip.sha1`. Admins paste the release URL into config.

## Vanilla fallback rules

When a player lacks the pack:

- Ball display uses the host item without custom model, or a vanilla snowball or player head fallback if the host item looks wrong. The renderer picks one fallback and documents it in `/velin version`.
- HUD uses ASCII glyphs and MiniMessage colors.
- Sounds use vanilla cues.
- Corner flags use particles.
- Gameplay, physics, and scoring stay identical.

A mixed lobby is supported: packed and unpacked players can play in the same match.

## Admin commands

- `/velin admin pack status` prints URL, SHA-1, HTTP bind state, and loaded-player count.
- `/velin admin pack reload` re-reads config and re-sends the pack to online players.

## Licensing of generated assets

Generated assets are original works of the Velin repository and are released under the same MIT license as the code. The generator source is the preferred form of the assets.
