package io.github.leogalli.velin.core.arena;

/**
 * Pitch end identified by the local Z sign of the defended goal line.
 */
public enum GoalEnd {
    /** Team A first-half goal, local negative Z. */
    NEGATIVE_Z,
    /** Team B first-half goal, local positive Z. */
    POSITIVE_Z
}
