package io.github.leogalli.velin.core.ball;

import io.github.leogalli.velin.api.ball.BallSnapshot;
import io.github.leogalli.velin.api.ball.SurfaceType;
import io.github.leogalli.velin.api.geom.Vector3;
import io.github.leogalli.velin.core.platform.BallDisplay;
import io.github.leogalli.velin.core.platform.BallRenderer;
import io.github.leogalli.velin.core.platform.PlatformScheduler;
import io.github.leogalli.velin.core.platform.ScheduledHandle;
import io.github.leogalli.velin.physics.BallIntegrator;
import io.github.leogalli.velin.physics.BallState;
import io.github.leogalli.velin.physics.GroundPlane;
import io.github.leogalli.velin.physics.IntegratorSettings;
import io.github.leogalli.velin.physics.PhysicsConstants;
import io.github.leogalli.velin.physics.Quat;
import io.github.leogalli.velin.physics.SurfaceMaterial;
import io.github.leogalli.velin.physics.Vec3;
import java.util.Objects;
import org.bukkit.Location;
import org.bukkit.World;

/**
 * Single training football used to exercise physics, the scheduler, and the renderer
 * before arenas exist.
 *
 * <p>The match tick is a location timer at the ball. Physics integrates with no
 * Bukkit calls. The published snapshot is then handed to the renderer, which
 * schedules display updates on the entity schedulers.
 */
public final class TrainingBallRuntime {

    private final PlatformScheduler scheduler;
    private final BallRenderer renderer;
    private final BallIntegrator integrator = new BallIntegrator();
    private final IntegratorSettings settings = IntegratorSettings.realistic();

    private BallState ball;
    private BallDisplay display;
    private ScheduledHandle ticker;
    private World world;
    private double surfaceY;

    /**
     * Creates a runtime that ticks through the supplied ports.
     *
     * @param scheduler platform scheduler
     * @param renderer ball renderer
     */
    public TrainingBallRuntime(PlatformScheduler scheduler, BallRenderer renderer) {
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.renderer = Objects.requireNonNull(renderer, "renderer");
    }

    /**
     * Spawns a training ball if none is live. Must run on the region that owns {@code location}.
     *
     * @param location pitch location; the ball rests one radius above this Y
     * @return {@code true} when a new ball was spawned
     */
    public synchronized boolean spawn(Location location) {
        Objects.requireNonNull(location, "location");
        World spawnWorld = Objects.requireNonNull(location.getWorld(), "world");
        if (display != null) {
            return false;
        }
        this.world = spawnWorld;
        this.surfaceY = location.getY();
        Vec3 centre = new Vec3(location.getX(), surfaceY + PhysicsConstants.RADIUS_M, location.getZ());
        ball = new BallState(centre, Vec3.ZERO, new Vec3(0.0, 8.0, 0.0), SurfaceMaterial.GRASS, true);
        Location centreLocation = toLocation(centre);
        display = renderer.spawn(centreLocation, snapshot());
        ticker = scheduler.runAtTimer(centreLocation, this::tick, 1L, 1L);
        return true;
    }

    /**
     * Stops the tick and removes the display. Safe to call when no ball is live.
     */
    public synchronized void shutdown() {
        if (ticker != null) {
            ticker.cancel();
            ticker = null;
        }
        if (display != null) {
            renderer.remove(display);
            display = null;
        }
        renderer.removeAll();
        ball = null;
        world = null;
    }

    /**
     * Returns whether a training ball is currently spawned.
     *
     * @return {@code true} when a ball is live
     */
    public synchronized boolean live() {
        return display != null;
    }

    /**
     * Returns the last published snapshot, or {@code null} when no ball is live.
     *
     * @return snapshot
     */
    public synchronized BallSnapshot snapshotOrNull() {
        return ball == null ? null : snapshot();
    }

    private void tick() {
        BallDisplay liveDisplay;
        BallSnapshot published;
        Location nextLocation;
        synchronized (this) {
            if (ball == null || display == null || world == null) {
                return;
            }
            integrator.stepTick(ball, new GroundPlane(surfaceY, SurfaceMaterial.GRASS), settings);
            liveDisplay = display;
            published = snapshot();
            nextLocation = toLocation(ball.position());
        }
        renderer.update(liveDisplay, nextLocation, published);
    }

    private BallSnapshot snapshot() {
        Quat orientation = ball.orientation();
        return new BallSnapshot(
                toApi(ball.position()),
                toApi(ball.velocity()),
                toApi(ball.angularVelocity()),
                orientation.x(),
                orientation.y(),
                orientation.z(),
                orientation.w(),
                SurfaceType.GRASS,
                ball.inPlay());
    }

    private Location toLocation(Vec3 position) {
        return new Location(world, position.x(), position.y(), position.z());
    }

    private static Vector3 toApi(Vec3 vector) {
        return new Vector3(vector.x(), vector.y(), vector.z());
    }
}
