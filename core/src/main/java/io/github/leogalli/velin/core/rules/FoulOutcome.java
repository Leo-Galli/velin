package io.github.leogalli.velin.core.rules;

/**
 * Outcome of a foul evaluation.
 *
 * @param foul {@code true} when a foul was awarded
 * @param restartType restart awarded for the foul, or {@code null} when no foul
 * @param card card decision, {@link CardDecision#NONE} when no card is shown
 */
public record FoulOutcome(boolean foul, RestartType restartType, CardDecision card) {

    /**
     * Validates the outcome.
     */
    public FoulOutcome {
        if (foul && restartType == null) {
            throw new IllegalArgumentException("A foul requires a restart type");
        }
        if (!foul && restartType != null) {
            throw new IllegalArgumentException("A non-foul cannot award a restart");
        }
        if (card == null) {
            throw new IllegalArgumentException("card must not be null");
        }
    }

    /**
     * No foul outcome.
     *
     * @return no-foul outcome
     */
    public static FoulOutcome none() {
        return new FoulOutcome(false, null, CardDecision.NONE);
    }
}
