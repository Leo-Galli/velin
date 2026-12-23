package io.github.leogalli.velin.api.match;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable per-match statistics for one player.
 *
 * @param playerId player UUID
 * @param team team side
 * @param role tactical role
 * @param goals goals scored
 * @param assists assists
 * @param saves goalkeeper saves
 * @param touches ball touches
 */
public record PlayerMatchStatsSnapshot(
        UUID playerId,
        TeamSide team,
        TacticalRole role,
        int goals,
        int assists,
        int saves,
        int touches) {

    /**
     * Rejects null identifiers and negative counters.
     */
    public PlayerMatchStatsSnapshot {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(team, "team");
        Objects.requireNonNull(role, "role");
        requireNonNegative(goals, "goals");
        requireNonNegative(assists, "assists");
        requireNonNegative(saves, "saves");
        requireNonNegative(touches, "touches");
    }

    private static void requireNonNegative(int value, String name) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " must not be negative");
        }
    }
}
