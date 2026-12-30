package io.github.leogalli.velin.core.rules;

/**
 * Result of an anti-AFK activity update.
 */
public enum ActivityStatus {
    /** Player is active or below the warning threshold. */
    ACTIVE,
    /** Player has reached the warning threshold. */
    WARNING,
    /** Player has reached the spectator transfer threshold. */
    TIMEOUT
}
