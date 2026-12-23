package io.github.leogalli.velin.api.event;

/**
 * Kind of player contact that applies a ball impulse.
 */
public enum KickType {
    /** Low driven shot. */
    DRIVEN,
    /** Curved finesse shot. */
    FINESSE,
    /** Lofted pass or cross. */
    LOFTED,
    /** Chip or lob. */
    CHIP,
    /** Volley. */
    VOLLEY,
    /** Half-volley. */
    HALF_VOLLEY,
    /** Header. */
    HEADER,
    /** Goalkeeper punt. */
    PUNT,
    /** Throw-in or goalkeeper hand throw. */
    THROW
}
