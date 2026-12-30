package io.github.leogalli.velin.core.rules;

import io.github.leogalli.velin.api.match.TeamSide;
import io.github.leogalli.velin.core.arena.GoalEnd;
import java.util.Objects;

/**
 * Tracks which goal each team defends and whether halftime swapped ends.
 *
 * <p>In the first half Team A defends the negative-Z goal and Team B defends the
 * positive-Z goal. Halftime swaps both mappings.
 */
public final class SideState {

    private boolean swapped;

    /**
     * Creates first-half end assignments.
     */
    public SideState() {
    }

    /**
     * Goal end defended by a team.
     *
     * @param side team side
     * @return defended goal end
     */
    public GoalEnd defendingEnd(TeamSide side) {
        Objects.requireNonNull(side, "side");
        if (!swapped) {
            return side == TeamSide.TEAM_A ? GoalEnd.NEGATIVE_Z : GoalEnd.POSITIVE_Z;
        }
        return side == TeamSide.TEAM_A ? GoalEnd.POSITIVE_Z : GoalEnd.NEGATIVE_Z;
    }

    /**
     * Goal end attacked by a team.
     *
     * @param side team side
     * @return attacked goal end
     */
    public GoalEnd attackingEnd(TeamSide side) {
        return defendingEnd(RestartPlanner.opposite(side));
    }

    /**
     * Team defending a goal end.
     *
     * @param end goal end
     * @return defending team
     */
    public TeamSide defendingTeamAt(GoalEnd end) {
        Objects.requireNonNull(end, "end");
        return defendingEnd(TeamSide.TEAM_A) == end ? TeamSide.TEAM_A : TeamSide.TEAM_B;
    }

    /**
     * Team attacking a goal end.
     *
     * @param end goal end
     * @return attacking team
     */
    public TeamSide attackingTeamAt(GoalEnd end) {
        return RestartPlanner.opposite(defendingTeamAt(end));
    }

    /**
     * Reports whether ends have been swapped.
     *
     * @return {@code true} after a halftime swap
     */
    public boolean swapped() {
        return swapped;
    }

    /**
     * Swaps defending ends.
     */
    public void swapEnds() {
        swapped = !swapped;
    }
}
