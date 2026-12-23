package io.github.leogalli.velin.core.arena;

import io.github.leogalli.velin.api.arena.ArenaId;

/**
 * Reports whether an arena currently hosts a live match.
 *
 * <p>Reload refuses to replace an occupied arena. Until the match engine exists,
 * the default implementation reports every arena as idle.
 */
@FunctionalInterface
public interface ArenaOccupancy {

    /**
     * Idle occupancy used before matches exist.
     */
    ArenaOccupancy IDLE = arenaId -> false;

    /**
     * Returns whether {@code arenaId} has a live match.
     *
     * @param arenaId arena identity
     * @return {@code true} when reload must refuse to replace the arena
     */
    boolean hasLiveMatch(ArenaId arenaId);
}
