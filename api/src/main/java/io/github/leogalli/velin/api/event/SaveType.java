package io.github.leogalli.velin.api.event;

/**
 * Goalkeeper action that prevented a goal-bound ball.
 */
public enum SaveType {
    /** Clean catch. */
    CATCH,
    /** Parry away from goal. */
    PARRY,
    /** Dive contact. */
    DIVE
}
