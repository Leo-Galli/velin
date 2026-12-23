package io.github.leogalli.velin.api.match;

/**
 * Immutable match score.
 *
 * @param teamA Team A goals
 * @param teamB Team B goals
 */
public record Score(int teamA, int teamB) {

    /** Nil-nil score. */
    public static final Score ZERO = new Score(0, 0);

    /**
     * Rejects negative goal counts.
     */
    public Score {
        if (teamA < 0 || teamB < 0) {
            throw new IllegalArgumentException("Score values must not be negative");
        }
    }

    /**
     * Goals scored by one side.
     *
     * @param side team side
     * @return that side's goals
     */
    public int goals(TeamSide side) {
        return side == TeamSide.TEAM_A ? teamA : teamB;
    }
}
