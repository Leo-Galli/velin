package io.github.leogalli.velin.core.rules;

import io.github.leogalli.velin.api.match.TeamSide;
import java.util.Objects;
import java.util.Optional;

/**
 * Goal award decision produced by the rules engine.
 *
 * @param awarded {@code true} when the goal counts
 * @param scoringTeam team credited with the goal, empty when not awarded
 * @param concedingTeam team that concedes and kicks off next, empty when not awarded
 * @param kickoffTeam team due to take the next kickoff, empty when not awarded
 * @param ownGoal {@code true} when the last touch before the goal was by the conceding team
 * @param goldenGoalWinner {@code true} when the goal wins a golden-goal period
 */
public record GoalOutcome(
        boolean awarded,
        Optional<TeamSide> scoringTeam,
        Optional<TeamSide> concedingTeam,
        Optional<TeamSide> kickoffTeam,
        boolean ownGoal,
        boolean goldenGoalWinner) {

    /**
     * Validates fields.
     */
    public GoalOutcome {
        Objects.requireNonNull(scoringTeam, "scoringTeam");
        Objects.requireNonNull(concedingTeam, "concedingTeam");
        Objects.requireNonNull(kickoffTeam, "kickoffTeam");
        if (!awarded && (scoringTeam.isPresent() || concedingTeam.isPresent() || kickoffTeam.isPresent())) {
            throw new IllegalArgumentException("A non-awarded goal cannot name teams");
        }
    }

    /**
     * Goal not awarded because the whole ball did not cross the line.
     *
     * @return not-awarded outcome
     */
    public static GoalOutcome notAwarded() {
        return new GoalOutcome(false, Optional.empty(), Optional.empty(), Optional.empty(), false, false);
    }

    /**
     * Awarded goal outcome.
     *
     * @param scoringTeam scoring team
     * @param concedingTeam conceding team
     * @param ownGoal own-goal flag
     * @param goldenGoalWinner golden-goal winner flag
     * @return awarded outcome
     */
    public static GoalOutcome awarded(
            TeamSide scoringTeam, TeamSide concedingTeam, boolean ownGoal, boolean goldenGoalWinner) {
        return new GoalOutcome(
                true,
                Optional.of(scoringTeam),
                Optional.of(concedingTeam),
                Optional.of(concedingTeam),
                ownGoal,
                goldenGoalWinner);
    }
}
