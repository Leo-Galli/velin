package io.github.leogalli.velin.api.stats;

import java.util.Optional;
import java.util.UUID;

/**
 * Public career stats, ELO, and leaderboard access.
 *
 * <p>Returned values are cached snapshots. Implementations must not block a
 * region thread on SQL.
 */
public interface StatsService {

    /**
     * Looks up career statistics for a player.
     *
     * @param playerId player UUID
     * @return the snapshot, or empty if the player has no stored stats
     */
    Optional<PlayerStatsSnapshot> stats(UUID playerId);

    /**
     * Looks up the ELO snapshot for a player.
     *
     * @param playerId player UUID
     * @return the snapshot, or empty if the player has no stored rating
     */
    Optional<EloSnapshot> elo(UUID playerId);

    /**
     * Returns one leaderboard page.
     *
     * @param metric ranked metric
     * @param pageIndex zero-based page index
     * @param pageSize page size, at least {@code 1}
     * @return the page
     */
    LeaderboardPage leaderboard(LeaderboardMetric metric, int pageIndex, int pageSize);
}
