package io.github.leogalli.velin.plugin;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.api.ball.BallSnapshot;
import io.github.leogalli.velin.api.ball.SurfaceType;
import io.github.leogalli.velin.api.event.BallKickEvent;
import io.github.leogalli.velin.api.event.BallTackleEvent;
import io.github.leogalli.velin.api.event.GoalScoredEvent;
import io.github.leogalli.velin.api.event.GoalkeeperSaveEvent;
import io.github.leogalli.velin.api.event.KickType;
import io.github.leogalli.velin.api.event.SaveType;
import io.github.leogalli.velin.api.event.TackleType;
import io.github.leogalli.velin.api.geom.Vector3;
import io.github.leogalli.velin.api.match.MatchFormat;
import io.github.leogalli.velin.api.match.MatchId;
import io.github.leogalli.velin.api.match.MatchPeriod;
import io.github.leogalli.velin.api.match.MatchPhase;
import io.github.leogalli.velin.api.match.MatchSnapshot;
import io.github.leogalli.velin.api.match.Score;
import io.github.leogalli.velin.api.match.TeamRoster;
import io.github.leogalli.velin.api.match.TeamSide;
import io.github.leogalli.velin.core.arena.Arena;
import io.github.leogalli.velin.core.arena.GoalEnd;
import io.github.leogalli.velin.core.arena.GoalSpec;
import io.github.leogalli.velin.core.arena.LoadedArena;
import io.github.leogalli.velin.core.control.AerialMath;
import io.github.leogalli.velin.core.control.ArenaPhysicsMesh;
import io.github.leogalli.velin.core.control.ControlTuning;
import io.github.leogalli.velin.core.control.DribbleMath;
import io.github.leogalli.velin.core.control.GoalkeeperMath;
import io.github.leogalli.velin.core.control.KickImpulse;
import io.github.leogalli.velin.core.control.KickMath;
import io.github.leogalli.velin.core.control.LagCompensation;
import io.github.leogalli.velin.core.control.PlayerCapsule;
import io.github.leogalli.velin.core.control.PlayerControlState;
import io.github.leogalli.velin.core.control.ShotMode;
import io.github.leogalli.velin.core.control.TackleMath;
import io.github.leogalli.velin.physics.MagnetismConstants;
import io.github.leogalli.velin.core.platform.BallDisplay;
import io.github.leogalli.velin.core.platform.BallRenderer;
import io.github.leogalli.velin.core.platform.PlatformScheduler;
import io.github.leogalli.velin.core.platform.ScheduledHandle;
import io.github.leogalli.velin.core.rules.SideState;
import io.github.leogalli.velin.physics.ArenaCollisionMesh;
import io.github.leogalli.velin.physics.BallIntegrator;
import io.github.leogalli.velin.physics.BallState;
import io.github.leogalli.velin.physics.CollisionKind;
import io.github.leogalli.velin.physics.IntegratorSettings;
import io.github.leogalli.velin.physics.PlayOutcome;
import io.github.leogalli.velin.physics.TickResult;
import io.github.leogalli.velin.physics.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Training ball runtime for one enabled arena.
 *
 * <p>The arena region timer owns ball physics and state mutation. Player input
 * events capture immutable snapshots and schedule actions onto the same arena
 * region, so every ball and state change stays on one thread. Public API events
 * fire from the real control path before an impulse applies.
 */
final class ArenaTrainingRuntime {

    /**
     * Immutable player input snapshot captured on the event thread.
     *
     * @param playerId player identity
     * @param feet foot position
     * @param look unit look direction
     * @param movement player velocity
     * @param strafe lateral input, positive to the right
     * @param onGround {@code true} when standing on the ground
     * @param sprinting {@code true} when sprinting
     * @param sneaking {@code true} when sneaking
     * @param ping reported latency in milliseconds
     */
    record InputSnapshot(
            UUID playerId,
            Vec3 feet,
            Vec3 look,
            Vec3 movement,
            double strafe,
            boolean onGround,
            boolean sprinting,
            boolean sneaking,
            int ping) {
    }

    private final Plugin plugin;
    private final PlatformScheduler scheduler;
    private final BallRenderer renderer;
    private final ArenaRuntime arenas;
    private final BallIntegrator integrator = new BallIntegrator();
    private final Map<UUID, PlayerControlState> states = new ConcurrentHashMap<>();
    private final Map<UUID, LagCompensation> histories = new ConcurrentHashMap<>();
    private volatile TrainingSession session;

    ArenaTrainingRuntime(Plugin plugin, PlatformScheduler scheduler, BallRenderer renderer, ArenaRuntime arenas) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.renderer = Objects.requireNonNull(renderer, "renderer");
        this.arenas = Objects.requireNonNull(arenas, "arenas");
    }

    /**
     * Starts a training session on an enabled arena.
     *
     * @param sender command sender for feedback
     * @param arenaIdText arena id text
     */
    void start(CommandSender sender, String arenaIdText) {
        ArenaId id;
        try {
            id = ArenaId.of(arenaIdText);
        } catch (IllegalArgumentException exception) {
            feedback(sender, exception.getMessage());
            return;
        }
        if (!arenas.ready()) {
            feedback(sender, "Arenas are still loading.");
            return;
        }
        Optional<LoadedArena> loaded = arenas.registry().find(id);
        if (loaded.isEmpty()) {
            feedback(sender, "Arena '" + arenaIdText + "' is not loaded.");
            return;
        }
        if (!loaded.get().enabled()) {
            feedback(sender, "Arena '" + arenaIdText + "' is disabled. Validate and enable it first.");
            return;
        }
        Arena arena = loaded.get().arena();
        World world = Bukkit.getWorld(arena.worldName());
        if (world == null) {
            feedback(sender, "World '" + arena.worldName() + "' is not loaded.");
            return;
        }
        Location centre = new Location(
                world,
                arena.pitch().centre().x(),
                arena.pitch().surfaceY(),
                arena.pitch().centre().z());
        scheduler.runAt(centre, () -> startOnRegion(sender, arena, centre));
    }

    /**
     * Stops the active training session.
     *
     * @param sender command sender for feedback
     */
    void stop(CommandSender sender) {
        TrainingSession current = session;
        if (current == null) {
            feedback(sender, "No training session is active.");
            return;
        }
        scheduler.runAt(current.centre, () -> {
            stopOnRegion();
            feedback(sender, "Stopped training on arena " + current.arena.id().value() + ".");
        });
    }

    private void startOnRegion(CommandSender sender, Arena arena, Location centre) {
        stopOnRegion();
        ArenaCollisionMesh mesh = ArenaPhysicsMesh.mesh(arena);
        IntegratorSettings settings = ArenaPhysicsMesh.settings(arena);
        Vec3 spawn = new Vec3(
                arena.pitch().centre().x(),
                arena.pitch().surfaceY() + io.github.leogalli.velin.physics.PhysicsConstants.RADIUS_M,
                arena.pitch().centre().z());
        BallState ball = new BallState(spawn, Vec3.ZERO, Vec3.ZERO, mesh.surface(), true);
        TrainingSession next = new TrainingSession(
                arena, mesh, settings, ball, new MatchId(UUID.randomUUID()), centre, Bukkit.getWorld(arena.worldName()));
        session = next;
        next.display = renderer.spawn(centre.clone().add(0.0, io.github.leogalli.velin.physics.PhysicsConstants.RADIUS_M, 0.0), snapshot(next));
        next.ticker = scheduler.runAtTimer(centre, () -> tick(next), 1L, 1L);
        plugin.getLogger().info("Started training ball on arena " + arena.id().value());
        feedback(sender, "Started training on arena " + arena.id().value() + ". Left click starts and releases a charged kick, sneak-left tackles, sneak-swap cycles shot mode, /velin kick runs a debug kick, /velin keeper toggles goalkeeper mode.");
    }

    private void stopOnRegion() {
        TrainingSession current = session;
        session = null;
        if (current == null) {
            return;
        }
        if (current.ticker != null) {
            current.ticker.cancel();
        }
        if (current.display != null) {
            renderer.remove(current.display);
        }
        states.clear();
        histories.clear();
        plugin.getLogger().info("Stopped training ball on arena " + current.arena.id().value());
    }

    /**
     * Stops the session, removes displays, and clears controls. Safe when idle.
     */
    void shutdown() {
        TrainingSession current = session;
        if (current == null) {
            states.clear();
            histories.clear();
            return;
        }
        if (current.ticker != null) {
            current.ticker.cancel();
        }
        if (current.display != null) {
            renderer.remove(current.display);
        }
        session = null;
        states.clear();
        histories.clear();
        plugin.getLogger().info("Removed training ball displays");
    }

    /**
     * Reports whether a training session is active.
     *
     * @return {@code true} when active
     */
    boolean active() {
        TrainingSession current = session;
        return current != null && current.world != null;
    }

    /**
     * Reports whether a player is in the active session world.
     *
     * @param player player
     * @return {@code true} when the player can use training controls
     */
    boolean accepts(Player player) {
        TrainingSession current = session;
        return current != null && current.world != null && player.getWorld().equals(current.world);
    }

    /**
     * Arena of the active session, if any.
     *
     * @return arena id text or {@code null}
     */
    String activeArenaId() {
        TrainingSession current = session;
        return current == null ? null : current.arena.id().value();
    }

    /**
     * Handles a left click: punt while holding, release a charge, start a tackle
     * when sneaking, or start charging.
     *
     * @param player player
     * @param snapshot input snapshot captured on the event thread
     */
    void handleLeftClick(Player player, InputSnapshot snapshot) {
        TrainingSession current = session;
        if (current == null) {
            return;
        }
        scheduler.runAt(current.centre, () -> {
            if (session != current) {
                return;
            }
            PlayerControlState state = state(snapshot.playerId());
            if (state.holdingBall()) {
                releaseKeeperBallOnRegion(player, true, snapshot, current, state);
                return;
            }
            if (state.charging()) {
                releaseChargedKick(player, snapshot, current, state);
                return;
            }
            if (snapshot.sneaking()) {
                attemptTackle(player, snapshot, current, state);
                return;
            }
            state.startCharge(current.tick);
        });
    }

    /**
     * Handles a right click: throw while holding, or dive as goalkeeper.
     *
     * @param player player
     * @param snapshot input snapshot captured on the event thread
     */
    void handleRightClick(Player player, InputSnapshot snapshot) {
        TrainingSession current = session;
        if (current == null) {
            return;
        }
        scheduler.runAt(current.centre, () -> {
            if (session != current) {
                return;
            }
            PlayerControlState state = state(snapshot.playerId());
            if (state.holdingBall()) {
                releaseKeeperBallOnRegion(player, false, snapshot, current, state);
                return;
            }
            if (snapshot.playerId().equals(current.keeperId)) {
                attemptDive(player, snapshot, current, state);
            }
        });
    }

    private void releaseChargedKick(
            Player player, InputSnapshot snapshot, TrainingSession current, PlayerControlState state) {
        OptionalDoubleResult held = releaseCharge(state, current.tick);
        if (!held.released) {
            return;
        }
        if (!state.canKick(current.tick)) {
            message(player, "You are recovering and cannot kick yet.");
            return;
        }
        Vec3 ball = current.ball.position();
        if (!KickMath.inKickRange(snapshot.feet(), snapshot.look(), ball)) {
            message(player, "Ball not in kick range.");
            return;
        }
        KickImpulse impulse = aerialOrChargedKick(current, snapshot, state, held.seconds);
        applyKick(player, impulse, current, true);
    }

    /**
     * Applies a debug kick command with an explicit mode and charge.
     *
     * @param player player
     * @param mode shot mode
     * @param charge charge fraction
     * @param snapshot input snapshot
     */
    void debugKick(Player player, ShotMode mode, double charge, InputSnapshot snapshot) {
        TrainingSession current = session;
        if (current == null) {
            message(player, "No training session is active. Start one with /velin admin training <arena>.");
            return;
        }
        scheduler.runAt(current.centre, () -> {
            if (session != current) {
                return;
            }
            if (!KickMath.inKickRange(snapshot.feet(), snapshot.look(), current.ball.position())) {
                message(player, "Ball not in kick range.");
                return;
            }
            KickImpulse impulse = KickMath.kick(mode, charge, snapshot.look(), snapshot.movement(), snapshot.strafe());
            applyKick(player, impulse, current, true);
        });
    }

    private void attemptTackle(
            Player player, InputSnapshot snapshot, TrainingSession current, PlayerControlState state) {
        TackleType usedType = snapshot.sprinting() ? TackleType.SLIDING : TackleType.STANDING;
        if (!state.tackleCooldown().ready(current.tick, usedType)) {
            message(player, "Tackle is on cooldown.");
            return;
        }
        // A failed tackle still consumes the cooldown.
        state.recordTackle(current.tick, usedType);
        Vec3 tacklerFeet = rewoundFeet(snapshot.playerId(), current.tick, snapshot.ping(), snapshot.feet());
        Vec3 ball = current.ball.position();
        Player nominee = dribbler(current, snapshot.playerId());
        if (nominee != null && state(nominee.getUniqueId()).holdingBall()) {
            message(player, "A goalkeeper holding the ball cannot be tackled.");
            return;
        }
        Vec3 dribblerFeet = nominee == null ? null : snapshotPosition(nominee);
        boolean eligible = usedType == TackleType.SLIDING
                ? TackleMath.slidingEligible(tacklerFeet, ball)
                : TackleMath.standingEligible(tacklerFeet, snapshot.look(), ball, dribblerFeet);
        if (!eligible) {
            message(player, "Tackle missed.");
            return;
        }
        BallTackleEvent event = new BallTackleEvent(
                player, Optional.ofNullable(nominee), current.matchId, usedType, snapshot(current));
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }
        current.ball.setVelocity(TackleMath.knockVelocity(usedType, snapshot.look()));
        current.ball.setAngularVelocity(Vec3.ZERO);
        current.ownerId = snapshot.playerId();
        message(player, "Tackle won the ball.");
    }

    private void attemptDive(
            Player player, InputSnapshot snapshot, TrainingSession current, PlayerControlState state) {
        if (!state.canDive(current.tick)) {
            message(player, "Dive is on cooldown.");
            return;
        }
        double strafe = snapshot.strafe();
        Vec3 direction = GoalkeeperMath.diveDirection(strafe == 0.0 ? 1.0 : strafe, snapshot.look());
        state.startDive(current.tick, direction);
        Vec3 velocity = GoalkeeperMath.diveVelocity(direction);
        // Bukkit velocity is blocks per tick; divide metres per second by 20.
        scheduler.runOn(player, () -> player.setVelocity(new org.bukkit.util.Vector(
                velocity.x() / 20.0, velocity.y() / 20.0, velocity.z() / 20.0)));
        message(player, "Dive.");
    }

    /**
     * Cycles a player's shot mode.
     *
     * @param player player
     */
    void cycleShotMode(Player player) {
        TrainingSession current = session;
        if (current == null) {
            message(player, "No training session is active.");
            return;
        }
        scheduler.runAt(current.centre, () -> {
            PlayerControlState state = state(player.getUniqueId());
            ShotMode mode = state.cycleShotMode();
            String line = "Shot mode: " + mode.name();
            message(player, line);
            showActionBar(player, line);
        });
    }

    /**
     * Toggles the designated goalkeeper for the active session.
     *
     * @param player player
     */
    void toggleKeeper(Player player) {
        TrainingSession current = session;
        if (current == null) {
            message(player, "No training session is active.");
            return;
        }
        scheduler.runAt(current.centre, () -> {
            if (session != current) {
                return;
            }
            if (!player.getWorld().equals(current.world)) {
                message(player, "Stand in world " + current.arena.worldName() + " to toggle goalkeeper mode.");
                return;
            }
            if (player.getUniqueId().equals(current.keeperId)) {
                current.keeperId = null;
                state(player.getUniqueId()).resetTransient();
                message(player, "Goalkeeper mode off.");
            } else {
                if (current.keeperId != null) {
                    Player previous = Bukkit.getPlayer(current.keeperId);
                    if (previous != null) {
                        state(current.keeperId).resetTransient();
                        message(previous, "Goalkeeper mode transferred.");
                    }
                }
                current.keeperId = player.getUniqueId();
                message(player, "Goalkeeper mode on. Sneak-right click dives, left click punts while holding the ball, and right click throws.");
            }
        });
    }

    private void releaseKeeperBallOnRegion(
            Player player, boolean punt, InputSnapshot snapshot, TrainingSession current, PlayerControlState state) {
        if (!state.holdingBall()) {
            return;
        }
        state.releaseHold();
        KickImpulse impulse = new KickImpulse(
                punt ? KickType.PUNT : KickType.THROW,
                punt ? GoalkeeperMath.puntVelocity(snapshot.look()) : GoalkeeperMath.handThrowVelocity(snapshot.look()),
                Vec3.ZERO);
        Vec3 hand = snapshot.feet()
                .add(Vec3.UP.scale(1.10))
                .add(snapshot.look().horizontal().normalized().scale(0.40));
        current.ball.setPosition(hand);
        current.ownerId = null;
        applyKick(player, impulse, current, false);
    }

    /**
     * Removes transient state for a player that left.
     *
     * @param playerId player identity
     */
    void removePlayer(UUID playerId) {
        states.remove(playerId);
        histories.remove(playerId);
    }

    private KickImpulse aerialOrChargedKick(
            TrainingSession current, InputSnapshot snapshot, PlayerControlState state, double heldSeconds) {
        double charge = KickMath.chargeFraction(heldSeconds);
        Vec3 ball = current.ball.position();
        double heightAboveFeet = ball.y() - snapshot.feet().y();
        double angle = KickMath.angleDegrees(snapshot.look(), ball.subtract(snapshot.feet()));
        if (AerialMath.headerEligible(!snapshot.onGround(), heightAboveFeet, angle)) {
            return new KickImpulse(KickType.HEADER, AerialMath.headerVelocity(snapshot.look()), Vec3.ZERO);
        }
        if (AerialMath.volleyEligible(heightAboveFeet, !snapshot.onGround() || current.ball.velocity().y() < 0.0)) {
            AerialMath.Timing timing = AerialMath.volleyTiming(0.0, current.tick, snapshot.playerId());
            if (timing.inWindow()) {
                Vec3 velocity = AerialMath.volleyVelocity(snapshot.look(), timing.scale()).add(timing.error());
                return new KickImpulse(KickType.VOLLEY, velocity, Vec3.ZERO);
            }
        }
        if (AerialMath.halfVolleyEligible(state.secondsSinceBounce(current.tick), heightAboveFeet)) {
            return new KickImpulse(KickType.HALF_VOLLEY, AerialMath.halfVolleyVelocity(snapshot.look(), charge), Vec3.ZERO);
        }
        return KickMath.kick(state.shotMode(), charge, snapshot.look(), snapshot.movement(), snapshot.strafe());
    }

    private void applyKick(Player player, KickImpulse impulse, TrainingSession current, boolean resetOwner) {
        BallKickEvent event = new BallKickEvent(
                player, current.matchId, impulse.kickType(), toApi(impulse.velocity()), toApi(impulse.spin()), snapshot(current));
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }
        current.ball.setVelocity(impulse.velocity());
        current.ball.setAngularVelocity(impulse.spin());
        if (resetOwner) {
            current.ownerId = player.getUniqueId();
        }
    }

    private void tick(TrainingSession current) {
        if (session != current || current.world == null) {
            return;
        }
        current.tick++;
        List<Player> nearby = nearbyPlayers(current);
        for (Player player : nearby) {
            PlayerControlState state = state(player.getUniqueId());
            histories.computeIfAbsent(player.getUniqueId(), key -> new LagCompensation())
                    .record(current.tick, PlayerCapsule.of(fromLocation(player.getLocation()), player.isSneaking()));
            if (state.charging()) {
                actionBarCharge(player, state, current.tick);
            }
            if (state.holdingBall()) {
                int remaining = state.tickHold();
                if (remaining <= 0) {
                    dropHeldBall(current, state, player);
                } else if (current.tick % 5 == 0) {
                    showActionBar(player, "Holding ball " + String.format(java.util.Locale.ROOT, "%.1f", remaining * 0.05) + "s");
                }
            }
        }
        Player keeper = keeperPlayer(current, nearby);
        if (keeper != null) {
            if (state(keeper.getUniqueId()).holdingBall()) {
                holdBallPosition(current, keeper);
                renderBall(current);
                return;
            }
            if (tryGoalkeeperSave(current, keeper) && state(keeper.getUniqueId()).holdingBall()) {
                renderBall(current);
                return;
            }
        }
        applyMagnetism(current, nearby);
        TickResult result = integrator.stepTick(current.ball, current.mesh, current.settings);
        boolean bounced = result.collisions().stream().anyMatch(event -> event.kind() == CollisionKind.GROUND);
        if (bounced) {
            for (Player player : nearby) {
                state(player.getUniqueId()).recordBounce(current.tick);
            }
        }
        if (result.outcome() != PlayOutcome.IN_PLAY) {
            if (result.outcome() == PlayOutcome.GOAL) {
                announceGoal(current, result.scoringEnd().orElseThrow(), nearby);
            } else {
                for (Player player : nearby) {
                    message(player, "Ball out of play. Reset to the centre spot.");
                }
            }
            resetBallToCentre(current);
        }
        renderBall(current);
    }

    private void announceGoal(
            TrainingSession current,
            io.github.leogalli.velin.physics.GoalEnd crossedEnd,
            List<Player> nearby) {
        GoalEnd end = crossedEnd == io.github.leogalli.velin.physics.GoalEnd.NEGATIVE_Z
                ? GoalEnd.NEGATIVE_Z
                : GoalEnd.POSITIVE_Z;
        TeamSide scoring = new SideState().attackingTeamAt(end);
        BallSnapshot ball = snapshot(current);
        MatchSnapshot matchSnapshot = new MatchSnapshot(
                current.matchId,
                current.arena.id(),
                MatchFormat.FREE_PLAY,
                MatchPhase.IN_PLAY,
                current.score,
                current.tick / 20,
                MatchPeriod.FIRST_HALF,
                new TeamRoster(TeamSide.TEAM_A, List.of()),
                new TeamRoster(TeamSide.TEAM_B, List.of()),
                Optional.of(ball),
                List.of());
        UUID scorer = current.ownerId == null ? new UUID(0L, 0L) : current.ownerId;
        GoalScoredEvent event = new GoalScoredEvent(matchSnapshot, scoring, scorer, Optional.empty(), ball);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            for (Player player : nearby) {
                message(player, "Goal cancelled by a listener.");
            }
            return;
        }
        current.score = new Score(
                current.score.teamA() + (scoring == TeamSide.TEAM_A ? 1 : 0),
                current.score.teamB() + (scoring == TeamSide.TEAM_B ? 1 : 0));
        for (Player player : nearby) {
            message(player, "Goal for " + scoring.name() + ". Score "
                    + current.score.teamA() + "-" + current.score.teamB()
                    + ". Ball reset to the centre spot.");
        }
        plugin.getLogger().info("Goal scored on arena " + current.arena.id().value() + " team=" + scoring.name());
    }

    private void renderBall(TrainingSession current) {
        if (current.display != null) {
            renderer.update(current.display, toLocation(current.world, current.ball.position()), snapshot(current));
        }
    }

    private void applyMagnetism(TrainingSession current, List<Player> nearby) {
        MagnetismConstants magnetism = io.github.leogalli.velin.physics.PhysicsPreset
                .valueOf(current.arena.physicsPreset().name())
                .magnetism();
        double closeAccel = magnetism.closeControlMaxAccel();
        double sprintAccel = magnetism.sprintMaxAccel();
        Player owner = null;
        DribbleMath.MagnetResult chosen = DribbleMath.MagnetResult.INACTIVE;
        double bestDistance = Double.MAX_VALUE;
        for (Player player : nearby) {
            PlayerControlState state = state(player.getUniqueId());
            if (state.holdingBall()) {
                continue;
            }
            Vec3 feet = fromLocation(player.getLocation());
            Vec3 look = fromLocation(player.getLocation().getDirection());
            Vec3 movement = fromLocation(player.getVelocity()).scale(20.0);
            DribbleMath.MagnetResult result = DribbleMath.evaluate(
                    current.ball.position(),
                    current.ball.velocity(),
                    feet,
                    movement,
                    look,
                    state.charging(),
                    player.isSprinting(),
                    state.magnetSuppressed(current.tick),
                    state.stamina(),
                    closeAccel,
                    sprintAccel);
            if (!result.active()) {
                if (result.heavyTouch()) {
                    state.suppressMagnetism(current.tick, ControlTuning.HEAVY_TOUCH_SECONDS);
                    Vec3 forward = DribbleMath.forwardDirection(look, movement);
                    current.ball.setVelocity(current.ball.velocity()
                            .add(forward.scale(ControlTuning.HEAVY_TOUCH_IMPULSE)));
                    current.ownerId = player.getUniqueId();
                }
                continue;
            }
            double distance = current.ball.position().subtract(feet).length();
            if (distance < bestDistance && (current.ownerId == null || current.ownerId.equals(player.getUniqueId())
                    || !nearby.stream().anyMatch(other -> other.getUniqueId().equals(current.ownerId)
                            && current.ball.position().subtract(fromLocation(other.getLocation())).length() < distance))) {
                bestDistance = distance;
                owner = player;
                chosen = result;
            }
        }
        if (owner == null || !chosen.active()) {
            return;
        }
        Vec3 velocity = current.ball.velocity().add(chosen.acceleration().scale(0.05));
        Vec3 playerMovement = fromLocation(owner.getVelocity()).scale(20.0);
        velocity = DribbleMath.capRelativeSpeed(velocity, playerMovement, playerMovement.horizontalLength());
        current.ball.setVelocity(velocity);
        current.ownerId = owner.getUniqueId();
        PlayerControlState ownerState = state(owner.getUniqueId());
        if (chosen.sprint()) {
            ownerState.spendStamina(ControlTuning.STAMINA_SPRINT_COST_PER_SECOND * 0.05);
        } else {
            ownerState.regenerateStamina(ControlTuning.STAMINA_REGEN_PER_SECOND * 0.05);
        }
    }

    private boolean tryGoalkeeperSave(TrainingSession current, Player keeper) {
        UUID keeperId = keeper.getUniqueId();
        PlayerControlState state = state(keeperId);
        Vec3 feet = fromLocation(keeper.getLocation());
        Vec3 look = fromLocation(keeper.getLocation().getDirection());
        LagCompensation history = histories.get(keeperId);
        Vec3 rewoundFeet = history == null ? feet : capsuleFeet(history.rewind(current.tick, keeper.getPing()), feet);
        boolean diving = state.diving(current.tick);
        if (!GoalkeeperMath.inCatchEnvelope(current.ball.position(), rewoundFeet, true, diving, state.diveDirection())) {
            return false;
        }
        GoalSpec defendedGoal = nearestGoal(current.arena, feet);
        Vec3 goalCentre = new Vec3(defendedGoal.centre().x(), defendedGoal.centre().y(), defendedGoal.centre().z());
        if (!GoalkeeperMath.ballTowardsGoal(current.ball.velocity(), current.ball.position(), goalCentre)
                || current.ball.velocity().length() < 0.5) {
            return false;
        }
        double speed = current.ball.velocity().length();
        double faceAngle = KickMath.angleDegrees(look, current.ball.position().subtract(feet.add(Vec3.UP.scale(1.0))));
        SaveType saveType = GoalkeeperMath.saveType(speed, faceAngle);
        BallSnapshot before = snapshot(current);
        if (saveType == SaveType.CATCH) {
            state.startHold(GoalkeeperMath.holdTicks(current.arena.rulesPreset()));
            current.ball.setVelocity(Vec3.ZERO);
            current.ball.setAngularVelocity(Vec3.ZERO);
            current.ownerId = null;
            holdBallPosition(current, keeper);
            showActionBar(keeper, "Holding ball " + String.format(java.util.Locale.ROOT, "%.1f", state.holdTicksRemaining() * 0.05) + "s");
        } else {
            current.ball.setVelocity(GoalkeeperMath.parryVelocity(current.ball.velocity(), current.tick, keeperId));
            current.ownerId = null;
        }
        Bukkit.getPluginManager().callEvent(new GoalkeeperSaveEvent(keeper, current.matchId, saveType, before));
        plugin.getLogger().info("Goalkeeper save " + saveType.name() + " on arena " + current.arena.id().value());
        return true;
    }

    private void holdBallPosition(TrainingSession current, Player keeper) {
        Vec3 feet = fromLocation(keeper.getLocation());
        Vec3 forward = fromLocation(keeper.getLocation().getDirection()).horizontal().normalized();
        if (forward.lengthSquared() < 0.5) {
            forward = new Vec3(0.0, 0.0, 1.0);
        }
        current.ball.setPosition(feet.add(Vec3.UP.scale(1.05)).add(forward.scale(0.45)));
        current.ball.setVelocity(Vec3.ZERO);
        current.ball.setAngularVelocity(Vec3.ZERO);
    }

    private void dropHeldBall(TrainingSession current, PlayerControlState state, Player keeper) {
        state.releaseHold();
        Vec3 feet = fromLocation(keeper.getLocation());
        current.ball.setPosition(new Vec3(
                feet.x(),
                current.mesh.surfaceY() + io.github.leogalli.velin.physics.PhysicsConstants.RADIUS_M,
                feet.z()));
        current.ball.setVelocity(Vec3.ZERO);
        current.ownerId = keeper.getUniqueId();
        message(keeper, "Hold expired. Ball dropped at your feet.");
    }

    private void resetBallToCentre(TrainingSession current) {
        current.ball.setPosition(new Vec3(
                current.arena.pitch().centre().x(),
                current.arena.pitch().surfaceY() + io.github.leogalli.velin.physics.PhysicsConstants.RADIUS_M,
                current.arena.pitch().centre().z()));
        current.ball.setVelocity(Vec3.ZERO);
        current.ball.setAngularVelocity(Vec3.ZERO);
        current.ball.setOrientation(io.github.leogalli.velin.physics.Quat.IDENTITY);
        current.ball.setInNet(false);
        current.ball.setNetGoal(null);
        current.ownerId = null;
    }

    private void actionBarCharge(Player player, PlayerControlState state, int tick) {
        if (tick % 2 != 0) {
            return;
        }
        double charge = state.chargeFraction(tick);
        int filled = (int) Math.round(charge * 10.0);
        String bar = "[" + "#".repeat(filled) + "-".repeat(10 - filled) + "]";
        showActionBar(player, state.shotMode().name()
                + " "
                + bar
                + " "
                + Math.round(charge * 100.0)
                + "%");
    }

    private void showActionBar(Player player, String text) {
        scheduler.runOn(player, () -> PaperPlainText.actionBar(player, text));
    }

    private void message(Player player, String text) {
        scheduler.runOn(player, () -> player.sendMessage(text));
    }

    private void feedback(CommandSender sender, String text) {
        if (sender instanceof Player player) {
            message(player, text);
        } else {
            sender.sendMessage(text);
        }
    }

    private List<Player> nearbyPlayers(TrainingSession current) {
        List<Player> players = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getWorld().equals(current.world)
                    && current.arena.spectatorBounds().contains(
                            new io.github.leogalli.velin.core.arena.ArenaPoint(
                                    player.getLocation().getX(),
                                    player.getLocation().getY(),
                                    player.getLocation().getZ()),
                            8.0)) {
                players.add(player);
            }
        }
        return players;
    }

    private Player dribbler(TrainingSession current, UUID except) {
        if (current.ownerId == null || current.ownerId.equals(except)) {
            return null;
        }
        Player owner = Bukkit.getPlayer(current.ownerId);
        if (owner == null || !owner.isOnline()) {
            return null;
        }
        return owner;
    }

    private Vec3 snapshotPosition(Player player) {
        return fromLocation(player.getLocation());
    }

    private Vec3 rewoundFeet(UUID playerId, int tick, int ping, Vec3 fallback) {
        LagCompensation history = histories.get(playerId);
        if (history == null) {
            return fallback;
        }
        return capsuleFeet(history.rewind(tick, ping), fallback);
    }

    private static Vec3 capsuleFeet(PlayerCapsule capsule, Vec3 fallback) {
        return capsule == null ? fallback : capsule.feet();
    }

    private Player keeperPlayer(TrainingSession current, List<Player> nearby) {
        if (current.keeperId == null) {
            return null;
        }
        for (Player player : nearby) {
            if (player.getUniqueId().equals(current.keeperId)) {
                return player;
            }
        }
        return null;
    }

    private static GoalSpec nearestGoal(Arena arena, Vec3 position) {
        GoalSpec negative = arena.negativeZGoal();
        GoalSpec positive = arena.positiveZGoal();
        double dNegative = new Vec3(negative.centre().x(), negative.centre().y(), negative.centre().z())
                .subtract(position)
                .length();
        double dPositive = new Vec3(positive.centre().x(), positive.centre().y(), positive.centre().z())
                .subtract(position)
                .length();
        return dNegative <= dPositive ? negative : positive;
    }

    private PlayerControlState state(UUID playerId) {
        return states.computeIfAbsent(playerId, PlayerControlState::new);
    }

    private OptionalDoubleResult releaseCharge(PlayerControlState state, int tick) {
        if (!state.charging()) {
            return new OptionalDoubleResult(false, 0.0);
        }
        double held = state.releaseCharge(tick).orElse(0.0);
        return new OptionalDoubleResult(true, held);
    }

    private BallSnapshot snapshot(TrainingSession current) {
        BallState ball = current.ball;
        io.github.leogalli.velin.physics.Quat orientation = ball.orientation();
        return new BallSnapshot(
                toApi(ball.position()),
                toApi(ball.velocity()),
                toApi(ball.angularVelocity()),
                orientation.x(),
                orientation.y(),
                orientation.z(),
                orientation.w(),
                current.arena.surface(),
                ball.inPlay());
    }

    private static Vector3 toApi(Vec3 vector) {
        return new Vector3(vector.x(), vector.y(), vector.z());
    }

    private static Vec3 fromLocation(Location location) {
        return new Vec3(location.getX(), location.getY(), location.getZ());
    }

    private static Vec3 fromLocation(org.bukkit.util.Vector vector) {
        return new Vec3(vector.getX(), vector.getY(), vector.getZ());
    }

    private static Location toLocation(World world, Vec3 position) {
        return new Location(world, position.x(), position.y(), position.z());
    }

    private record OptionalDoubleResult(boolean released, double seconds) {
    }

    private static final class TrainingSession {

        private final Arena arena;
        private final ArenaCollisionMesh mesh;
        private final IntegratorSettings settings;
        private final BallState ball;
        private final MatchId matchId;
        private final Location centre;
        private final World world;
        private BallDisplay display;
        private ScheduledHandle ticker;
        private int tick;
        private UUID keeperId;
        private UUID ownerId;
        private Score score = Score.ZERO;

        private TrainingSession(
                Arena arena,
                ArenaCollisionMesh mesh,
                IntegratorSettings settings,
                BallState ball,
                MatchId matchId,
                Location centre,
                World world) {
            this.arena = arena;
            this.mesh = mesh;
            this.settings = settings;
            this.ball = ball;
            this.matchId = matchId;
            this.centre = centre;
            this.world = world;
        }
    }
}
