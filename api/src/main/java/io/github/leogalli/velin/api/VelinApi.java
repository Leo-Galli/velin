package io.github.leogalli.velin.api;

import io.github.leogalli.velin.api.arena.ArenaService;
import io.github.leogalli.velin.api.ball.BallPhysicsEngine;
import io.github.leogalli.velin.api.match.MatchService;
import io.github.leogalli.velin.api.stats.StatsService;
import java.util.Objects;

/**
 * Loaded Velin API facade.
 *
 * <p>The plugin registers an instance on enable and clears it on disable.
 * Callers that invoke {@link #get()} while Velin is disabled receive an
 * {@link IllegalStateException}.
 */
public final class VelinApi {

    private static volatile VelinApi current;

    private final ArenaService arenas;
    private final MatchService matches;
    private final BallPhysicsEngine ballPhysics;
    private final StatsService stats;

    /**
     * Creates a facade over the four public services.
     *
     * @param arenas arena service
     * @param matches match service
     * @param ballPhysics ball physics read API
     * @param stats stats service
     */
    public VelinApi(
            ArenaService arenas,
            MatchService matches,
            BallPhysicsEngine ballPhysics,
            StatsService stats) {
        this.arenas = Objects.requireNonNull(arenas, "arenas");
        this.matches = Objects.requireNonNull(matches, "matches");
        this.ballPhysics = Objects.requireNonNull(ballPhysics, "ballPhysics");
        this.stats = Objects.requireNonNull(stats, "stats");
    }

    /**
     * Returns the loaded API.
     *
     * @return the registered API
     * @throws IllegalStateException if Velin is not enabled
     */
    public static VelinApi get() {
        VelinApi api = current;
        if (api == null) {
            throw new IllegalStateException("Velin is not enabled");
        }
        return api;
    }

    /**
     * Registers the loaded API. Called by the plugin on enable.
     *
     * @param api the live API
     */
    public static synchronized void register(VelinApi api) {
        current = Objects.requireNonNull(api, "api");
    }

    /**
     * Clears the loaded API. Called by the plugin on disable.
     */
    public static synchronized void unregister() {
        current = null;
    }

    /**
     * Returns whether an API instance is currently registered.
     *
     * @return {@code true} when Velin is enabled
     */
    public static boolean available() {
        return current != null;
    }

    /**
     * Arena lookup, validation, enable, and disable.
     *
     * @return the arena service
     */
    public ArenaService arenas() {
        return arenas;
    }

    /**
     * Match lookup, join, leave, and spectate.
     *
     * @return the match service
     */
    public MatchService matches() {
        return matches;
    }

    /**
     * Read-only ball snapshots and the documented admin impulse used by training tools.
     *
     * @return the ball physics API
     */
    public BallPhysicsEngine ballPhysics() {
        return ballPhysics;
    }

    /**
     * Career stats, ELO, and leaderboard pages.
     *
     * @return the stats service
     */
    public StatsService stats() {
        return stats;
    }
}
