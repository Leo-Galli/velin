package io.github.leogalli.velin.api.stats;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable career statistics for one player.
 *
 * @param playerId player UUID
 * @param name last known player name
 * @param goals career goals
 * @param assists career assists
 * @param saves career saves
 * @param wins career wins
 * @param losses career losses
 * @param draws career draws
 * @param matches career matches played
 * @param winStreak current win streak
 * @param bestWinStreak best win streak
 * @param fastestGoalKmh fastest recorded goal in kilometres per hour
 * @param longestGoalMetres longest recorded goal in metres
 * @param elo current ELO rating
 */
public record PlayerStatsSnapshot(
        UUID playerId,
        String name,
        int goals,
        int assists,
        int saves,
        int wins,
        int losses,
        int draws,
        int matches,
        int winStreak,
        int bestWinStreak,
        double fastestGoalKmh,
        double longestGoalMetres,
        int elo) {

    /**
     * Rejects blank names, negative counters, and non-finite distances.
     */
    public PlayerStatsSnapshot {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(name, "name");
        if (name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        requireNonNegative(goals, "goals");
        requireNonNegative(assists, "assists");
        requireNonNegative(saves, "saves");
        requireNonNegative(wins, "wins");
        requireNonNegative(losses, "losses");
        requireNonNegative(draws, "draws");
        requireNonNegative(matches, "matches");
        requireNonNegative(winStreak, "winStreak");
        requireNonNegative(bestWinStreak, "bestWinStreak");
        requireNonNegativeFinite(fastestGoalKmh, "fastestGoalKmh");
        requireNonNegativeFinite(longestGoalMetres, "longestGoalMetres");
    }

    private static void requireNonNegative(int value, String name) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " must not be negative");
        }
    }

    private static void requireNonNegativeFinite(double value, String name) {
        if (!Double.isFinite(value) || value < 0.0) {
            throw new IllegalArgumentException(name + " must be a non-negative finite number");
        }
    }
}
