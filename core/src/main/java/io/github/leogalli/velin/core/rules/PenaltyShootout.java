package io.github.leogalli.velin.core.rules;

import io.github.leogalli.velin.api.match.TeamSide;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Penalty shootout state: five kicks each in alternating order, then sudden
 * death until one team leads after both have taken the same number of kicks.
 */
public final class PenaltyShootout {

    /** Number of kicks per team in the initial shootout round. */
    public static final int REGULATION_KICKS_PER_TEAM = 5;

    private final List<UUID> teamAOrder;
    private final List<UUID> teamBOrder;
    private final Map<TeamSide, Integer> kicksTaken = new EnumMap<>(TeamSide.class);
    private final Map<TeamSide, Integer> goals = new EnumMap<>(TeamSide.class);

    /**
     * Creates a shootout with eligible kickers in roster order for each team.
     *
     * @param teamAOrder Team A kickers in order
     * @param teamBOrder Team B kickers in order
     */
    public PenaltyShootout(List<UUID> teamAOrder, List<UUID> teamBOrder) {
        this.teamAOrder = List.copyOf(Objects.requireNonNull(teamAOrder, "teamAOrder"));
        this.teamBOrder = List.copyOf(Objects.requireNonNull(teamBOrder, "teamBOrder"));
        if (this.teamAOrder.isEmpty() || this.teamBOrder.isEmpty()) {
            throw new IllegalArgumentException("Each team needs at least one eligible kicker");
        }
        kicksTaken.put(TeamSide.TEAM_A, 0);
        kicksTaken.put(TeamSide.TEAM_B, 0);
        goals.put(TeamSide.TEAM_A, 0);
        goals.put(TeamSide.TEAM_B, 0);
    }

    /**
     * Kicks taken by one team.
     *
     * @param side team side
     * @return kick count
     */
    public int kicksTaken(TeamSide side) {
        return kicksTaken.get(Objects.requireNonNull(side, "side"));
    }

    /**
     * Goals scored in the shootout by one team.
     *
     * @param side team side
     * @return goal count
     */
    public int goals(TeamSide side) {
        return goals.get(Objects.requireNonNull(side, "side"));
    }

    /**
     * Reports whether the shootout has entered sudden death.
     *
     * @return {@code true} after both teams took five kicks with a tie
     */
    public boolean suddenDeath() {
        return kicksTaken(TeamSide.TEAM_A) >= REGULATION_KICKS_PER_TEAM
                && kicksTaken(TeamSide.TEAM_B) >= REGULATION_KICKS_PER_TEAM
                && winner().isEmpty();
    }

    /**
     * Next team due to kick. Teams alternate starting with Team A.
     *
     * @return next side
     */
    public TeamSide nextSide() {
        return kicksTaken(TeamSide.TEAM_A) <= kicksTaken(TeamSide.TEAM_B) ? TeamSide.TEAM_A : TeamSide.TEAM_B;
    }

    /**
     * Next scheduled kick. Empty once a winner is decided.
     *
     * @return next kick, or empty
     */
    public Optional<ShootoutKick> nextKicker() {
        if (winner().isPresent()) {
            return Optional.empty();
        }
        TeamSide side = nextSide();
        List<UUID> order = side == TeamSide.TEAM_A ? teamAOrder : teamBOrder;
        int index = kicksTaken(side) % order.size();
        int number = kicksTaken(TeamSide.TEAM_A) + kicksTaken(TeamSide.TEAM_B) + 1;
        return Optional.of(new ShootoutKick(number, side, order.get(index)));
    }

    /**
     * Records the next kick result.
     *
     * @param side team taking the kick; must match {@link #nextSide()}
     * @param scored {@code true} when the kick scores
     */
    public void record(TeamSide side, boolean scored) {
        Objects.requireNonNull(side, "side");
        if (winner().isPresent()) {
            throw new IllegalStateException("The shootout is already decided");
        }
        if (side != nextSide()) {
            throw new IllegalArgumentException("Kick order requires " + nextSide() + " to kick next");
        }
        kicksTaken.merge(side, 1, Integer::sum);
        if (scored) {
            goals.merge(side, 1, Integer::sum);
        }
    }

    /**
     * Shootout winner once mathematically decided.
     *
     * @return winning side, or empty while undecided
     */
    public Optional<TeamSide> winner() {
        int takenA = kicksTaken(TeamSide.TEAM_A);
        int takenB = kicksTaken(TeamSide.TEAM_B);
        int goalsA = goals(TeamSide.TEAM_A);
        int goalsB = goals(TeamSide.TEAM_B);
        if (takenA >= REGULATION_KICKS_PER_TEAM && takenB >= REGULATION_KICKS_PER_TEAM) {
            if (takenA == takenB && goalsA != goalsB) {
                return Optional.of(goalsA > goalsB ? TeamSide.TEAM_A : TeamSide.TEAM_B);
            }
            return Optional.empty();
        }
        int remainingA = Math.max(0, REGULATION_KICKS_PER_TEAM - takenA);
        int remainingB = Math.max(0, REGULATION_KICKS_PER_TEAM - takenB);
        if (goalsA > goalsB + remainingB) {
            return Optional.of(TeamSide.TEAM_A);
        }
        if (goalsB > goalsA + remainingA) {
            return Optional.of(TeamSide.TEAM_B);
        }
        return Optional.empty();
    }

    /**
     * One scheduled shootout kick.
     *
     * @param kickNumber one-based overall kick number
     * @param side kicking team
     * @param playerId eligible kicker
     */
    public record ShootoutKick(int kickNumber, TeamSide side, UUID playerId) {

        /**
         * Validates fields.
         */
        public ShootoutKick {
            if (kickNumber <= 0) {
                throw new IllegalArgumentException("kickNumber must be positive");
            }
            Objects.requireNonNull(side, "side");
            Objects.requireNonNull(playerId, "playerId");
        }
    }
}
