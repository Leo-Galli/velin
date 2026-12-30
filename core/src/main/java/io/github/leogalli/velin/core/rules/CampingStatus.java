package io.github.leogalli.velin.core.rules;

/**
 * Result of an anti-camping update.
 */
public enum CampingStatus {
    /** Player is not camping or below the warning threshold. */
    ACTIVE,
    /** Player has been warned for camping. */
    WARNING,
    /** Camping continued after the warning. */
    INFRINGEMENT
}
