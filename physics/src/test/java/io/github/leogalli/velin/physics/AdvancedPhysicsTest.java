package io.github.leogalli.velin.physics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AdvancedPhysicsTest {

    private final BallIntegrator integrator = new BallIntegrator();
    private final ArenaCollisionMesh pitch = ArenaCollisionMesh.ifabOpen();
    private final IntegratorSettings realistic = IntegratorSettings.realistic();

    @Test
    void magnusForceMatchesTheRightHandProduct() {
        Vec3 velocity = new Vec3(0.0, 0.0, 20.0);
        Vec3 backspin = new Vec3(-30.0, 0.0, 0.0);
        Vec3 topspin = new Vec3(30.0, 0.0, 0.0);
        Vec3 lift = BallIntegrator.magnusAcceleration(backspin, velocity, realistic);
        Vec3 dip = BallIntegrator.magnusAcceleration(topspin, velocity, realistic);
        assertTrue(lift.y() > 0.0);
        assertTrue(dip.y() < 0.0);
        assertEquals(0.0, lift.x(), 1.0e-12);
        Vec3 expected = backspin.cross(velocity).scale(
                realistic.magnusScale()
                        * 0.5
                        * realistic.airDensity()
                        * PhysicsConstants.CROSS_SECTION_M2
                        * PhysicsConstants.RADIUS_M
                        / PhysicsConstants.MASS_KG);
        assertEquals(expected.x(), lift.x(), 1.0e-12);
        assertEquals(expected.y(), lift.y(), 1.0e-12);
        assertEquals(expected.z(), lift.z(), 1.0e-12);
    }

    @Test
    void backspinFloatsAndTopspinDips() {
        IntegratorSettings air = airSettings(realistic);
        BallState backspin = airborne(new Vec3(0.0, 8.0, 0.0), new Vec3(0.0, 0.0, 22.0), new Vec3(-40.0, 0.0, 0.0));
        BallState topspin = airborne(new Vec3(0.0, 8.0, 0.0), new Vec3(0.0, 0.0, 22.0), new Vec3(40.0, 0.0, 0.0));
        BallState none = airborne(new Vec3(0.0, 8.0, 0.0), new Vec3(0.0, 0.0, 22.0), Vec3.ZERO);
        integrator.stepTicks(backspin, pitch, air, 25);
        integrator.stepTicks(topspin, pitch, air, 25);
        integrator.stepTicks(none, pitch, air, 25);
        assertTrue(backspin.position().y() > none.position().y());
        assertTrue(topspin.position().y() < none.position().y());
    }

    @Test
    void sidespinCurvesAccordingToTheRightHandRule() {
        IntegratorSettings air = airSettings(realistic);
        // Attack +Z, local right +X. Negative wy curves toward -X, the documented
        // right-footed finesse from right to left.
        BallState leftCurve = airborne(new Vec3(0.0, 4.0, 0.0), new Vec3(0.0, 0.0, 22.0), new Vec3(0.0, -35.0, 0.0));
        BallState rightCurve = airborne(new Vec3(0.0, 4.0, 0.0), new Vec3(0.0, 0.0, 22.0), new Vec3(0.0, 35.0, 0.0));
        integrator.stepTicks(leftCurve, pitch, air, 30);
        integrator.stepTicks(rightCurve, pitch, air, 30);
        assertTrue(leftCurve.position().x() < 0.0);
        assertTrue(rightCurve.position().x() > 0.0);
        Vec3 leftForce = BallIntegrator.magnusAcceleration(
                new Vec3(0.0, -35.0, 0.0), new Vec3(0.0, 0.0, 22.0), realistic);
        Vec3 rightForce = BallIntegrator.magnusAcceleration(
                new Vec3(0.0, 35.0, 0.0), new Vec3(0.0, 0.0, 22.0), realistic);
        assertTrue(leftForce.x() < 0.0);
        assertTrue(rightForce.x() > 0.0);
    }

    @Test
    void postClangReversesTheIncomingShot() {
        GoalFrame goal = GoalFrame.ifab();
        double postX = -goal.postAxisOffset();
        BallState ball = airborne(
                new Vec3(postX, 1.0, pitch.halfLength() - 1.2),
                new Vec3(0.0, 0.0, 18.0),
                Vec3.ZERO);
        boolean hit = false;
        for (int i = 0; i < 12; i++) {
            TickResult result = integrator.stepTick(ball, pitch, realistic);
            if (result.collisions().stream().anyMatch(event -> event.kind() == CollisionKind.POST)) {
                hit = true;
                break;
            }
        }
        assertTrue(hit);
        assertTrue(ball.velocity().z() < 0.0);
        assertTrue(ball.position().z() < pitch.halfLength() + 0.4);
    }

    @Test
    void crossbarClangReboundsDownward() {
        GoalFrame goal = GoalFrame.ifab();
        double barY = goal.heightMetres() + goal.postRadiusMetres();
        BallState ball = airborne(
                new Vec3(0.0, barY, pitch.halfLength() - 0.35),
                new Vec3(0.0, 0.0, 22.0),
                Vec3.ZERO);
        boolean hit = false;
        for (int i = 0; i < 16; i++) {
            TickResult result = integrator.stepTick(ball, pitch, realistic);
            if (result.collisions().stream().anyMatch(event -> event.kind() == CollisionKind.CROSSBAR)) {
                hit = true;
                break;
            }
        }
        assertTrue(hit);
        assertTrue(ball.velocity().z() < 0.0);
    }

    @Test
    void netCapturesALegalMouthEntry() {
        BallState ball = airborne(
                new Vec3(0.0, 1.0, pitch.halfLength() - 0.6),
                new Vec3(0.0, 0.0, 16.0),
                Vec3.ZERO);
        boolean scored = false;
        boolean net = false;
        for (int i = 0; i < 20; i++) {
            TickResult result = integrator.stepTick(ball, pitch, realistic);
            if (result.outcome() == PlayOutcome.GOAL) {
                scored = true;
                assertEquals(GoalEnd.POSITIVE_Z, result.scoringEnd().orElseThrow());
            }
            if (result.collisions().stream().anyMatch(event -> event.kind() == CollisionKind.NET)) {
                net = true;
            }
        }
        assertTrue(scored);
        assertTrue(net);
        assertTrue(ball.inNet());
        assertTrue(ball.velocity().length() < 16.0);
        assertTrue(ball.position().z() > pitch.halfLength());
        assertTrue(ball.position().z() < pitch.halfLength() + GoalFrame.ifab().depthMetres() + 0.2);
    }

    @Test
    void trailingEdgeOnTheLineIsNotAGoal() {
        double line = pitch.halfLength();
        Vec3 onTheLine = new Vec3(0.0, PhysicsConstants.RADIUS_M, line + PhysicsConstants.RADIUS_M);
        assertEquals(
                PhysicsConstants.RADIUS_M,
                GoalLineDetector.signedDistance(onTheLine, pitch, GoalEnd.POSITIVE_Z),
                1.0e-12);
        assertFalse(GoalLineDetector.trailingEdgeBeyondLine(
                GoalLineDetector.signedDistance(onTheLine, pitch, GoalEnd.POSITIVE_Z)));
        Vec3 previous = new Vec3(0.0, PhysicsConstants.RADIUS_M, line + PhysicsConstants.RADIUS_M - 0.02);
        assertEquals(
                PlayOutcome.IN_PLAY,
                GoalLineDetector.evaluateGoalCrossing(previous, onTheLine, pitch, GoalEnd.POSITIVE_Z));
    }

    @Test
    void trailingEdgeBeyondTheLineIsAGoal() {
        double line = pitch.halfLength();
        Vec3 previous = new Vec3(0.0, PhysicsConstants.RADIUS_M, line + PhysicsConstants.RADIUS_M - 0.02);
        Vec3 beyond = new Vec3(0.0, PhysicsConstants.RADIUS_M, line + PhysicsConstants.RADIUS_M + 0.02);
        assertTrue(GoalLineDetector.trailingEdgeBeyondLine(
                GoalLineDetector.signedDistance(beyond, pitch, GoalEnd.POSITIVE_Z)));
        assertEquals(
                PlayOutcome.GOAL,
                GoalLineDetector.evaluateGoalCrossing(previous, beyond, pitch, GoalEnd.POSITIVE_Z));
    }

    @Test
    void ballOnTheLineStaysInPlayWhenSimulatedAtRest() {
        double line = pitch.halfLength();
        BallState ball = new BallState(
                new Vec3(0.0, PhysicsConstants.RADIUS_M, line + PhysicsConstants.RADIUS_M),
                Vec3.ZERO,
                Vec3.ZERO,
                Quat.IDENTITY,
                SurfaceMaterial.GRASS,
                true,
                true);
        TickResult result = integrator.stepTick(ball, pitch, realistic);
        assertEquals(PlayOutcome.IN_PLAY, result.outcome());
    }

    @Test
    void fullyOverTheLineThroughTheMouthIsAGoalInSimulation() {
        double line = pitch.halfLength();
        BallState ball = airborne(
                new Vec3(0.0, PhysicsConstants.RADIUS_M, line - 0.05),
                new Vec3(0.0, 0.0, 12.0),
                Vec3.ZERO);
        ball.setGrounded(true);
        boolean scored = false;
        for (int i = 0; i < 8; i++) {
            if (integrator.stepTick(ball, pitch, realistic).outcome() == PlayOutcome.GOAL) {
                scored = true;
                break;
            }
        }
        assertTrue(scored);
        double trailing = ball.position().z() - PhysicsConstants.RADIUS_M;
        assertTrue(trailing > line);
    }

    @Test
    void crossingOutsideTheMouthIsNotAGoal() {
        double line = pitch.halfLength();
        Vec3 previous = new Vec3(8.0, PhysicsConstants.RADIUS_M, line - 0.05);
        Vec3 beyond = new Vec3(8.0, PhysicsConstants.RADIUS_M, line + PhysicsConstants.RADIUS_M + 0.05);
        assertEquals(
                PlayOutcome.OUT_GOAL_LINE,
                GoalLineDetector.evaluateGoalCrossing(previous, beyond, pitch, GoalEnd.POSITIVE_Z));
    }

    @Test
    void presetSwitchChangesDragMagnusRestitutionAndMagnetism() {
        PhysicsPreset realisticPreset = PhysicsPreset.REALISTIC;
        PhysicsPreset arcade = PhysicsPreset.FAST_ARCADE;
        assertNotEquals(realisticPreset.dragCoefficient(), arcade.dragCoefficient());
        assertNotEquals(realisticPreset.magnusScale(), arcade.magnusScale());
        assertNotEquals(realisticPreset.wallRestitution(), arcade.wallRestitution());
        assertNotEquals(realisticPreset.netVelocityRetention(), arcade.netVelocityRetention());
        assertNotEquals(
                realisticPreset.magnetism().closeControlMaxAccel(),
                arcade.magnetism().closeControlMaxAccel());
        assertNotEquals(
                realisticPreset.magnetism().sprintMaxAccel(), arcade.magnetism().sprintMaxAccel());
        assertEquals(0.25, realisticPreset.dragCoefficient(), 0.0);
        assertEquals(0.20, arcade.dragCoefficient(), 0.0);
        assertEquals(1.00, realisticPreset.magnusScale(), 0.0);
        assertEquals(0.70, arcade.magnusScale(), 0.0);
        assertEquals(0.55, realisticPreset.wallRestitution(), 0.0);
        assertEquals(0.70, arcade.wallRestitution(), 0.0);
        assertEquals(6, IntegratorSettings.realistic().subSteps());
        assertEquals(4, IntegratorSettings.fastArcade().subSteps());
        assertTrue(arcade.maxLinearSpeed() > realisticPreset.maxLinearSpeed());
    }

    @Test
    void wallsReboundWithPresetRestitution() {
        ArenaCollisionMesh walled = ArenaCollisionMesh.ifab(true);
        BallState realisticBall = airborne(
                new Vec3(walled.halfWidth() - 0.3, 1.0, 0.0), new Vec3(12.0, 0.0, 0.0), Vec3.ZERO);
        BallState arcadeBall = realisticBall.copy();
        TickResult realisticHit = TickResult.inPlay(java.util.List.of());
        TickResult arcadeHit = realisticHit;
        for (int i = 0; i < 10; i++) {
            realisticHit = integrator.stepTick(realisticBall, walled, IntegratorSettings.realistic());
            arcadeHit = integrator.stepTick(arcadeBall, walled, IntegratorSettings.fastArcade());
            if (realisticHit.collisions().stream().anyMatch(event -> event.kind() == CollisionKind.WALL)
                    && arcadeHit.collisions().stream().anyMatch(event -> event.kind() == CollisionKind.WALL)) {
                break;
            }
        }
        assertTrue(realisticBall.velocity().x() < 0.0);
        assertTrue(arcadeBall.velocity().x() < 0.0);
        assertTrue(Math.abs(arcadeBall.velocity().x()) > Math.abs(realisticBall.velocity().x()));
    }

    private static IntegratorSettings airSettings(IntegratorSettings source) {
        return new IntegratorSettings(
                source.subSteps(),
                source.gravity(),
                source.airDensity(),
                source.dragCoefficient(),
                source.airSpinDecay(),
                source.maxLinearSpeed(),
                source.maxAngularSpeed(),
                false,
                source.magnusScale(),
                source.wallRestitution(),
                source.netVelocityRetention());
    }

    private static BallState airborne(Vec3 position, Vec3 velocity, Vec3 spin) {
        return new BallState(position, velocity, spin, SurfaceMaterial.GRASS, true);
    }
}
