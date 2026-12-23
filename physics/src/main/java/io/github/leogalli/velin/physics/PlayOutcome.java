package io.github.leogalli.velin.physics;

/**
 * Play result produced by goal-line and boundary tests during a tick.
 */
public enum PlayOutcome {
    /** Ball remains in play. A ball sitting on the line is still in play. */
    IN_PLAY,
    /** The whole ball crossed the goal line inside the mouth and under the bar. */
    GOAL,
    /** The whole ball crossed a touchline. */
    OUT_TOUCHLINE,
    /** The whole ball crossed a goal line outside the mouth. */
    OUT_GOAL_LINE
}
