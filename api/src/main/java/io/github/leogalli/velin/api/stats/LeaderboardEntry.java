package io.github.leogalli.velin.api.stats;

import java.util.Objects;
import java.util.UUID;

/**
 * One row on a leaderboard page.
 *
 * @param rank one-based rank
 * @param playerId player UUID
 * @param name last known player name
 * @param value metric value
 */
public record LeaderboardEntry(int rank, UUID playerId, String name, double value) {

    /**
     * Rejects invalid rank, blank name, and non-finite values.
     */
    public LeaderboardEntry {
        if (rank < 1) {
            throw new IllegalArgumentException("rank must be at least 1");
        }
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(name, "name");
        if (name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("value must be finite");
        }
    }
}
