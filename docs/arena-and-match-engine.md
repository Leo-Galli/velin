# Arena and Match Engine

This document specifies arena geometry, persistence, the setup wizard, visualizers, match formats, matchmaking, the lifecycle state machine, and the Arcade versus Official Rules engines. Velin implements association football only.

## Units and axes

- `1 Minecraft block = 1.00 metre`.
- World `Y` is up.
- Each arena stores a local pitch frame: origin at the centre spot on the playing surface, `+Z` toward Team B's defended goal at kickoff of the first half, `+X` toward the right touchline when looking from Team A toward Team B.
- Team A defends the negative-Z goal in the first half. Halftime swaps defending ends and spawn maps.

## Canonical football measurements

Official Rules arenas use IFAB Law 1 and Law 2 values:

| Element | Value |
| --- | --- |
| Ball radius | 0.11 m |
| Goal width, inner post to inner post | 7.32 m |
| Goal height, ground to underside of crossbar | 2.44 m |
| Post and crossbar diameter | 0.12 m |
| Centre circle radius | 9.15 m |
| Penalty mark distance | 11.00 m from goal-line midpoint, toward the field |
| Penalty arc radius | 9.15 m from the penalty mark |
| Penalty area depth and extra width beyond posts | 16.50 m |
| Goal area depth and extra width beyond posts | 5.50 m |
| Corner arc radius | 1.00 m |
| Line width | up to 0.12 m, visual only |

Law 1 pitch range: touchline `90 to 120 m`, goal line `45 to 90 m`, touchline longer than goal line. International reference: `100 to 110 m` by `64 to 75 m`.

Arcade arenas may scale length and width for small formats, with these minima:

| Format | Minimum length | Minimum width |
| --- | --- | --- |
| 1v1 | 24 m | 16 m |
| 2v2 | 32 m | 20 m |
| 3v3 | 40 m | 24 m |
| 5v5 | 50 m | 32 m |
| 7v7 | 64 m | 40 m |
| 11v11 | 90 m | 45 m |
| Free-Play | 24 m | 16 m |

When an Arcade pitch is smaller than Law 1, markings scale by the same factor as length and width, except that goal size may remain `7.32 m` by `2.44 m` if the goal line is at least `16 m`, or scale down to a documented minimum of `3.66 m` by `1.22 m` for 1v1 and 2v2. The validator stores the actual goal size used by physics.

## Arena schema

Each arena file contains:

- `schemaVersion` integer, currently `1`
- `id` matching `[a-z0-9_]{3,32}`
- `displayName`
- `world`
- `enabled`
- `formats` list
- `rulesPreset` default `ARCADE` or `OFFICIAL`
- `physicsPreset` default `REALISTIC` or `FAST_ARCADE`
- `surface` default `GRASS`, also `TURF`, `ICE`, `MUD`, `WET`, `CONCRETE`
- `pitch` axis-aligned or oriented rectangle: two opposite corners or centre plus length, width, yaw
- `goals.negativeZ` and `goals.positiveZ`: centre, facing, width, height, depth, post radius
- `penaltyAreas`, `goalAreas`, `centreSpot`, `penaltyMarks`, `cornerArcs`
- `spawns.teamA` and `spawns.teamB` maps keyed by role and slot index
- `spawns.spectator` list
- `lobby` spawn and optional waiting region
- `celebrationCameras` list
- `spectatorBounds`
- `wallsEnabled` boolean
- `snapshotRestore` boolean, default false
- `maxSpectators`

Persistence uses YAML with strict schema validation on load. Unknown keys fail the load. Missing required keys fail the load. A failed arena remains disabled.

JSON import is accepted by an admin reload path that converts to the same in-memory model. The stored form remains YAML.

## 3D goal volume

A goal is a right rectangular box behind the goal line:

- Mouth plane: the goal line between the inner faces of the posts, from ground to the underside of the crossbar.
- Posts: vertical cylinders of radius `0.06 m` whose inner faces sit at `+/- width/2` from the goal centre.
- Crossbar: horizontal cylinder of radius `0.06 m` whose underside sits at height `2.44 m` unless the arena uses a scaled goal.
- Net back plane: mouth plane translated outward by `depth`, minimum `1.50 m`, recommended `2.00 m`.
- Net sides: planes from each post to the corresponding back corner.

The validator rejects:

- Goal width or height less than or equal to zero
- Depth less than `1.50 m`
- Goals whose mouths overlap
- Goal centres not on their goal lines within `0.05 m`
- Posts that sit inside the pitch rather than on the goal line
- Net volumes that intersect each other
- Inverted pitch bounds, meaning min greater than max on any axis
- Pitch length not greater than pitch width
- Missing centre spot, missing lobby, missing spectator spawn
- Missing role spawns for every role required by an enabled format
- Team spawns outside the pitch or inside a goal net
- Spectator bounds that do not contain spectator spawns
- Celebration cameras inside the net or below the pitch
- Surface Y differing by more than `0.25 m` across sampled pitch points unless the arena is explicitly marked uneven, which v1.0.0 does not support for Official Rules

An arena can be enabled only when the validator returns success.

## Role spawn counts

| Format | Players per team | Required spawn slots per team |
| --- | --- | --- |
| 1v1 | 1 | 1 FORWARD or a generic slot |
| 2v2 | 2 | 1 GOALKEEPER optional in Arcade, 1 outfield; Official 2v2 still allows a designated keeper |
| 3v3 | 3 | at least 3 slots including optional keeper |
| 5v5 | 5 | 1 GOALKEEPER, 2 DEFENDER, 1 MIDFIELDER, 1 FORWARD |
| 7v7 | 7 | 1 GOALKEEPER, 2 DEFENDER, 2 MIDFIELDER, 2 FORWARD |
| 11v11 | 11 | 1 GOALKEEPER, 4 DEFENDER, 3 MIDFIELDER, 3 FORWARD |
| Free-Play | 1 or more | at least 1 spawn, keeper optional |

Arcade may start 1v1 without a goalkeeper. Official Rules 5v5 and above require a goalkeeper spawn and a designated keeper at kickoff.

## Setup wizard UX

Command: `/velin admin setup <arena>`  
Permission: `velin.admin.setup`

The wizard is a per-admin session. Only one editor session may mutate a given arena at a time.

Wizard steps, in order:

1. Create or load arena id and world.
2. Set pitch corner A and corner B with the wand, or confirm current bounds.
3. Set pitch surface Y by standing on the playing surface.
4. Set negative-Z goal centre, then positive-Z goal centre.
5. Confirm goal width, height, and depth, with chat prompts and default IFAB values.
6. Place centre spot, or accept the geometric centre.
7. Place penalty marks, or accept automatic placement from goal centres.
8. Place team role spawns. The wizard names the next required role.
9. Place lobby and spectator spawns.
10. Place optional celebration cameras.
11. Run the validator and print every failure.
12. Save and optionally enable.

Wand:

- Default item: blaze rod named `Velin Arena Wand`, given only during the session and removed when the session ends.
- Left click sets the current point.
- Right click undoes the last point of the current step.
- Sneak-right click cycles visualizer layers.

Chat controls: `next`, `back`, `undo`, `cancel`, `save`, `validate`, `visualize`.

The wizard never enables an arena that fails validation.

## Live visualizers

While a setup or editor session is open, the plugin shows visualizers only to the editing admin, using per-player entity visibility.

Layers:

- Pitch outline and halfway line: particle lines, team-neutral white.
- Touchlines and goal lines: particle lines.
- Goal volume: display entities or particles for left post, right post, crossbar, net back, and both net sides, each in a distinct palette color.
- Penalty areas and goal areas: particle rectangles.
- Centre spot and centre circle: particles.
- Corner arcs: particles.
- Role spawns: colored markers with role labels through TextDisplay on `1.19.4+`, armor stand names on older servers.
- Spectator spawns, lobby, celebration cameras: distinct markers.

Visualizer entities are non-persistent, invulnerable, and removed on session end, arena disable, world unload, and plugin disable. Particle tasks run on the arena region scheduler.

## Persistence, reset, and cleanup

On match end or admin reset:

- Remove ball display, interaction helper, dropped football items, and temporary restart markers.
- Clear per-match HUD for participants and spectators of that arena only.
- Teleport players to lobby or exit spawn according to config.
- Restore player inventories, gamemode, and flight if the arena captured them on join.
- If `snapshotRestore` is true, restore the stored block snapshot of the arena region. Snapshot capture happens when the arena is enabled, stored as a compressed block palette beside the arena file. Snapshot restore is off by default.

Arena reload from disk refuses to replace an arena that currently has a live match. The admin must stop the match first.

## Multi-arena isolation

Each enabled arena owns:

- Its own match state machine instance
- Its own ball simulation and renderer entities
- Its own participant and spectator sets
- Its own HUD handles
- Its own chat channel for match events

Global lobby chat remains server-wide. Match chat, goal announcements, whistle cues, and sidebar content stay inside the arena audience. A player can belong to at most one arena as player or spectator.

Entity lookup maps key ball entities by arena id. Listeners ignore entities that are not tagged with the Velin arena key.

## Match formats and queues

Formats: `1v1`, `2v2`, `3v3`, `5v5`, `7v7`, `11v11`, `FREE_PLAY`.

Free-Play is instant solo or group training. It has no clock win condition. Players may shoot and dribble. The HUD shows live shot speed and spin telemetry after each contact.

Queue types:

- Quick join: player selects format, enters the global queue for that format.
- Arena join: player joins a specific waiting arena if a slot exists.
- Party: a leader queues the whole party. Parties larger than the team size are rejected. Parties are kept on the same team when possible.

Matchmaking:

- When an arena waiting room reaches the format size, the balancer assigns teams.
- Until storage exists, ratings default to `1000`.
- After storage exists, the balancer minimises the absolute difference of team average ELO.
- Goalkeepers are assigned first from players who selected `GOALKEEPER`, then from remaining players if Official Rules requires a keeper.
- Remaining role preferences fill `DEFENDER`, `MIDFIELDER`, `FORWARD` in that order of scarcity.

Spectator mode:

- `/velin spectate <arena>` joins as spectator if spectator slots remain.
- Spectators use adventure or spectator flight, clamped to spectator bounds.
- Spectators cannot kick the ball. Collision with the ball is ignored.
- Spectators receive the match HUD.

Reconnect:

- A disconnect during a live match reserves the slot for `45` seconds.
- The team plays short-handed during the reserve window.
- If the player returns in time, they resume their role and spawn at their team spawn or at the touchline if play is live, according to config.
- If the reserve expires, the slot opens and the player is treated as having left.

Leave:

- `/velin leave` during waiting removes the player from the queue or lobby.
- Leave during a live match counts as abandonment for that player. Ranked matches still record a loss if the player's team later loses or if the leave causes a forfeit when the team drops below the configured minimum.

## Match lifecycle

States:

```
DISABLED
  -> IDLE                 arena enabled, empty
IDLE
  -> WAITING              first player joins
WAITING
  -> COUNTDOWN            format filled and teams assigned
  -> IDLE                 last player leaves
COUNTDOWN
  -> KICKOFF              countdown reaches zero
  -> WAITING              a player leaves and format is no longer filled
KICKOFF
  -> IN_PLAY              kickoff touch is legal or Arcade auto-start fires
IN_PLAY
  -> RESTART              ball out of play or foul stoppage
  -> GOAL_PAUSE           legal goal
  -> HALFTIME             first-half clock expired and ball out of play or Arcade immediate
  -> FULLTIME             regulation expired
RESTART
  -> IN_PLAY              restart taken
GOAL_PAUSE
  -> KICKOFF              celebration finished, conceding team kicks off
HALFTIME
  -> KICKOFF              sides swapped, second half ready
FULLTIME
  -> EXTRA_TIME           Official draw and extra time enabled
  -> GOLDEN_GOAL          configured sudden-death extra period
  -> SHOOTOUT             still drawn and shootout enabled
  -> POST_MATCH           winner decided or draw accepted
EXTRA_TIME
  -> FULLTIME_ET          extra time finished
  -> GOAL_PAUSE           goal during extra time
GOLDEN_GOAL
  -> POST_MATCH           next legal goal
SHOOTOUT
  -> POST_MATCH           shootout winner decided
POST_MATCH
  -> WAITING              rematch accepted or players remain
  -> IDLE                 arena emptied after reset
any live state
  -> IDLE                 admin stop or plugin disable, after cleanup
```

Arcade may collapse `KICKOFF` spacing, shorten `GOAL_PAUSE`, and skip halftime when the arena config says so. The state machine still records the logical phase for API consumers.

Illegal transitions are rejected and logged. The match remains in the previous legal state.

## Clock

- Default regulation: two halves of `300` seconds for Arcade and `480` seconds for Official, both configurable per arena.
- The clock runs in `IN_PLAY` and, in Official Rules, continues through `RESTART` only as stoppage accumulation rather than as regulation countdown, matching the configured stoppage model.
- Stoppage time is the accumulated restart and celebration delay, capped by arena config, default `60` seconds per half.
- The clock display shows `MM:SS` plus period label `1H`, `2H`, `ET1`, `ET2`, ` pens`, or `GOLDEN`.

## Arcade preset

- Continuous fast play.
- Optional wall rebounds if the arena has walls. Default on for small arenas, off for full pitches with throw-ins.
- Quick restarts: the restart taker receives the ball at the restart spot after a short delay, default `2` seconds.
- Offside is not enforced.
- Fouls and cards are off unless the arena enables them.
- Halftime side swap remains on by default and can be disabled per arena.
- Kickoff requires only that the ball leaves the centre spot after a touch, with reduced opponent distance.

## Official Rules preset

Implements the playable subset of the IFAB Laws required by Velin:

- Kickoff: ball on the centre spot, opponents outside the centre circle and in their own half, ball in play when kicked and clearly moved.
- Throw-in: awarded to the opponents of the player who last touched the ball when the whole ball crosses the touchline. Taken from the crossing point. Both feet on or behind the touchline. Ball thrown with both hands from behind and over the head. Encoded as a charged overhand release with both-hand animation approximated by the throw impulse.
- Goal kick: awarded when the attacking team last touches the ball and the whole ball crosses the goal line outside the goal mouth. Ball placed in the goal area. Opponents outside the penalty area until the ball is in play.
- Corner kick: awarded when the defending team last touches the ball and the whole ball crosses the goal line outside the goal mouth. Ball placed in the nearest corner arc. Opponents at least `9.15 m` from the ball until it is in play.
- Goal: the whole ball crosses the goal line between the posts and under the crossbar, provided no prior infringement in the same phase invalidates it.
- Halftime: sides swap, kickoff taken by the team that did not kick off the first half.
- Extra time: two equal periods, default `120` seconds each, if configured.
- Golden goal: first legal goal in the extra period wins, if configured as the tie-break.
- Penalty shootout: kicks from the penalty mark, five each, then sudden death. Eligible players must be on the pitch at full time. Goalkeeper remains on the goal line until the kick is taken. The ball is in play when kicked and moved forward.
- Fouls: optional. A sliding tackle that contacts the opponent before the ball, from behind, or with excessive impulse is a foul. Direct free kick from the spot. Penalty kick if the foul is by a defender inside their own penalty area.
- Cards: yellow for reckless tackle or repeated foul. Red for serious foul play or a second yellow. A sent-off player leaves the pitch and is not replaced.
- Advantage: referee may delay the whistle for `2` seconds if the fouled team retains the ball.
- Anti-AFK: a player with no movement and no look change for `20` seconds during `IN_PLAY` receives a warning, then is moved to spectator after `10` more seconds. The team continues short-handed.
- Anti-camping: a non-goalkeeper who remains inside their own goal area with the ball for more than `8` seconds is warned. In Official Rules this can become an indirect free kick to the opponents if camping continues after the warning.

Goal-line technology in Velin is the sphere-versus-plane test: let `n` be the outward goal-line normal and `d` the signed distance from ball centre to the goal-line plane. The whole ball has crossed when `d >= radius` and the crossing point lies between the posts and below the crossbar. If `d > -radius` but `d < radius`, the ball is on the line and play continues.

## Kickoff and restart placement

- Kickoff ball position: centre spot, resting on the surface, velocity zero.
- Throw-in ball position: on the touchline at the exit point, height `1.6 m` for the throw release.
- Goal kick ball position: inside the goal area, `1.0 m` from the goal line, on the side nearer the exit.
- Corner ball position: inside the corner arc, on the ground.
- Penalty ball position: penalty mark.
- After a goal, the conceding team kicks off.

Opponents who stand inside the required distance during a restart are pushed back along the shortest vector to the legal distance before the restart is allowed. Arcade uses a smaller push distance of `3.0 m`.

## Audio and referee cues

Until custom sounds are delivered, the referee uses vanilla cues:

- Kickoff and restart: note or click plus chat.
- Goal: firework optional plus chat.
- Full time: anvil or bell vanilla sound.

After the pack task, cues switch to the synthesized whistle set when the player has the pack loaded.

## Admin match controls

- `/velin admin arena start <arena>` forces countdown if the format is filled.
- `/velin admin arena stop <arena>` ends the match, records no ranked result unless config says otherwise, and resets the arena.
- `/velin admin arena validate <arena>` runs the geometry validator.

## Isolation tests expected from this design

- Two arenas in the same world with disjoint bounds can run matches at once.
- A goal in arena A does not change arena B score, HUD, or chat.
- Resetting arena A does not remove arena B's ball.
- A spectator in arena A does not see arena B sidebar content.
