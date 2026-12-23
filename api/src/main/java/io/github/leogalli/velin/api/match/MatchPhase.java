package io.github.leogalli.velin.api.match;

/**
 * Logical match lifecycle phase published to API consumers.
 */
public enum MatchPhase {
    /** Arena is disabled. */
    DISABLED,
    /** Arena is enabled and empty. */
    IDLE,
    /** Players are gathering. */
    WAITING,
    /** Format is filled and the countdown is running. */
    COUNTDOWN,
    /** Kickoff is being taken. */
    KICKOFF,
    /** Ball is in play. */
    IN_PLAY,
    /** Play is stopped for a restart. */
    RESTART,
    /** A legal goal is being celebrated. */
    GOAL_PAUSE,
    /** Halftime interval. */
    HALFTIME,
    /** Regulation has expired. */
    FULLTIME,
    /** Extra time is in progress. */
    EXTRA_TIME,
    /** Extra time has expired. */
    FULLTIME_ET,
    /** Sudden-death extra period. */
    GOLDEN_GOAL,
    /** Penalty shootout. */
    SHOOTOUT,
    /** Match has ended and results are showing. */
    POST_MATCH
}
