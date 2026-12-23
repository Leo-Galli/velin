# Ball Physics and Controls

This document specifies the pure-Java 3D football simulation, collision math, client interpolation protocol, and player plus goalkeeper controls. All units are SI unless noted. `1 Minecraft block = 1 metre`. The ball is a FIFA Size 5 association football.

## Physical constants

| Constant | Realistic preset | Fast Arcade preset |
| --- | --- | --- |
| Mass `m` | 0.430 kg | 0.430 kg |
| Radius `r` | 0.11 m | 0.11 m |
| Gravity `g` | 9.81 m/s^2 downward | 9.81 m/s^2 downward |
| Air density `rho` | 1.225 kg/m^3 | 1.225 kg/m^3 |
| Drag coefficient `Cd` | 0.25 | 0.20 |
| Magnus scale `Cm` | 1.00 | 0.70 |
| Cross-section `A` | `pi * r^2` | `pi * r^2` |
| Moment of inertia | `(2/3) * m * r^2` thin spherical shell | same |
| Sub-steps per tick | 6 | 4 |
| Tick duration | 0.05 s | 0.05 s |
| Max linear speed | 40 m/s | 48 m/s |
| Max angular speed | 80 rad/s | 90 rad/s |

Arcade is allowed to feel quicker through control impulses and magnetism. The integrator itself remains the same equations with the preset table.

## Ball state

```
position p          Vec3 metres
linear velocity v   Vec3 m/s
angular velocity w  Vec3 rad/s
orientation q       unit quaternion
surface             enum
inPlay              boolean
```

Orientation integrates from angular velocity so the client renderer can roll the model. Physics forces use `w`, not the visual quaternion.

## Sub-tick loop

For each server tick:

1. Snapshot player capsules and pending impulses on the arena thread.
2. Apply queued kicks, headers, tackles, and keeper contacts as instantaneous impulse changes at the start of the tick, after `BallKickEvent` or related events resolve.
3. For `i` in `1..N`, with `dt = 0.05 / N`:
   - Accumulate forces: gravity, drag, Magnus, optional wind disabled in v1.0.0.
   - Integrate linear velocity with semi-implicit Euler: `v <- v + (F / m) * dt`, then clamp speed.
   - Integrate position: `p <- p + v * dt`.
   - Integrate angular velocity with spin decay.
   - Resolve collisions in this order: ground, walls, posts, crossbar, net, player capsules already handled at tick start plus a cheap proximity check each sub-step.
   - Evaluate goal-line and out-of-play crossings against the swept path of this sub-step.
4. Publish the end-of-tick snapshot to rules, HUD, and renderer.

The integrator is deterministic for a given initial state, impulse list, and preset. Tests run two identical simulations and compare positions within `1e-9 m` after 200 ticks of free flight with drag.

Semi-implicit Euler is required. Explicit Euler is forbidden because bounce energy drifts.

## Gravity

```
F_g = (0, -m * g, 0)
```

## Quadratic air drag

```
speed = |v|
if speed > 1e-6:
    F_d = -0.5 * Cd * rho * A * speed * v
else:
    F_d = 0
```

## Magnus effect

The lift direction is the cross product of spin and velocity:

```
F_m = Cm * 0.5 * rho * A * r * (w x v)
```

This compact form is the Velin tuning equation. `Cm` scales the curve without changing the right-hand direction.

Required directional tests:

- Backspin: `w` along `+X`, ball travelling toward `+Z`, Magnus adds `+Y` lift and the ball floats.
- Topspin: opposite spin, the ball dips.
- Sidespin for a finesse shot: `w` along `+Y`, ball travelling toward `+Z`, `w x v` points toward `-X` or `+X` according to the sign of `w_y`. A right-footed finesse curving from right to left uses negative `w_y` when the attack direction is `+Z` and the local right is `+X`. The implementation must document the arena frame and keep tests aligned with that frame.

Spin decays in air:

```
w <- w * exp(-k_air * dt)
k_air = 0.15 s^-1 Realistic, 0.25 s^-1 Arcade
```

## Surface friction

Surfaces: `GRASS`, `TURF`, `ICE`, `MUD`, `WET`, `CONCRETE`.

| Surface | Sliding mu | Rolling mu | Restitution e | Spin grip |
| --- | --- | --- | --- | --- |
| GRASS | 0.35 | 0.08 | 0.60 | 0.70 |
| TURF | 0.30 | 0.06 | 0.62 | 0.75 |
| ICE | 0.05 | 0.015 | 0.72 | 0.15 |
| MUD | 0.55 | 0.18 | 0.35 | 0.80 |
| WET | 0.22 | 0.05 | 0.55 | 0.40 |
| CONCRETE | 0.45 | 0.10 | 0.68 | 0.65 |

When the ball is in contact with the ground, classify motion:

- If the contact-relative slip speed `|v_horizontal - r * (n x w)|` is above `0.15 m/s`, apply sliding friction opposite the slip vector with magnitude `mu_slide * m * g`.
- Otherwise apply rolling resistance opposite horizontal velocity with magnitude `mu_roll * m * g`.
- Grounded spin approaches the rolling constraint `w_target = (n x v) / r` at a rate set by spin grip.

Friction never reverses horizontal velocity in a single sub-step. If the friction impulse would reverse the slip, clamp to zero slip.

## Ground bounce

Ground contact occurs when `p_y - surfaceY <= r` and `v_y < 0`.

```
v_y <- -e * v_y
```

If `|v_y|` after bounce is below `0.35 m/s`, set `v_y = 0` and enter grounded mode. Then apply friction. Position is projected so `p_y = surfaceY + r`.

## Walls

If walls are enabled, the pitch rectangle extrudes upward to `8 m`. Wall restitution equals `0.55` Realistic and `0.70` Arcade. Wall hits reverse the normal velocity component and apply a small friction impulse on the tangential components.

## Goalposts and crossbar

Posts are vertical cylinders. The crossbar is a horizontal cylinder. Cylinder radius is `0.06 m`. Ball radius is `0.11 m`. Collision distance between ball centre and cylinder axis is `0.17 m`.

Algorithm:

1. Compute closest point on the finite cylinder segment to the ball centre.
2. If distance `< 0.17 m`, the ball is intersecting.
3. Normal is the vector from closest axis point to ball centre, normalized. For a post, the normal is horizontal. For the crossbar, the normal is perpendicular to the bar axis.
4. Push the ball out along the normal to contact distance.
5. Reflect the normal velocity with restitution `0.75` for posts and crossbar. Posts are lively; this produces the metallic rebound.
6. Apply tangential friction `0.20` and add spin from the tangential impulse.

A ball that clips the inside of a post and then fully crosses the line still counts as a goal if the whole-ball test later succeeds and the ball entered through the mouth.

## Net damping

The net is not a rigid wall. After the ball has entered the goal volume through the mouth:

- Each sub-step, while the ball is inside the net volume, multiply velocity by `0.82` Realistic or `0.88` Arcade.
- Add a weak restoring spring toward the net interior so the ball does not immediately spit back out: spring `k = 18 s^-2` toward a rest point `0.40 m` behind the line at the entry height, clamped to the net box.
- If the ball hits the net back or side planes from inside, set the outward normal velocity to zero and keep tangential velocity damped.

A ball that hits the outside of the side netting without entering the mouth rebounds with restitution `0.25` and does not count as a goal.

## Goal-line crossing

Use the swept segment of the ball centre during the sub-step. Signed distance `d_centre` is measured from the ball centre to the goal-line plane, positive into the net.

A goal is awarded at the first sub-step where the trailing edge has crossed, which is `d_centre >= r`, and all of the following hold at that crossing:

- The previous sub-step had `d_centre < r`.
- Horizontal mouth test: `|x_local| <= (width / 2) + 0.005`. Post cylinders still collide separately. A ball whose sphere remains intersecting a post is resolved as a post collision first.
- Ground test: `p_y - r >= -0.02`, so the ball is on or above the pitch.
- Crossbar test: the ball is under the bar when `p_y - r < crossbarUnderside`. If `p_y - r >= crossbarUnderside`, the whole ball is above the underside of the crossbar and the result is not a goal.
- Crossbar collision runs before the goal test, so a ball that strikes the bar rebounds instead of scoring.

Ball on the line: if `0 < d_centre < r`, play continues and the result is not a goal.

Own goals use the same geometry. The scoring team is the team attacking that goal.

## Out of play

- Touchline: the whole ball is out when the centre lies beyond the touchline by at least `r`.
- Goal line outside the mouth: the same whole-ball crossing test, and the result is not a goal.
- Last touch is tracked on every player, keeper, post, and crossbar contact. Posts and crossbar do not change the last-touch team. They keep the previous last touch.

## ItemDisplay interpolation protocol

On `1.19.4+` Paper:

- Spawn a non-persistent `ItemDisplay` at the ball position.
- Spawn a non-persistent `Interaction` at the same position, width `0.40`, height `0.40`, slightly larger than the ball diameter `0.22` so the client can target it. Server hit tests still use the true sphere.
- `ItemDisplay` has no useful hitbox. The `Interaction` is the client targeting aid.
- Each tick, after physics:
  - Teleport the display and interaction to the new position with `teleportDuration = 1` so the client interpolates movement across the tick.
  - Set transformation rotation to the ball orientation quaternion, converted to the display left-rotation.
  - Set `interpolationDelay = 0` and `interpolationDuration = 1`.
  - Scale the display so the model diameter matches `0.22 m`.
- Use a tiny extra rotation epsilon only if a 180-degree interpolation would take the long path. Prefer quaternion slerp on the server and send the already-slerped orientation each tick.
- Billboard mode is `FIXED`.
- Brightness is full sky so night arenas remain readable. `Night Glow` skin may use glow override on `1.21+` if available.

Left-click attack events on `Interaction` were unreliable on some early `1.19.4` builds. Controls therefore combine:

- `PlayerInteractEvent` left click air or block
- `PlayerAnimationEvent` arm swing
- `Interaction.getLastAttack()` tick timestamp
- Server-side look ray against the lag-compensated ball sphere

Right click uses `PlayerInteractAtEntityEvent` on the interaction helper for chip and keeper pickup modifiers where configured.

Legacy renderer for `1.8.9` to `1.19.3` teleports an armor stand every tick and uses a slime or virtual hitbox. Interpolation is limited to client entity interpolation of teleports.

## Player capsules

Each player is a vertical capsule:

- Radius `0.30 m`
- Height `1.80 m` standing, `1.50 m` sneaking
- Foot position at the player location

Lag compensation rewinds the capsule along stored poses by `min(ping, 200 ms)`. Hit tests use the rewound pose. After the test, the live pose is restored. This prevents hitbox desync without rewriting current positions.

## Dribbling magnetism

Magnetism is a control force, not a physics cheat that teleports the ball.

Close control, walking or sneaking:

- Active when the player is within `1.15 m` of the ball, looking within `50` degrees of the ball, and not charging a shot.
- Target point is `0.55 m` ahead of the player along the horizontal look or movement vector.
- Apply a critically damped spring toward the target with max acceleration `28 m/s^2`.
- Cap ball speed relative to the player at `playerSpeed + 1.2 m/s`.

Sprint dribble:

- Active when sprinting and the ball is within `1.60 m`.
- Target point is `1.05 m` ahead.
- Weaker spring, max acceleration `18 m/s^2`, so the ball can get away if the player turns too sharply.
- A heavy touch occurs if sprinting into the ball with relative speed above `4.5 m/s`: magnetism drops for `0.25 s` and the ball receives a forward impulse.

Only one player may magnetize the ball. Ownership goes to the closest eligible player. A tackle or kick clears ownership.

## Charged kicks

Controls:

- Hold left click or the configured kick key to charge.
- Release to kick.
- Swap shot mode with sneak-swap or the configured mode key: `DRIVEN`, `FINESSE`, `LOFTED`, `CHIP`.

Charge time `0` to `1.0` maps to power `0.25` to `1.0` with a linear meter. Full charge takes `0.85 s`. Overcharge is clamped.

Impulse magnitudes at full charge, Realistic:

| Mode | Speed | Elevation | Extra spin |
| --- | --- | --- | --- |
| DRIVEN | 28 m/s | 4 degrees | light topspin 12 rad/s |
| FINESSE | 22 m/s | 10 degrees | sidespin 28 rad/s, sign from strafe |
| LOFTED | 24 m/s | 28 degrees | backspin 10 rad/s |
| CHIP | 16 m/s | 42 degrees | backspin 18 rad/s |

Aim direction is the player's look vector, flattened for driven shots by blending `70` percent look and `30` percent horizontal.

Finesse sidespin sign: if the player strafes left at release, the ball curves left in the attack direction; strafe right curves right. If there is no strafe, curve follows the horizontal offset between look direction and movement direction.

Kick contact requires the ball within `1.35 m` and in front of the player within `70` degrees. `BallKickEvent` may cancel the impulse.

ActionBar shows the charge meter and current mode. Until the HUD task, a temporary ActionBar is allowed.

## Aerial play

Volley:

- Ball height between `0.40 m` and `1.40 m` above feet.
- Player has left the ground or the ball is descending.
- Timing window `0.18 s` around the ideal contact when the ball is in kick range.
- Perfect timing keeps `95` percent of intended power. Early or late timing scales down to `60` percent and adds random-looking but deterministic error from the tick index, never from `Math.random` in the physics module. Use a hashed tick and player uuid for the small error term so tests stay deterministic.

Half-volley:

- Ball has bounced and is within `0.12 s` after bounce, height below `0.45 m`.

Header:

- Player is jumping.
- Ball height between `1.40 m` and `2.30 m` relative to feet.
- Look vector within `35` degrees of the ball.
- Header impulse `14 m/s` along look, plus a small upward component.

## Tackles

Standing tackle:

- Key or sneak-left-click while not charging.
- Range `1.50 m`.
- Cooldown `1.20 s`.
- If the tackler is closer to the ball than the dribbler and facing the ball, possession transfers and the ball receives a `4 m/s` knock along the tackler's look.
- `BallTackleEvent` fires and may cancel.

Sliding tackle:

- Sprint plus sneak plus tackle.
- Range `2.10 m`.
- Cooldown `2.40 s`.
- Recovery window `0.70 s` during which the tackler cannot kick.
- Knock impulse `6.5 m/s`.
- Official Rules foul check: if the tackle contacts the opponent capsule before the ball, or from behind with a closing angle greater than `120` degrees, it is a foul.

Failed tackle still consumes cooldown.

## Goalkeeper mechanics

A designated goalkeeper inside their penalty area gains:

- Expanded catch envelope: ball within `1.70 m` horizontally and `2.20 m` vertically, compared with outfield `1.35 m`.
- Dive: left or right strafe plus jump or the dive key. Dive impulse `7.5 m/s` horizontally and `3.2 m/s` upward. Dive lasts `0.55 s`. Catch envelope during dive extends `0.60 m` further in the dive direction. Cooldown `1.10 s`.
- Catch: if the ball speed is below `24 m/s` and the keeper faces the ball within `80` degrees, the ball is held. Faster shots are parried with restitution `0.35` and a random-looking deterministic deflection.
- Hold: keeper holds for up to `6` seconds in Official Rules and `4` seconds in Arcade. ActionBar counts down. On expiry the ball is dropped at the keeper's feet.
- Release: left click punts, right click throws.
- Punt: lofted kick `26 m/s` at `32` degrees.
- Hand throw: `16 m/s` along look, flatter arc.
- `GoalkeeperSaveEvent` fires on catch or parry of a ball whose velocity points toward the defended goal.

A keeper holding the ball cannot be tackled. Opponents who contact the keeper during a hold in Official Rules concede an indirect free kick.

## Stamina

Optional lightweight stamina, default on in Official Rules:

- Sprint dribble, slide, and dive consume stamina.
- Stamina regenerates while walking.
- Below `15` percent stamina, sprint dribble magnetism weakens by `30` percent.
- HUD shows tackle and dive cooldowns even when stamina is disabled.

## Training telemetry

Free-Play records for the last contact:

- Speed in km/h: `|v| * 3.6`
- Spin in rad/s
- Shot mode
- Distance from contact point to current ball position, and to the goal line if a goal is scored

## Physics module boundaries

The physics module accepts:

- Ball state
- Arena collision mesh: pitch planes, optional walls, two goals
- Surface type
- Preset
- List of contact impulses for the tick

It returns:

- New ball state
- Collision events: ground, wall, post, crossbar, net
- Goal result or out-of-play result

It never looks up Bukkit players. Core converts players to capsules before calling physics.
