package io.github.leogalli.velin.core.rules;

/**
 * Input facts for a tackle foul evaluation.
 *
 * @param slidingTackle {@code true} for a sliding tackle
 * @param contactedOpponentBeforeBall {@code true} when the tackler touched the opponent first
 * @param fromBehind {@code true} when the tackle came from behind
 * @param tackleImpulse knock velocity applied to the opponent in metres per second
 * @param reckless {@code true} when the tackle was reckless
 * @param seriousFoulPlay {@code true} for serious foul play
 * @param insideFoulerOwnPenaltyArea {@code true} when the fouler defended their own penalty area
 */
public record FoulInput(
        boolean slidingTackle,
        boolean contactedOpponentBeforeBall,
        boolean fromBehind,
        double tackleImpulse,
        boolean reckless,
        boolean seriousFoulPlay,
        boolean insideFoulerOwnPenaltyArea) {

    /** Impulse above which a tackle is excessive, in metres per second. */
    public static final double EXCESSIVE_IMPULSE_METRES_PER_SECOND = 9.0;

    /**
     * Rejects non-finite or negative impulse values.
     */
    public FoulInput {
        if (!Double.isFinite(tackleImpulse) || tackleImpulse < 0.0) {
            throw new IllegalArgumentException("tackleImpulse must be finite and not negative");
        }
    }
}
