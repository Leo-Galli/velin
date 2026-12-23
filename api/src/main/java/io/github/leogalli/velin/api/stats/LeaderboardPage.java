package io.github.leogalli.velin.api.stats;

import java.util.List;
import java.util.Objects;

/**
 * Immutable leaderboard page.
 *
 * @param metric ranked metric
 * @param pageIndex zero-based page index
 * @param pageSize requested page size
 * @param totalEntries total rows available
 * @param entries unmodifiable rows on this page
 */
public record LeaderboardPage(
        LeaderboardMetric metric,
        int pageIndex,
        int pageSize,
        int totalEntries,
        List<LeaderboardEntry> entries) {

    /**
     * Copies entries and validates paging fields.
     */
    public LeaderboardPage {
        Objects.requireNonNull(metric, "metric");
        if (pageIndex < 0) {
            throw new IllegalArgumentException("pageIndex must not be negative");
        }
        if (pageSize < 1) {
            throw new IllegalArgumentException("pageSize must be at least 1");
        }
        if (totalEntries < 0) {
            throw new IllegalArgumentException("totalEntries must not be negative");
        }
        Objects.requireNonNull(entries, "entries");
        entries = List.copyOf(entries);
        if (entries.size() > pageSize) {
            throw new IllegalArgumentException("entries must not exceed pageSize");
        }
    }
}
