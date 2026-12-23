package io.github.leogalli.velin.api.match;

import io.github.leogalli.velin.api.arena.ArenaId;
import java.util.Optional;
import java.util.UUID;

/**
 * Public match lookup, join, leave, and spectate operations.
 *
 * <p>Methods that change match state must be called on the arena region thread,
 * or the implementation schedules the work onto that thread.
 */
public interface MatchService {

    /**
     * Looks up the live or waiting match for an arena.
     *
     * @param arenaId arena identity
     * @return the match snapshot, or empty if the arena has no match
     */
    Optional<MatchSnapshot> matchByArena(ArenaId arenaId);

    /**
     * Looks up the match currently containing a player or spectator.
     *
     * @param playerId player UUID
     * @return the match snapshot, or empty if the player is not in a match
     */
    Optional<MatchSnapshot> matchByPlayer(UUID playerId);

    /**
     * Requests that a player join an arena waiting room or queue slot.
     *
     * <p>Must be called on the arena region thread, or the implementation
     * schedules the call onto that thread.
     *
     * @param playerId player UUID
     * @param arenaId arena identity
     */
    void join(UUID playerId, ArenaId arenaId);

    /**
     * Requests that a player leave their current queue, lobby, or match.
     *
     * <p>Must be called on the owning arena region thread, or the implementation
     * schedules the call onto that thread.
     *
     * @param playerId player UUID
     */
    void leave(UUID playerId);

    /**
     * Requests that a player spectate an arena.
     *
     * <p>Must be called on the arena region thread, or the implementation
     * schedules the call onto that thread.
     *
     * @param playerId player UUID
     * @param arenaId arena identity
     */
    void spectate(UUID playerId, ArenaId arenaId);
}
