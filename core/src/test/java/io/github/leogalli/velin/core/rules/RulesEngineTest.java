package io.github.leogalli.velin.core.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.leogalli.velin.api.arena.RulesPreset;
import io.github.leogalli.velin.api.match.MatchPhase;
import io.github.leogalli.velin.api.match.MatchPeriod;
import io.github.leogalli.velin.api.match.Score;
import io.github.leogalli.velin.api.match.TeamSide;
import io.github.leogalli.velin.core.arena.Arena;
import io.github.leogalli.velin.core.arena.ArenaFixtures;
import io.github.leogalli.velin.core.arena.GoalEnd;
import io.github.leogalli.velin.core.control.ArenaPhysicsMesh;
import io.github.leogalli.velin.physics.ArenaCollisionMesh;
import io.github.leogalli.velin.physics.GoalLineDetector;
import io.github.leogalli.velin.physics.PhysicsConstants;
import io.github.leogalli.velin.physics.PlayOutcome;
import io.github.leogalli.velin.physics.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RulesEngineTest {

    private static final Arena ARENA = ArenaFixtures.ifab();
    private static final double HALF_LENGTH = 52.5;
    private static final double HALF_WIDTH = 34.0;

    @Test
    void touchlineAwardsThrowInToOpponentsAtExitPoint() {
        RulesEngine official = new RulesEngine(ARENA, RulesSettings.official());
        RestartPlan plan = official
                .onOutOfPlay(PlayOutcome.OUT_TOUCHLINE, new PitchPoint(HALF_WIDTH + 0.2, 0.2, 12.0), TeamSide.TEAM_A)
                .orElseThrow();
        assertEquals(RestartType.THROW_IN, plan.type());
        assertEquals(TeamSide.TEAM_B, plan.takingTeam());
        assertEquals(HALF_WIDTH, plan.spot().x(), 1.0e-9);
        assertEquals(RestartPlanner.THROW_IN_HEIGHT_METRES, plan.spot().y(), 1.0e-9);
        assertEquals(12.0, plan.spot().z(), 1.0e-9);
        assertEquals(RulesSettings.OFFICIAL_PUSH_DISTANCE_METRES, plan.opponentPushDistanceMetres(), 1.0e-9);

        RestartPlan arcade = new RulesEngine(ARENA, RulesSettings.arcade())
                .onOutOfPlay(PlayOutcome.OUT_TOUCHLINE, new PitchPoint(-HALF_WIDTH - 0.2, 0.2, -95.0), TeamSide.TEAM_B)
                .orElseThrow();
        assertEquals(TeamSide.TEAM_A, arcade.takingTeam());
        assertEquals(-HALF_WIDTH, arcade.spot().x(), 1.0e-9);
        assertEquals(-HALF_LENGTH, arcade.spot().z(), 1.0e-9);
        assertEquals(RulesSettings.ARCADE_PUSH_DISTANCE_METRES, arcade.opponentPushDistanceMetres(), 1.0e-9);
    }

    @Test
    void goalLineSelectsCornerOrGoalKickFromLastTouch() {
        RulesEngine engine = new RulesEngine(ARENA, RulesSettings.official());
        PitchPoint exit = new PitchPoint(-33.0, 0.2, -HALF_LENGTH - 0.3);

        RestartPlan corner = engine.onOutOfPlay(PlayOutcome.OUT_GOAL_LINE, exit, TeamSide.TEAM_A).orElseThrow();
        assertEquals(RestartType.CORNER_KICK, corner.type());
        assertEquals(TeamSide.TEAM_B, corner.takingTeam());
        assertEquals(-HALF_WIDTH, corner.spot().x(), 1.0e-6);
        assertEquals(PhysicsConstants.RADIUS_M, corner.spot().y(), 1.0e-9);
        assertEquals(-HALF_LENGTH, corner.spot().z(), 1.0e-6);

        RestartPlan goalKick = engine.onOutOfPlay(
                        PlayOutcome.OUT_GOAL_LINE, new PitchPoint(2.0, 0.2, -HALF_LENGTH - 0.3), TeamSide.TEAM_B)
                .orElseThrow();
        assertEquals(RestartType.GOAL_KICK, goalKick.type());
        assertEquals(TeamSide.TEAM_A, goalKick.takingTeam());
        assertEquals(2.0, goalKick.spot().x(), 1.0e-9);
        assertEquals(-HALF_LENGTH + RestartPlanner.GOAL_KICK_INSET_METRES, goalKick.spot().z(), 1.0e-9);

        RestartPlan wideGoalKick = engine.onOutOfPlay(
                        PlayOutcome.OUT_GOAL_LINE, new PitchPoint(15.0, 0.2, -HALF_LENGTH - 0.3), TeamSide.TEAM_B)
                .orElseThrow();
        assertEquals(9.16, wideGoalKick.spot().x(), 1.0e-6);
        assertEquals(-HALF_LENGTH + RestartPlanner.GOAL_KICK_INSET_METRES, wideGoalKick.spot().z(), 1.0e-9);
        assertTrue(engine.onOutOfPlay(PlayOutcome.GOAL, exit, TeamSide.TEAM_A).isEmpty());
        assertTrue(engine.onOutOfPlay(PlayOutcome.IN_PLAY, exit, TeamSide.TEAM_A).isEmpty());
    }

    @Test
    void kickoffAndPenaltyUseStoredMarks() {
        RulesEngine engine = new RulesEngine(ARENA, RulesSettings.official());
        RestartPlan kickoff = engine.startMatch();
        assertEquals(RestartType.KICKOFF, kickoff.type());
        assertEquals(TeamSide.TEAM_A, kickoff.takingTeam());
        assertEquals(0.0, kickoff.spot().x(), 1.0e-9);
        assertEquals(PhysicsConstants.RADIUS_M, kickoff.spot().y(), 1.0e-9);
        assertEquals(0.0, kickoff.spot().z(), 1.0e-9);
        assertEquals(RefereeCue.KICKOFF, kickoff.cue());

        RestartPlan penalty = RestartPlanner.penalty(ARENA, GoalEnd.NEGATIVE_Z, TeamSide.TEAM_B, RulesSettings.official());
        assertEquals(RestartType.PENALTY_KICK, penalty.type());
        assertEquals(0.0, penalty.spot().x(), 1.0e-9);
        assertEquals(-41.5, penalty.spot().z(), 1.0e-9);
    }

    @Test
    void opponentsInsideRestartDistanceArePushedBack() {
        PitchPoint ball = new PitchPoint(0.0, PhysicsConstants.RADIUS_M, 0.0);
        List<PitchPoint> adjusted = RestartPlanner.pushBack(
                ball,
                List.of(new PitchPoint(1.0, 0.0, 0.0), new PitchPoint(0.0, 0.0, 12.0), new PitchPoint(0.0, 0.0, 0.0)),
                RulesSettings.OFFICIAL_PUSH_DISTANCE_METRES);
        assertEquals(RulesSettings.OFFICIAL_PUSH_DISTANCE_METRES, adjusted.get(0).x(), 1.0e-9);
        assertEquals(0.0, adjusted.get(0).z(), 1.0e-9);
        assertEquals(new PitchPoint(0.0, 0.0, 12.0), adjusted.get(1));
        assertEquals(RulesSettings.OFFICIAL_PUSH_DISTANCE_METRES, adjusted.get(2).z(), 1.0e-9);
    }

    @Test
    void halftimeSwapsEndsAndChangesKickoffTeam() {
        RulesEngine engine = new RulesEngine(ARENA, RulesSettings.official());
        engine.startMatch();
        assertEquals(GoalEnd.NEGATIVE_Z, engine.sides().defendingEnd(TeamSide.TEAM_A));
        assertEquals(GoalEnd.POSITIVE_Z, engine.sides().defendingEnd(TeamSide.TEAM_B));

        RestartPlan secondHalf = engine.halftime();
        assertTrue(engine.sides().swapped());
        assertEquals(GoalEnd.POSITIVE_Z, engine.sides().defendingEnd(TeamSide.TEAM_A));
        assertEquals(GoalEnd.NEGATIVE_Z, engine.sides().defendingEnd(TeamSide.TEAM_B));
        assertEquals(TeamSide.TEAM_B, secondHalf.takingTeam());
        assertEquals(TeamSide.TEAM_B, engine.kickoffTeam());
        assertEquals(MatchPeriod.SECOND_HALF, engine.clock().period());
        assertThrows(IllegalStateException.class, engine::halftime);

        RulesEngine noSwap = new RulesEngine(
                ARENA, new RulesSettings(
                        RulesPreset.OFFICIAL, 480, false, 60, false, 120, false, true, true, true, 0, 9.15, false));
        noSwap.startMatch();
        noSwap.halftime();
        assertFalse(noSwap.sides().swapped());
        assertEquals(GoalEnd.NEGATIVE_Z, noSwap.sides().defendingEnd(TeamSide.TEAM_A));
    }

    @Test
    void shootoutFollowsAlternatingOrderAndSuddenDeath() {
        List<UUID> teamA = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        List<UUID> teamB = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        RulesEngine engine = new RulesEngine(ARENA, RulesSettings.official());
        PenaltyShootout shootout = engine.shootout(teamA, teamB);
        assertEquals(MatchPeriod.SHOOTOUT, engine.clock().period());

        for (int index = 0; index < 6; index++) {
            PenaltyShootout.ShootoutKick kick = shootout.nextKicker().orElseThrow();
            TeamSide expectedSide = index % 2 == 0 ? TeamSide.TEAM_A : TeamSide.TEAM_B;
            assertEquals(expectedSide, kick.side());
            List<UUID> order = expectedSide == TeamSide.TEAM_A ? teamA : teamB;
            assertEquals(order.get(index / 2), kick.playerId());
            assertEquals(index + 1, kick.kickNumber());
            shootout.record(expectedSide, false);
        }
        assertEquals(3, shootout.kicksTaken(TeamSide.TEAM_A));
        assertEquals(3, shootout.kicksTaken(TeamSide.TEAM_B));
        assertEquals(teamA.getFirst(), shootout.nextKicker().orElseThrow().playerId());

        // Team A scores three, Team B misses three: decided early at 3-0 with two kicks left.
        PenaltyShootout early = new PenaltyShootout(teamA, teamB);
        for (int index = 0; index < 3; index++) {
            early.record(TeamSide.TEAM_A, true);
            early.record(TeamSide.TEAM_B, false);
        }
        assertEquals(Optional.of(TeamSide.TEAM_A), early.winner());
        assertTrue(early.nextKicker().isEmpty());
        assertThrows(IllegalStateException.class, () -> early.record(TeamSide.TEAM_A, true));

        PenaltyShootout sudden = new PenaltyShootout(teamA, teamB);
        for (int index = 0; index < 5; index++) {
            sudden.record(TeamSide.TEAM_A, index < 3);
            sudden.record(TeamSide.TEAM_B, index < 3);
        }
        assertTrue(sudden.winner().isEmpty());
        assertTrue(sudden.suddenDeath());
        assertEquals(TeamSide.TEAM_A, sudden.nextSide());
        sudden.record(TeamSide.TEAM_A, true);
        assertTrue(sudden.winner().isEmpty());
        sudden.record(TeamSide.TEAM_B, false);
        assertEquals(Optional.of(TeamSide.TEAM_A), sudden.winner());
    }

    @Test
    void clockAccumulatesStoppageAndTieBreaksFollowConfiguration() {
        RulesSettings official = RulesSettings.official().withStoppageCapSeconds(10).withExtraTime(true)
                .withGoldenGoal(true);
        RulesEngine engine = new RulesEngine(ARENA, official);
        for (int second = 0; second < official.halfSeconds() + 5; second++) {
            engine.clock().tickInPlay();
        }
        assertEquals(0, engine.clock().stoppageSeconds());
        // Without added stoppage the half expires at the regulation length.
        assertTrue(engine.clock().isPeriodExpired());
        for (int second = 0; second < 25; second++) {
            engine.clock().addStoppageDelay();
        }
        assertEquals(10, engine.clock().stoppageSeconds());
        assertFalse(engine.clock().isPeriodExpired());
        for (int second = 0; second < 5; second++) {
            engine.clock().tickInPlay();
        }
        assertTrue(engine.clock().isPeriodExpired());
        assertEquals(TeamSide.TEAM_B, engine.halftime().takingTeam());
        assertEquals("2H", engine.clock().label());

        RulesEngine drawn = new RulesEngine(ARENA, official);
        assertEquals(MatchPhase.POST_MATCH, drawn.nextPhaseAfterPeriod(new Score(2, 1)));
        assertEquals(MatchPhase.EXTRA_TIME, drawn.nextPhaseAfterPeriod(Score.ZERO));
        drawn.startExtraTime(TeamSide.TEAM_A);
        assertEquals(MatchPeriod.EXTRA_TIME_FIRST, drawn.clock().period());
        assertFalse(drawn.clock().isPeriodExpired());
        assertEquals(MatchPhase.GOLDEN_GOAL, drawn.nextPhaseAfterPeriod(Score.ZERO));
        drawn.startGoldenGoal(TeamSide.TEAM_B);
        assertEquals(MatchPeriod.GOLDEN_GOAL, drawn.clock().period());
        assertEquals("GOLDEN", drawn.clock().label());

        RulesEngine shootoutOnly = new RulesEngine(ARENA, RulesSettings.official());
        assertEquals(MatchPhase.SHOOTOUT, shootoutOnly.nextPhaseAfterPeriod(Score.ZERO));
        RulesEngine drawAccepted = new RulesEngine(ARENA, RulesSettings.official().withShootout(false));
        assertEquals(MatchPhase.POST_MATCH, drawAccepted.nextPhaseAfterPeriod(Score.ZERO));
    }

    @Test
    void goalAwardedOnlyWhenWholeBallCrossed() {
        ArenaCollisionMesh mesh = ArenaPhysicsMesh.mesh(ARENA);
        Vec3 previous = new Vec3(0.0, PhysicsConstants.RADIUS_M, -HALF_LENGTH - 0.01);
        Vec3 onLine = new Vec3(0.0, PhysicsConstants.RADIUS_M, -HALF_LENGTH - PhysicsConstants.RADIUS_M);
        Vec3 beyond = new Vec3(0.0, PhysicsConstants.RADIUS_M, -HALF_LENGTH - PhysicsConstants.RADIUS_M - 0.01);
        assertEquals(
                PlayOutcome.IN_PLAY,
                GoalLineDetector.evaluateGoalCrossing(previous, onLine, mesh, io.github.leogalli.velin.physics.GoalEnd.NEGATIVE_Z));
        assertEquals(
                PlayOutcome.GOAL,
                GoalLineDetector.evaluateGoalCrossing(previous, beyond, mesh, io.github.leogalli.velin.physics.GoalEnd.NEGATIVE_Z));
        Vec3 wide = new Vec3(5.0, PhysicsConstants.RADIUS_M, -HALF_LENGTH - PhysicsConstants.RADIUS_M - 0.01);
        assertEquals(
                PlayOutcome.OUT_GOAL_LINE,
                GoalLineDetector.evaluateGoalCrossing(previous, wide, mesh, io.github.leogalli.velin.physics.GoalEnd.NEGATIVE_Z));

        RulesEngine engine = new RulesEngine(ARENA, RulesSettings.official());
        engine.startMatch();
        GoalOutcome denied = engine.evaluateGoal(GoalEnd.NEGATIVE_Z, TeamSide.TEAM_A, false);
        assertFalse(denied.awarded());
        assertTrue(denied.scoringTeam().isEmpty());

        // Team B attacks the negative-Z goal in the first half; Team A scoring there is an own goal.
        GoalOutcome ownGoal = engine.evaluateGoal(GoalEnd.NEGATIVE_Z, TeamSide.TEAM_A, true);
        assertTrue(ownGoal.awarded());
        assertEquals(Optional.of(TeamSide.TEAM_B), ownGoal.scoringTeam());
        assertEquals(Optional.of(TeamSide.TEAM_A), ownGoal.concedingTeam());
        assertEquals(Optional.of(TeamSide.TEAM_A), ownGoal.kickoffTeam());
        assertTrue(ownGoal.ownGoal());
        assertEquals(TeamSide.TEAM_A, engine.kickoffTeam());

        GoalOutcome regular = engine.evaluateGoal(GoalEnd.NEGATIVE_Z, TeamSide.TEAM_B, true);
        assertEquals(Optional.of(TeamSide.TEAM_B), regular.scoringTeam());
        assertFalse(regular.ownGoal());

        engine.startGoldenGoal(TeamSide.TEAM_A);
        GoalOutcome golden = engine.evaluateGoal(GoalEnd.POSITIVE_Z, TeamSide.TEAM_A, true);
        assertTrue(golden.awarded());
        assertTrue(golden.goldenGoalWinner());
        assertEquals(Optional.of(TeamSide.TEAM_A), golden.scoringTeam());
    }

    @Test
    void foulsCardsAndPenaltiesFollowOfficialRules() {
        RulesEngine official = new RulesEngine(ARENA, RulesSettings.official());
        UUID player = UUID.randomUUID();

        FoulOutcome first = official.evaluateFoul(
                new FoulInput(true, true, false, 3.0, false, false, false), player);
        assertTrue(first.foul());
        assertEquals(RestartType.DIRECT_FREE_KICK, first.restartType());
        assertEquals(CardDecision.NONE, first.card());

        FoulOutcome repeated = official.evaluateFoul(
                new FoulInput(true, false, true, 3.0, false, false, false), player);
        assertTrue(repeated.foul());
        assertEquals(CardDecision.YELLOW, repeated.card());
        assertEquals(1, official.discipline().yellowCount(player));

        FoulOutcome secondYellow = official.evaluateFoul(
                new FoulInput(true, true, false, 3.0, true, false, true), player);
        assertEquals(RestartType.PENALTY_KICK, secondYellow.restartType());
        assertEquals(CardDecision.RED, secondYellow.card());
        assertTrue(official.discipline().isSentOff(player));

        UUID other = UUID.randomUUID();
        FoulOutcome serious = official.evaluateFoul(
                new FoulInput(false, false, false, 0.0, false, true, false), other);
        assertEquals(CardDecision.RED, serious.card());
        assertTrue(official.discipline().isSentOff(other));

        FoulOutcome clean = official.evaluateFoul(
                new FoulInput(true, false, false, 2.0, false, false, false), UUID.randomUUID());
        assertFalse(clean.foul());

        RulesEngine arcade = new RulesEngine(ARENA, RulesSettings.arcade());
        FoulOutcome disabled = arcade.evaluateFoul(
                new FoulInput(true, true, true, 20.0, true, true, true), player);
        assertFalse(disabled.foul());
    }

    @Test
    void afkWarningThenTimeoutAndMovementResets() {
        RulesEngine engine = new RulesEngine(ARENA, RulesSettings.official());
        UUID player = UUID.randomUUID();
        assertEquals(ActivityStatus.ACTIVE, engine.evaluateActivity(player, 0, 0, 0, 0, 0, MatchPhase.IN_PLAY));
        for (int second = 1; second < ActivityMonitor.AFK_WARNING_SECONDS; second++) {
            assertEquals(
                    ActivityStatus.ACTIVE,
                    engine.evaluateActivity(player, 0, 0, 0, 0, 0, MatchPhase.IN_PLAY));
        }
        assertEquals(
                ActivityStatus.WARNING,
                engine.evaluateActivity(player, 0, 0, 0, 0, 0, MatchPhase.IN_PLAY));
        for (int second = ActivityMonitor.AFK_WARNING_SECONDS + 1;
                second < ActivityMonitor.AFK_SPECTATOR_SECONDS;
                second++) {
            assertEquals(
                    ActivityStatus.ACTIVE,
                    engine.evaluateActivity(player, 0, 0, 0, 0, 0, MatchPhase.IN_PLAY));
        }
        assertEquals(
                ActivityStatus.TIMEOUT,
                engine.evaluateActivity(player, 0, 0, 0, 0, 0, MatchPhase.IN_PLAY));

        engine.activity().remove(player);
        engine.evaluateActivity(player, 0, 0, 0, 0, 0, MatchPhase.IN_PLAY);
        for (int second = 1; second < ActivityMonitor.AFK_WARNING_SECONDS; second++) {
            engine.evaluateActivity(player, 0, 0, 0, 0, 0, MatchPhase.IN_PLAY);
        }
        assertEquals(
                ActivityStatus.ACTIVE,
                engine.evaluateActivity(player, 1.0, 0, 0, 0, 0, MatchPhase.IN_PLAY));
        assertEquals(0, engine.activity().idleSeconds(player));
    }

    @Test
    void campingWarnsThenAwardsIndirectFreeKickInOfficialRules() {
        RulesEngine official = new RulesEngine(ARENA, RulesSettings.official());
        UUID player = UUID.randomUUID();
        PitchPoint spot = new PitchPoint(0.0, 0.0, -45.0);
        for (int second = 0; second < CampingMonitor.WARNING_SECONDS; second++) {
            CampingDecision decision = official.evaluateCamping(player, false, true, spot, TeamSide.TEAM_A);
            assertEquals(CampingStatus.ACTIVE, decision.status());
            assertTrue(decision.indirectFreeKick().isEmpty());
        }
        CampingDecision warning = official.evaluateCamping(player, false, true, spot, TeamSide.TEAM_A);
        assertEquals(CampingStatus.WARNING, warning.status());
        assertTrue(warning.indirectFreeKick().isEmpty());
        CampingDecision infringement = official.evaluateCamping(player, false, true, spot, TeamSide.TEAM_A);
        assertEquals(CampingStatus.INFRINGEMENT, infringement.status());
        RestartPlan kick = infringement.indirectFreeKick().orElseThrow();
        assertEquals(RestartType.INDIRECT_FREE_KICK, kick.type());
        assertEquals(TeamSide.TEAM_B, kick.takingTeam());
        assertEquals(-45.0, kick.spot().z(), 1.0e-9);

        UUID keeper = UUID.randomUUID();
        for (int second = 0; second < 15; second++) {
            assertEquals(
                    CampingStatus.ACTIVE,
                    official.evaluateCamping(keeper, true, true, spot, TeamSide.TEAM_A).status());
        }

        RulesEngine arcade = new RulesEngine(ARENA, RulesSettings.arcade());
        for (int second = 0; second < 12; second++) {
            arcade.evaluateCamping(keeper, false, true, spot, TeamSide.TEAM_A);
        }
        CampingDecision arcadeResult = arcade.evaluateCamping(keeper, false, true, spot, TeamSide.TEAM_A);
        assertNotNull(arcadeResult);
        assertTrue(arcadeResult.indirectFreeKick().isEmpty());
    }
}
