package io.github.leogalli.velin.api.match;

/**
 * Clock period label published with a match snapshot.
 */
public enum MatchPeriod {
    /** No period is active. */
    NONE,
    /** First half. */
    FIRST_HALF,
    /** Second half. */
    SECOND_HALF,
    /** First extra-time period. */
    EXTRA_TIME_FIRST,
    /** Second extra-time period. */
    EXTRA_TIME_SECOND,
    /** Golden-goal period. */
    GOLDEN_GOAL,
    /** Penalty shootout. */
    SHOOTOUT
}
