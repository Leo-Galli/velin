package io.github.leogalli.velin.core.match;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.api.ball.BallSnapshot;
import io.github.leogalli.velin.core.platform.BallDisplay;
import io.github.leogalli.velin.core.platform.BallRenderer;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;

/**
 * Per-arena ball display registry for matches.
 *
 * <p>Each arena owns at most one match ball. Spawning, updating, and removing a
 * ball on one arena never touches another arena's display, which keeps visual
 * entities isolated between concurrent matches.
 */
public final class ArenaMatchEntities {

    private final BallRenderer renderer;
    private final Map<ArenaId, BallDisplay> balls = new ConcurrentHashMap<>();

    /**
     * Creates the registry.
     *
     * @param renderer ball renderer
     */
    public ArenaMatchEntities(BallRenderer renderer) {
        this.renderer = Objects.requireNonNull(renderer, "renderer");
    }

    /**
     * Spawns the match ball for an arena when none exists.
     *
     * @param arenaId arena identity
     * @param location spawn location
     * @param snapshot ball snapshot
     * @return {@code true} when spawned
     */
    public boolean spawn(ArenaId arenaId, Location location, BallSnapshot snapshot) {
        Objects.requireNonNull(arenaId, "arenaId");
        Objects.requireNonNull(location, "location");
        Objects.requireNonNull(snapshot, "snapshot");
        if (balls.containsKey(arenaId)) {
            return false;
        }
        BallDisplay display = renderer.spawn(location, snapshot);
        balls.put(arenaId, display);
        return true;
    }

    /**
     * Updates the match ball for an arena.
     *
     * @param arenaId arena identity
     * @param location new location
     * @param snapshot ball snapshot
     * @return {@code true} when a display existed and was updated
     */
    public boolean update(ArenaId arenaId, Location location, BallSnapshot snapshot) {
        Objects.requireNonNull(arenaId, "arenaId");
        BallDisplay display = balls.get(arenaId);
        if (display == null) {
            return false;
        }
        renderer.update(display, location, snapshot);
        return true;
    }

    /**
     * Removes the match ball for an arena.
     *
     * @param arenaId arena identity
     * @return {@code true} when a display was removed
     */
    public boolean remove(ArenaId arenaId) {
        Objects.requireNonNull(arenaId, "arenaId");
        BallDisplay display = balls.remove(arenaId);
        if (display == null) {
            return false;
        }
        renderer.remove(display);
        return true;
    }

    /**
     * Removes every match ball.
     */
    public void removeAll() {
        for (ArenaId arenaId : Map.copyOf(balls).keySet()) {
            remove(arenaId);
        }
    }

    /**
     * Live ball count.
     *
     * @return number of arena balls
     */
    public int liveCount() {
        return balls.size();
    }

    /**
     * Display handle for an arena.
     *
     * @param arenaId arena identity
     * @return display handle, or empty
     */
    public Optional<BallDisplay> displayFor(ArenaId arenaId) {
        return Optional.ofNullable(balls.get(Objects.requireNonNull(arenaId, "arenaId")));
    }

    /**
     * Creates a fresh ball snapshot at rest for a spawn location.
     *
     * @param surface surface type
     * @return ball snapshot
     */
    public static BallSnapshot restingSnapshot(io.github.leogalli.velin.api.ball.SurfaceType surface) {
        Objects.requireNonNull(surface, "surface");
        return new BallSnapshot(
                new io.github.leogalli.velin.api.geom.Vector3(0.0, 0.0, 0.0),
                new io.github.leogalli.velin.api.geom.Vector3(0.0, 0.0, 0.0),
                new io.github.leogalli.velin.api.geom.Vector3(0.0, 0.0, 0.0),
                0.0,
                0.0,
                0.0,
                1.0,
                surface,
                true);
    }

    /**
     * Returns a stable identity for a ball display.
     *
     * @param display display handle
     * @return display id
     */
    public static UUID displayId(BallDisplay display) {
        return Objects.requireNonNull(display, "display").id();
    }
}
