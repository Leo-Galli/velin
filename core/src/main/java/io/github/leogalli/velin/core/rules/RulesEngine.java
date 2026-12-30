package io.github.leogalli.velin.core.rules;

import io.github.leogalli.velin.api.arena.RulesPreset;
import io.github.leogalli.velin.api.match.MatchPhase;
import io.github.leogalli.velin.api.match.MatchPeriod;
import io.github.leogalli.velin.api.match.Score;
import io.github.leogalli.velin.api.match.TeamSide;
import io.github.leogalli.velin.core.arena.Arena;
import io.github.leogalli.velin.core.arena.GoalEnd;
import io.github.leogalli.velin.physics.PlayOutcome;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Association football rules engine for one match.
 *
 * <p>The engine owns side swapping, kickoff order, clock and stoppage state,
 * restart selection, tie-break selection, fouls and cards, and anti-AFK and
 * anti-camping tracking. It never mutates score or lifecycle directly: callers
 * apply the returned decisions after firing public events.
 */
public final class RulesEngine {

    private final Arena arena;
    private final RulesSettings settings;
    private final SideState sides = new SideState();
    private final MatchClock clock;
    private final DisciplineBook discipline = new DisciplineBook();
    private final ActivityMonitor activity = new ActivityMonitor();
    private final CampingMonitor camping = new CampingMonitor();
    private TeamSide firstHalfKickoffTeam = TeamSide.TEAM_A;
    private TeamSide kickoffTeam = TeamSide.TEAM_A;

    /**
     * Creates an engine for an arena.
     *
     * @param arena arena geometry
     * @param settings rules settings
     */
    public RulesEngine(Arena arena, RulesSettings settings) {
        this.arena = Objects.requireNonNull(arena, "arena");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.clock = new MatchClock(settings);
    }

    /**
     * Arena geometry.
     *
     * @return arena
     */
    public Arena arena() {
        return arena;
    }

    /**
     * Active rules settings.
     *
     * @return settings
     */
    public RulesSettings settings() {
        return settings;
    }

    /**
     * Side and end assignments.
     *
     * @return side state
     */
    public SideState sides() {
        return sides;
    }

    /**
     * Match clock.
     *
     * @return clock
     */
    public MatchClock clock() {
        return clock;
    }

    /**
     * Discipline book.
     *
     * @return discipline book
     */
    public DisciplineBook discipline() {
        return discipline;
    }

    /**
     * Anti-AFK monitor.
     *
     * @return activity monitor
     */
    public ActivityMonitor activity() {
        return activity;
    }

    /**
     * Anti-camping monitor.
     *
     * @return camping monitor
     */
    public CampingMonitor camping() {
        return camping;
    }

    /**
     * Team due to kick off next.
     *
     * @return kickoff team
     */
    public TeamSide kickoffTeam() {
        return kickoffTeam;
    }

    /**
     * Team that kicked off the first half.
     *
     * @return first-half kickoff team
     */
    public TeamSide firstHalfKickoffTeam() {
        return firstHalfKickoffTeam;
    }

    /**
     * Prepares the initial kickoff. Team A kicks off the first half.
     *
     * @return kickoff plan
     */
    public RestartPlan startMatch() {
        firstHalfKickoffTeam = TeamSide.TEAM_A;
        kickoffTeam = firstHalfKickoffTeam;
        return RestartPlanner.kickoff(arena, kickoffTeam, settings);
    }

    /**
     * Sets a team to take the next kickoff.
     *
     * @param team team taking the kickoff
     * @return kickoff plan
     */
    public RestartPlan startKickoff(TeamSide team) {
        kickoffTeam = Objects.requireNonNull(team, "team");
        return RestartPlanner.kickoff(arena, kickoffTeam, settings);
    }

    /**
     * Selects a restart for a ball that crossed a boundary.
     *
     * @param outcome physics play outcome
     * @param exitPoint local crossing point
     * @param lastTouchTeam team that last touched the ball
     * @return restart plan, or empty when the outcome is not out of play
     */
    public Optional<RestartPlan> onOutOfPlay(
            PlayOutcome outcome, PitchPoint exitPoint, TeamSide lastTouchTeam) {
        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(exitPoint, "exitPoint");
        Objects.requireNonNull(lastTouchTeam, "lastTouchTeam");
        if (outcome == PlayOutcome.OUT_TOUCHLINE) {
            return Optional.of(RestartPlanner.fromTouchline(arena, lastTouchTeam, exitPoint, settings));
        }
        if (outcome == PlayOutcome.OUT_GOAL_LINE) {
            GoalEnd end = exitPoint.z() < 0.0 ? GoalEnd.NEGATIVE_Z : GoalEnd.POSITIVE_Z;
            TeamSide defending = sides.defendingTeamAt(end);
            return Optional.of(
                    RestartPlanner.fromGoalLine(arena, end, lastTouchTeam, exitPoint, defending, settings));
        }
        return Optional.empty();
    }

    /**
     * Evaluates a goal-line crossing. A goal is awarded only when the caller
     * confirms the whole ball crossed the line between the posts under the bar,
     * as produced by the physics goal-line detector.
     *
     * @param crossedEnd goal end crossed
     * @param lastTouchTeam team that last touched the ball
     * @param wholeBallCrossed whole-ball goal-line detector result
     * @return goal outcome
     */
    public GoalOutcome evaluateGoal(GoalEnd crossedEnd, TeamSide lastTouchTeam, boolean wholeBallCrossed) {
        Objects.requireNonNull(crossedEnd, "crossedEnd");
        Objects.requireNonNull(lastTouchTeam, "lastTouchTeam");
        if (!wholeBallCrossed) {
            return GoalOutcome.notAwarded();
        }
        TeamSide scoring = sides.attackingTeamAt(crossedEnd);
        TeamSide conceding = sides.defendingTeamAt(crossedEnd);
        boolean ownGoal = lastTouchTeam != scoring;
        kickoffTeam = conceding;
        boolean golden = clock.period() == MatchPeriod.GOLDEN_GOAL;
        return GoalOutcome.awarded(scoring, conceding, ownGoal, golden);
    }

    /**
     * Applies halftime: swaps ends when configured, starts the second-half
     * clock, and gives kickoff to the team that did not kick off the first half.
     *
     * @return second-half kickoff plan
     */
    public RestartPlan halftime() {
        if (clock.period() != MatchPeriod.FIRST_HALF) {
            throw new IllegalStateException("Halftime is only available in the first half");
        }
        if (settings.halftimeSwap()) {
            sides.swapEnds();
        }
        clock.startSecondHalf();
        kickoffTeam = RestartPlanner.opposite(firstHalfKickoffTeam);
        return RestartPlanner.kickoff(arena, kickoffTeam, settings);
    }

    /**
     * Starts extra time and returns the kickoff plan.
     *
     * @param kickoffBy team taking the first extra-time kickoff
     * @return kickoff plan
     */
    public RestartPlan startExtraTime(TeamSide kickoffBy) {
        clock.startExtraTime();
        kickoffTeam = Objects.requireNonNull(kickoffBy, "kickoffBy");
        return RestartPlanner.kickoff(arena, kickoffTeam, settings);
    }

    /**
     * Starts golden goal and returns the kickoff plan.
     *
     * @param kickoffBy team taking the golden-goal kickoff
     * @return kickoff plan
     */
    public RestartPlan startGoldenGoal(TeamSide kickoffBy) {
        clock.startGoldenGoal();
        kickoffTeam = Objects.requireNonNull(kickoffBy, "kickoffBy");
        return RestartPlanner.kickoff(arena, kickoffTeam, settings);
    }

    /**
     * Starts the shootout clock period.
     */
    public void startShootout() {
        clock.startShootout();
    }

    /**
     * Selects the next lifecycle phase after the current timed period ends.
     *
     * @param score current score
     * @return next phase
     */
    public MatchPhase nextPhaseAfterPeriod(Score score) {
        Objects.requireNonNull(score, "score");
        boolean drawn = score.teamA() == score.teamB();
        if (!drawn) {
            return MatchPhase.POST_MATCH;
        }
        return switch (clock.period()) {
            case FIRST_HALF, SECOND_HALF -> {
                if (settings.extraTimeEnabled()) {
                    yield MatchPhase.EXTRA_TIME;
                }
                if (settings.goldenGoalEnabled()) {
                    yield MatchPhase.GOLDEN_GOAL;
                }
                if (settings.shootoutEnabled()) {
                    yield MatchPhase.SHOOTOUT;
                }
                yield MatchPhase.POST_MATCH;
            }
            case EXTRA_TIME_FIRST, EXTRA_TIME_SECOND, GOLDEN_GOAL -> {
                if (settings.goldenGoalEnabled()) {
                    yield MatchPhase.GOLDEN_GOAL;
                }
                if (settings.shootoutEnabled()) {
                    yield MatchPhase.SHOOTOUT;
                }
                yield MatchPhase.POST_MATCH;
            }
            default -> MatchPhase.POST_MATCH;
        };
    }

    /**
     * Creates a penalty shootout for the eligible kickers in roster order.
     *
     * @param teamAOrder Team A eligible kickers
     * @param teamBOrder Team B eligible kickers
     * @return shootout state
     */
    public PenaltyShootout shootout(List<UUID> teamAOrder, List<UUID> teamBOrder) {
        startShootout();
        return new PenaltyShootout(teamAOrder, teamBOrder);
    }

    /**
     * Evaluates a tackle against the active foul and card settings.
     *
     * @param input tackle facts
     * @param foulerId fouling player
     * @return foul outcome
     */
    public FoulOutcome evaluateFoul(FoulInput input, UUID foulerId) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(foulerId, "foulerId");
        if (!settings.foulsEnabled()) {
            return FoulOutcome.none();
        }
        boolean excessiveImpulse = input.tackleImpulse() > FoulInput.EXCESSIVE_IMPULSE_METRES_PER_SECOND;
        boolean foul = input.seriousFoulPlay()
                || (input.slidingTackle()
                        && (input.contactedOpponentBeforeBall() || input.fromBehind() || excessiveImpulse));
        if (!foul) {
            return FoulOutcome.none();
        }
        CardDecision card = discipline.recordFoul(
                foulerId, input.reckless(), input.seriousFoulPlay(), settings.cardsEnabled());
        RestartType restart = input.insideFoulerOwnPenaltyArea()
                ? RestartType.PENALTY_KICK
                : RestartType.DIRECT_FREE_KICK;
        return new FoulOutcome(true, restart, card);
    }

    /**
     * Updates anti-AFK state and returns the status for one second.
     *
     * @param playerId player id
     * @param x world X in metres
     * @param y world Y in metres
     * @param z world Z in metres
     * @param yaw look yaw in degrees
     * @param pitch look pitch in degrees
     * @param phase current match phase
     * @return activity status
     */
    public ActivityStatus evaluateActivity(
            UUID playerId, double x, double y, double z, double yaw, double pitch, MatchPhase phase) {
        return activity.tick(playerId, x, y, z, yaw, pitch, phase == MatchPhase.IN_PLAY);
    }

    /**
     * Updates anti-camping state and awards an indirect free kick to the
     * opponents in Official Rules after continued camping.
     *
     * @param playerId camping player
     * @param goalkeeper {@code true} when the player is the goalkeeper
     * @param inOwnGoalAreaWithBall {@code true} when camping with the ball in the own goal area
     * @param playerLocal local player position for the indirect free kick spot
     * @param playerTeam side of the camping player
     * @return camping decision
     */
    public CampingDecision evaluateCamping(
            UUID playerId,
            boolean goalkeeper,
            boolean inOwnGoalAreaWithBall,
            PitchPoint playerLocal,
            TeamSide playerTeam) {
        Objects.requireNonNull(playerLocal, "playerLocal");
        Objects.requireNonNull(playerTeam, "playerTeam");
        CampingStatus status = camping.tick(playerId, goalkeeper, inOwnGoalAreaWithBall);
        if (status == CampingStatus.INFRINGEMENT && settings.preset() == RulesPreset.OFFICIAL) {
            RestartPlan plan = RestartPlanner.freeKick(
                    arena, playerLocal, RestartPlanner.opposite(playerTeam), settings, true);
            return new CampingDecision(status, Optional.of(plan));
        }
        return new CampingDecision(status, Optional.empty());
    }
}
