package io.github.leogalli.velin.api.match;

/**
 * Why a match reached {@link io.github.leogalli.velin.api.event.MatchEndEvent} or the equivalent snapshot.
 */
public enum MatchEndReason {
    /** Regulation or extra time produced a winner. */
    FULL_TIME,
    /** The match ended level and a draw was accepted. */
    DRAW,
    /** A player leave or disconnect caused abandonment. */
    ABANDONED,
    /** An administrator stopped the match. */
    ADMIN_STOP,
    /** The plugin disabled while the match was live. */
    DISABLE
}
