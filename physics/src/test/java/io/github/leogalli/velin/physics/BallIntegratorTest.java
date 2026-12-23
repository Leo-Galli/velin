package io.github.leogalli.velin.physics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class BallIntegratorTest {

    private final BallIntegrator integrator = new BallIntegrator();
    private final GroundPlane grass = GroundPlane.grassAtOrigin();

    @ParameterizedTest
    @ValueSource(ints = {4, 6, 8})
    void freeFallMatchesSemiImplicitEuler(int subSteps) {
        IntegratorSettings settings = IntegratorSettings.vacuum(subSteps);
        BallState ball = airborne(new Vec3(0.0, 12.0, 0.0), Vec3.ZERO, Vec3.ZERO);
        int ticks = 20;
        integrator.stepTicks(ball, grass, settings, ticks);

        double dt = settings.subStepSeconds();
        int steps = ticks * subSteps;
        double expectedVy = -PhysicsConstants.GRAVITY * dt * steps;
        double expectedY = 12.0 - PhysicsConstants.GRAVITY * dt * dt * steps * (steps + 1) / 2.0;
        assertEquals(expectedVy, ball.velocity().y(), 1.0e-12);
        assertEquals(expectedY, ball.position().y(), 1.0e-12);
        assertEquals(0.0, ball.position().x(), 0.0);
        assertEquals(0.0, ball.velocity().x(), 0.0);
    }

    @Test
    void quadraticDragDeceleratesAFastBallInAir() {
        IntegratorSettings settings = IntegratorSettings.realistic();
        IntegratorSettings vacuum = new IntegratorSettings(
                settings.subSteps(),
                settings.gravity(),
                settings.airDensity(),
                0.0,
                settings.airSpinDecay(),
                settings.maxLinearSpeed(),
                settings.maxAngularSpeed(),
                false);
        IntegratorSettings air = new IntegratorSettings(
                settings.subSteps(),
                settings.gravity(),
                settings.airDensity(),
                settings.dragCoefficient(),
                settings.airSpinDecay(),
                settings.maxLinearSpeed(),
                settings.maxAngularSpeed(),
                false);

        BallState dragged = airborne(new Vec3(0.0, 20.0, 0.0), new Vec3(0.0, 0.0, 28.0), Vec3.ZERO);
        BallState undragged = dragged.copy();
        integrator.stepTicks(dragged, grass, air, 40);
        integrator.stepTicks(undragged, grass, vacuum, 40);

        assertTrue(dragged.velocity().horizontalLength() < undragged.velocity().horizontalLength());
        assertTrue(dragged.position().z() < undragged.position().z());
        assertTrue(dragged.velocity().z() > 0.0);
    }

    @Test
    void grassFrictionStopsARollingBall() {
        IntegratorSettings settings = IntegratorSettings.realistic();
        BallState ball = rolling(SurfaceMaterial.GRASS, 8.0);
        integrator.stepTicks(ball, grass, settings, 240);
        assertTrue(ball.grounded());
        assertTrue(ball.velocity().horizontalLength() < 0.05);
        assertEquals(grass.restHeight(), ball.position().y(), 1.0e-12);
    }

    @ParameterizedTest
    @EnumSource(SurfaceMaterial.class)
    void everySurfaceAppliesFrictionAndRestitution(SurfaceMaterial surface) {
        IntegratorSettings settings = IntegratorSettings.realistic();
        GroundPlane ground = new GroundPlane(0.0, surface);

        BallState rolling = rolling(surface, 6.0);
        integrator.stepTicks(rolling, ground, settings, 80);
        assertTrue(rolling.grounded());
        assertTrue(rolling.velocity().horizontalLength() < 6.0);
        assertEquals(surface, rolling.surface());

        BallState bounced = airborne(new Vec3(0.0, 3.11, 0.0), Vec3.ZERO, Vec3.ZERO);
        bounced.setSurface(surface);
        double peak = dropAndMeasureBouncePeak(bounced, ground, settings);
        assertTrue(peak > ground.restHeight());
        assertTrue(peak < 3.11);
    }

    @Test
    void iceKeepsMoreSpeedThanMudAndBouncesHigher() {
        IntegratorSettings settings = IntegratorSettings.realistic();
        BallState iceRoll = rolling(SurfaceMaterial.ICE, 6.0);
        BallState mudRoll = rolling(SurfaceMaterial.MUD, 6.0);
        integrator.stepTicks(iceRoll, new GroundPlane(0.0, SurfaceMaterial.ICE), settings, 80);
        integrator.stepTicks(mudRoll, new GroundPlane(0.0, SurfaceMaterial.MUD), settings, 80);
        assertTrue(iceRoll.velocity().horizontalLength() > mudRoll.velocity().horizontalLength());

        BallState iceDrop = airborne(new Vec3(0.0, 3.11, 0.0), Vec3.ZERO, Vec3.ZERO);
        BallState mudDrop = iceDrop.copy();
        double icePeak = dropAndMeasureBouncePeak(iceDrop, new GroundPlane(0.0, SurfaceMaterial.ICE), settings);
        double mudPeak = dropAndMeasureBouncePeak(mudDrop, new GroundPlane(0.0, SurfaceMaterial.MUD), settings);
        assertTrue(icePeak > mudPeak);
    }

    @Test
    void bounceHeightFollowsGrassRestitutionWithoutDrag() {
        IntegratorSettings settings = new IntegratorSettings(
                8,
                PhysicsConstants.GRAVITY,
                PhysicsConstants.AIR_DENSITY,
                0.0,
                0.0,
                PhysicsConstants.MAX_LINEAR_SPEED,
                PhysicsConstants.MAX_ANGULAR_SPEED,
                true);
        GroundPlane ground = GroundPlane.grassAtOrigin();
        double dropHeight = 2.0;
        BallState ball = airborne(new Vec3(0.0, ground.restHeight() + dropHeight, 0.0), Vec3.ZERO, Vec3.ZERO);
        double peak = dropAndMeasureBouncePeak(ball, ground, settings);
        double reboundHeight = peak - ground.restHeight();
        double expected = SurfaceMaterial.GRASS.restitution() * SurfaceMaterial.GRASS.restitution() * dropHeight;
        assertEquals(expected, reboundHeight, 0.12);
    }

    @Test
    void identicalFreeFlightWithDragIsDeterministic() {
        IntegratorSettings settings = IntegratorSettings.realistic();
        IntegratorSettings air = new IntegratorSettings(
                settings.subSteps(),
                settings.gravity(),
                settings.airDensity(),
                settings.dragCoefficient(),
                settings.airSpinDecay(),
                settings.maxLinearSpeed(),
                settings.maxAngularSpeed(),
                false);
        BallState first = airborne(
                new Vec3(1.25, 8.0, -0.5), new Vec3(3.0, 6.5, 18.0), new Vec3(4.0, -2.0, 11.0));
        BallState second = first.copy();
        integrator.stepTicks(first, grass, air, 200);
        integrator.stepTicks(second, grass, air, 200);
        assertEquals(first.position().x(), second.position().x(), 0.0);
        assertEquals(first.position().y(), second.position().y(), 0.0);
        assertEquals(first.position().z(), second.position().z(), 0.0);
        assertEquals(first.velocity().x(), second.velocity().x(), 0.0);
        assertEquals(first.velocity().y(), second.velocity().y(), 0.0);
        assertEquals(first.velocity().z(), second.velocity().z(), 0.0);
        assertEquals(first.angularVelocity().x(), second.angularVelocity().x(), 0.0);
        assertEquals(first.orientation().x(), second.orientation().x(), 0.0);
        assertEquals(first.orientation().w(), second.orientation().w(), 0.0);
        assertTrue(first.angularVelocity().length() < 11.0);
    }

    @Test
    void rejectsIllegalSubStepCountsAndTickArguments() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new IntegratorSettings(
                        3,
                        PhysicsConstants.GRAVITY,
                        PhysicsConstants.AIR_DENSITY,
                        PhysicsConstants.DRAG_COEFFICIENT,
                        PhysicsConstants.AIR_SPIN_DECAY,
                        PhysicsConstants.MAX_LINEAR_SPEED,
                        PhysicsConstants.MAX_ANGULAR_SPEED,
                        true));
        assertThrows(
                IllegalArgumentException.class,
                () -> integrator.stepTicks(
                        rolling(SurfaceMaterial.GRASS, 1.0), grass, IntegratorSettings.realistic(), -1));
        assertThrows(IllegalArgumentException.class, () -> new GroundPlane(Double.NaN, SurfaceMaterial.GRASS));
    }

    @Test
    void ballStateCopyIsIndependent() {
        BallState original = rolling(SurfaceMaterial.TURF, 2.0);
        BallState copy = original.copy();
        original.setVelocity(Vec3.ZERO);
        original.setInPlay(false);
        assertEquals(2.0, copy.velocity().z(), 0.0);
        assertTrue(copy.inPlay());
        copy.setOrientation(new Quat(0.0, 0.0, 0.0, 2.0));
        assertEquals(1.0, copy.orientation().w(), 1.0e-12);
    }

    private double dropAndMeasureBouncePeak(BallState ball, GroundPlane ground, IntegratorSettings settings) {
        boolean bounced = false;
        double peak = ground.restHeight();
        for (int tick = 0; tick < 200; tick++) {
            double previousVy = ball.velocity().y();
            integrator.stepTick(ball, ground, settings);
            if (!bounced && previousVy < 0.0 && ball.velocity().y() > 0.0) {
                bounced = true;
            }
            if (bounced) {
                peak = Math.max(peak, ball.position().y());
                if (ball.velocity().y() <= 0.0 && ball.position().y() < peak - 1.0e-6) {
                    return peak;
                }
            }
        }
        throw new AssertionError("ball did not complete a bounce");
    }

    private static BallState airborne(Vec3 position, Vec3 velocity, Vec3 spin) {
        return new BallState(position, velocity, spin, SurfaceMaterial.GRASS, true);
    }

    private static BallState rolling(SurfaceMaterial surface, double speed) {
        BallState ball = new BallState(
                new Vec3(0.0, PhysicsConstants.RADIUS_M, 0.0),
                new Vec3(0.0, 0.0, speed),
                Vec3.ZERO,
                Quat.IDENTITY,
                surface,
                true,
                true);
        return ball;
    }
}
