package io.github.leogalli.velin.core.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.leogalli.velin.api.arena.RulesPreset;
import io.github.leogalli.velin.api.event.SaveType;
import io.github.leogalli.velin.api.event.TackleType;
import io.github.leogalli.velin.physics.Vec3;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ControlMathTest {

    private static final Vec3 FORWARD = new Vec3(0.0, 0.0, 1.0);

    @Test
    void chargeMapsLinearlyToPowerAndFullChargeTime() {
        assertEquals(0.25, KickMath.power(0.0), 1.0e-9);
        assertEquals(1.0, KickMath.power(1.0), 1.0e-9);
        assertEquals(0.625, KickMath.power(0.5), 1.0e-9);
        assertEquals(1.0, KickMath.power(2.0), 1.0e-9);
        assertEquals(0.0, KickMath.chargeFraction(0.0), 1.0e-9);
        assertEquals(0.5, KickMath.chargeFraction(ControlTuning.FULL_CHARGE_SECONDS * 0.5), 1.0e-9);
        assertEquals(1.0, KickMath.chargeFraction(5.0), 1.0e-9);
    }

    @Test
    void drivenFullChargeMatchesSpecificationTable() {
        KickImpulse impulse = KickMath.kick(ShotMode.DRIVEN, 1.0, FORWARD, 0.0);
        assertEquals(ShotMode.DRIVEN.kickType(), impulse.kickType());
        assertEquals(28.0, impulse.velocity().length(), 1.0e-9);
        assertEquals(Math.toRadians(4.0), Math.asin(impulse.velocity().y() / 28.0), 1.0e-9);
        assertEquals(12.0, impulse.spin().length(), 1.0e-9);
        assertTrue(impulse.spin().x() > 0.0, "topspin is positive around the local right axis");
        assertEquals(0.0, impulse.spin().y(), 1.0e-9);
    }

    @Test
    void allModesUseDocumentedFullChargeSpeedElevationAndSpin() {
        double[][] expected = {
            {28.0, 4.0, 12.0},
            {22.0, 10.0, 28.0},
            {24.0, 28.0, 10.0},
            {16.0, 42.0, 18.0},
        };
        ShotMode[] modes = ShotMode.values();
        for (int i = 0; i < modes.length; i++) {
            KickImpulse impulse = KickMath.kick(modes[i], 1.0, FORWARD, 1.0);
            double speed = expected[i][0];
            assertEquals(speed, impulse.velocity().length(), 1.0e-9, modes[i].name());
            assertEquals(
                    Math.toRadians(expected[i][1]),
                    Math.asin(impulse.velocity().y() / speed),
                    1.0e-9,
                    modes[i].name());
            assertEquals(expected[i][2], impulse.spin().length(), 1.0e-9, modes[i].name());
        }
    }

    @Test
    void chargeScalesVelocityAndSpin() {
        KickImpulse half = KickMath.kick(ShotMode.LOFTED, 0.5, FORWARD, 0.0);
        double power = KickMath.power(0.5);
        assertEquals(24.0 * power, half.velocity().length(), 1.0e-9);
        assertEquals(10.0 * power, half.spin().length(), 1.0e-9);
    }

    @Test
    void finesseSidespinFollowsStrafeSignAndCurvesLeftWhenStrafingLeft() {
        KickImpulse left = KickMath.kick(ShotMode.FINESSE, 1.0, FORWARD, -1.0);
        KickImpulse right = KickMath.kick(ShotMode.FINESSE, 1.0, FORWARD, 1.0);
        assertTrue(left.spin().y() < 0.0, "strafe left curves left with negative w_y");
        assertTrue(right.spin().y() > 0.0, "strafe right curves right with positive w_y");
        assertEquals(28.0, Math.abs(left.spin().y()), 1.0e-9);
        // Magnus force w x v for negative w_y and velocity toward +Z points toward -X (left).
        Vec3 leftForce = left.spin().cross(left.velocity().horizontal());
        assertTrue(leftForce.x() < 0.0);
        Vec3 rightForce = right.spin().cross(right.velocity().horizontal());
        assertTrue(rightForce.x() > 0.0);
        KickImpulse movementLeft = KickMath.kick(ShotMode.FINESSE, 1.0, FORWARD, new Vec3(-1.0, 0.0, 0.0), 0.0);
        assertTrue(movementLeft.spin().y() < 0.0, "movement offset decides curve when strafe is zero");
    }

    @Test
    void drivenAimBlendsLookAndHorizontal() {
        Vec3 look = new Vec3(1.0, 1.0, 1.0).normalized();
        KickImpulse impulse = KickMath.kick(ShotMode.DRIVEN, 1.0, look, 0.0);
        Vec3 horizontal = impulse.velocity().horizontal().normalized();
        Vec3 expected = look.scale(0.7).add(look.horizontal().normalized().scale(0.3)).horizontal().normalized();
        assertEquals(expected.x(), horizontal.x(), 1.0e-9);
        assertEquals(expected.z(), horizontal.z(), 1.0e-9);
    }

    @Test
    void kickRangeRequiresDistanceAndCone() {
        Vec3 feet = new Vec3(0.0, 0.0, 0.0);
        assertTrue(KickMath.inKickRange(feet, FORWARD, new Vec3(0.0, 0.1, 1.0)));
        assertFalse(KickMath.inKickRange(feet, FORWARD, new Vec3(0.0, 0.1, 1.4)));
        assertFalse(KickMath.inKickRange(feet, FORWARD, new Vec3(0.0, 0.1, -1.0)));
    }

    @Test
    void headerTimingWindowHonorsJumpHeightAndCone() {
        assertTrue(AerialMath.headerEligible(true, 1.80, 20.0));
        assertFalse(AerialMath.headerEligible(false, 1.80, 20.0));
        assertFalse(AerialMath.headerEligible(true, 1.30, 20.0));
        assertFalse(AerialMath.headerEligible(true, 2.31, 20.0));
        assertTrue(AerialMath.headerEligible(true, 1.40, 35.0));
        assertFalse(AerialMath.headerEligible(true, 1.80, 35.1));
        Vec3 velocity = AerialMath.headerVelocity(FORWARD);
        assertTrue(velocity.length() >= ControlTuning.HEADER_SPEED);
        assertTrue(velocity.y() > 0.0);
    }

    @Test
    void volleyTimingScalesFromPerfectToEdgeAndRejectsOutsideWindow() {
        UUID player = UUID.fromString("00000000-0000-0000-0000-000000000001");
        AerialMath.Timing perfect = AerialMath.volleyTiming(0.0, 10, player);
        assertTrue(perfect.inWindow());
        assertEquals(0.95, perfect.scale(), 1.0e-9);
        assertEquals(Vec3.ZERO, perfect.error());
        AerialMath.Timing edge = AerialMath.volleyTiming(0.18, 10, player);
        assertTrue(edge.inWindow());
        assertEquals(0.60, edge.scale(), 1.0e-9);
        assertTrue(edge.error().length() > 0.0);
        AerialMath.Timing early = AerialMath.volleyTiming(-0.18, 10, player);
        assertEquals(edge.scale(), early.scale(), 1.0e-9);
        AerialMath.Timing outside = AerialMath.volleyTiming(0.19, 10, player);
        assertFalse(outside.inWindow());
        assertEquals(0.0, outside.scale(), 1.0e-9);
        assertEquals(edge.error().length(), AerialMath.volleyTiming(0.18, 11, player).error().length(), 1.0);
        assertNotEquals(edge.error().x(), AerialMath.volleyTiming(0.18, 11, player).error().x());
    }

    @Test
    void volleyAndHalfVolleyEligibility() {
        assertTrue(AerialMath.volleyEligible(0.40, true));
        assertTrue(AerialMath.volleyEligible(1.40, true));
        assertFalse(AerialMath.volleyEligible(1.40, false));
        assertFalse(AerialMath.volleyEligible(1.41, true));
        assertTrue(AerialMath.halfVolleyEligible(0.0, 0.30));
        assertTrue(AerialMath.halfVolleyEligible(0.12, 0.44));
        assertFalse(AerialMath.halfVolleyEligible(0.13, 0.20));
        assertFalse(AerialMath.halfVolleyEligible(0.05, 0.45));
    }

    @Test
    void tackleCooldownConsumesOnAttemptAndSlidingRecoveryBlocksKick() {
        TackleMath.Cooldown standing = new TackleMath.Cooldown();
        assertTrue(standing.ready(0));
        standing.record(0, TackleType.STANDING);
        assertFalse(standing.ready(1));
        assertFalse(standing.ready(0, TackleType.STANDING));
        assertFalse(standing.ready(23, TackleType.STANDING));
        assertTrue(standing.ready(24, TackleType.STANDING));
        assertEquals(24, TackleMath.cooldownTicks(TackleType.STANDING));
        assertEquals(48, TackleMath.cooldownTicks(TackleType.SLIDING));
        assertEquals(4.0, TackleMath.knockSpeed(TackleType.STANDING), 1.0e-9);
        assertEquals(6.5, TackleMath.knockSpeed(TackleType.SLIDING), 1.0e-9);

        PlayerControlState state = new PlayerControlState(UUID.randomUUID());
        state.recordTackle(100, TackleType.SLIDING);
        assertTrue(state.tackleCooldown().inRecovery(100));
        assertFalse(state.canKick(113));
        assertTrue(state.canKick(114));
        assertFalse(state.tackleCooldown().ready(147, TackleType.SLIDING));
        assertTrue(state.tackleCooldown().ready(148, TackleType.SLIDING));
    }

    @Test
    void standingTackleRequiresCloserPositionAndFacingBall() {
        Vec3 ball = new Vec3(0.0, 0.1, 1.2);
        assertTrue(TackleMath.standingEligible(new Vec3(0.0, 0.0, 0.0), FORWARD, ball, new Vec3(0.0, 0.0, 3.0)));
        assertFalse(TackleMath.standingEligible(new Vec3(0.0, 0.0, 0.0), FORWARD, ball, new Vec3(0.0, 0.0, 0.5)));
        assertFalse(TackleMath.standingEligible(new Vec3(0.0, 0.0, 0.0), new Vec3(0.0, 0.0, -1.0), ball, null));
        assertTrue(TackleMath.slidingEligible(new Vec3(0.0, 0.0, 0.0), new Vec3(0.0, 0.1, 2.0)));
        assertFalse(TackleMath.slidingEligible(new Vec3(0.0, 0.0, 0.0), new Vec3(0.0, 0.1, 2.2)));
    }

    @Test
    void foulTestsUseClosingAngleAndContactOrder() {
        assertTrue(TackleMath.foulFromBehind(121.0));
        assertFalse(TackleMath.foulFromBehind(120.0));
        assertTrue(TackleMath.foulContact(true));
        assertFalse(TackleMath.foulContact(false));
    }

    @Test
    void goalkeeperCatchEnvelopeExtendsDuringDiveInDiveDirection() {
        Vec3 keeperFeet = new Vec3(0.0, 64.0, 0.0);
        Vec3 closeBall = new Vec3(1.69, 65.0, 0.0);
        assertTrue(GoalkeeperMath.inCatchEnvelope(closeBall, keeperFeet, true, false, Vec3.ZERO));
        assertFalse(GoalkeeperMath.inCatchEnvelope(closeBall, keeperFeet, false, false, Vec3.ZERO));
        assertTrue(GoalkeeperMath.inCatchEnvelope(new Vec3(0.0, 66.1, 0.0), keeperFeet, true, false, Vec3.ZERO));
        assertFalse(GoalkeeperMath.inCatchEnvelope(new Vec3(0.0, 66.3, 0.0), keeperFeet, true, false, Vec3.ZERO));
        Vec3 diveRight = new Vec3(1.0, 0.0, 0.0);
        Vec3 extended = new Vec3(2.25, 65.0, 0.0);
        assertTrue(GoalkeeperMath.inCatchEnvelope(extended, keeperFeet, true, true, diveRight));
        assertFalse(GoalkeeperMath.inCatchEnvelope(extended, keeperFeet, true, false, diveRight));
        assertFalse(GoalkeeperMath.inCatchEnvelope(new Vec3(-2.25, 65.0, 0.0), keeperFeet, true, true, diveRight));
        assertEquals(1.35, GoalkeeperMath.envelope(false).horizontal(), 1.0e-9);
        assertEquals(2.20, GoalkeeperMath.envelope(true).vertical(), 1.0e-9);
    }

    @Test
    void goalkeeperSaveTypeHoldAndReleaseImpulses() {
        assertEquals(SaveType.CATCH, GoalkeeperMath.saveType(20.0, 30.0));
        assertEquals(SaveType.PARRY, GoalkeeperMath.saveType(24.0, 30.0));
        assertEquals(SaveType.PARRY, GoalkeeperMath.saveType(20.0, 81.0));
        assertEquals(120, GoalkeeperMath.holdTicks(RulesPreset.OFFICIAL));
        assertEquals(80, GoalkeeperMath.holdTicks(RulesPreset.ARCADE));
        Vec3 punt = GoalkeeperMath.puntVelocity(FORWARD);
        assertEquals(26.0, punt.length(), 1.0e-9);
        assertEquals(Math.toRadians(32.0), Math.asin(punt.y() / 26.0), 1.0e-9);
        Vec3 throwVelocity = GoalkeeperMath.handThrowVelocity(FORWARD);
        assertEquals(16.0, throwVelocity.length(), 1.0e-9);
        Vec3 dive = GoalkeeperMath.diveVelocity(new Vec3(1.0, 0.0, 0.0));
        assertEquals(7.5, dive.horizontalLength(), 1.0e-9);
        assertEquals(3.2, dive.y(), 1.0e-9);
        assertTrue(GoalkeeperMath.ballTowardsGoal(FORWARD.scale(10.0), new Vec3(0.0, 64.0, 0.0), new Vec3(0.0, 64.0, 52.5)));
        assertFalse(GoalkeeperMath.ballTowardsGoal(FORWARD.scale(-10.0), new Vec3(0.0, 64.0, 0.0), new Vec3(0.0, 64.0, 52.5)));
        UUID keeper = UUID.fromString("00000000-0000-0000-0000-000000000002");
        Vec3 parried = GoalkeeperMath.parryVelocity(FORWARD.scale(30.0), 7, keeper);
        assertEquals(parried, GoalkeeperMath.parryVelocity(FORWARD.scale(30.0), 7, keeper));
        assertTrue(parried.z() < 0.0);
    }

    @Test
    void dribbleMagnetismCapsAccelerationAndTriggersHeavyTouch() {
        Vec3 feet = new Vec3(0.0, 64.0, 0.0);
        Vec3 ball = new Vec3(0.0, 64.11, 0.3);
        DribbleMath.MagnetResult close = DribbleMath.evaluate(
                ball,
                Vec3.ZERO,
                feet,
                Vec3.ZERO,
                FORWARD,
                false,
                false,
                false,
                1.0,
                28.0,
                18.0);
        assertTrue(close.active());
        assertFalse(close.sprint());
        assertTrue(close.acceleration().length() <= 28.0 + 1.0e-9);
        assertTrue(close.acceleration().z() > 0.0);
        DribbleMath.MagnetResult charging = DribbleMath.evaluate(
                ball, Vec3.ZERO, feet, Vec3.ZERO, FORWARD, true, false, false, 1.0, 28.0, 18.0);
        assertFalse(charging.active());
        DribbleMath.MagnetResult sprint = DribbleMath.evaluate(
                new Vec3(0.0, 64.11, 1.4),
                Vec3.ZERO,
                feet,
                Vec3.ZERO,
                FORWARD,
                false,
                true,
                false,
                1.0,
                28.0,
                18.0);
        assertTrue(sprint.active());
        assertTrue(sprint.sprint());
        assertTrue(sprint.acceleration().length() <= 18.0 + 1.0e-9);
        DribbleMath.MagnetResult heavy = DribbleMath.evaluate(
                new Vec3(0.0, 64.11, 1.0),
                FORWARD.scale(6.0),
                feet,
                Vec3.ZERO,
                FORWARD,
                false,
                true,
                false,
                1.0,
                28.0,
                18.0);
        assertTrue(heavy.heavyTouch());
        assertFalse(heavy.active());
        Vec3 capped = DribbleMath.capRelativeSpeed(FORWARD.scale(10.0), FORWARD.scale(4.0), 4.0);
        assertEquals(5.2, capped.subtract(FORWARD.scale(4.0)).length(), 1.0e-9);
    }

    @Test
    void capsuleAndLagCompensationUseRewoundPoses() {
        PlayerCapsule standing = PlayerCapsule.of(new Vec3(0.0, 64.0, 0.0), false);
        assertEquals(1.80, standing.height(), 1.0e-9);
        assertEquals(1.50, PlayerCapsule.of(new Vec3(0.0, 64.0, 0.0), true).height(), 1.0e-9);
        assertTrue(standing.intersectsSphere(new Vec3(0.40, 64.9, 0.0), 0.11));
        assertFalse(standing.intersectsSphere(new Vec3(0.42, 64.9, 0.0), 0.11));

        LagCompensation history = new LagCompensation();
        for (int tick = 0; tick <= 10; tick++) {
            history.record(tick, PlayerCapsule.of(new Vec3(tick, 64.0, 0.0), false));
        }
        assertEquals(2, LagCompensation.rewindTicks(100));
        assertEquals(4, LagCompensation.rewindTicks(500));
        assertEquals(0, LagCompensation.rewindTicks(-10));
        PlayerCapsule rewound = history.rewind(10, 100);
        assertEquals(8.0, rewound.feet().x(), 1.0e-9);
        PlayerCapsule clamped = history.rewind(10, 900);
        assertEquals(6.0, clamped.feet().x(), 1.0e-9);
        assertTrue(history.touchesSphere(10, 100, new Vec3(8.4, 64.9, 0.0), 0.11));
        assertFalse(history.touchesSphere(10, 100, new Vec3(10.4, 64.9, 0.0), 0.11));
    }

    @Test
    void chargeAndShotModeStateMachineTracksInputs() {
        PlayerControlState state = new PlayerControlState(UUID.randomUUID());
        assertEquals(ShotMode.DRIVEN, state.shotMode());
        assertEquals(ShotMode.FINESSE, state.cycleShotMode());
        assertEquals(ShotMode.LOFTED, state.cycleShotMode());
        assertEquals(ShotMode.CHIP, state.cycleShotMode());
        assertEquals(ShotMode.DRIVEN, state.cycleShotMode());
        state.startCharge(100);
        assertTrue(state.charging());
        assertEquals(0.40 / ControlTuning.FULL_CHARGE_SECONDS, state.chargeFraction(108), 1.0e-9);
        assertEquals(0.40, state.releaseCharge(108).orElseThrow(), 1.0e-9);
        assertFalse(state.charging());
        assertTrue(state.releaseCharge(109).isEmpty());
        state.recordBounce(50);
        assertEquals(0.10, state.secondsSinceBounce(52), 1.0e-9);
        state.startDive(200, new Vec3(1.0, 0.0, 0.0));
        assertTrue(state.diving(205));
        assertFalse(state.canDive(210));
        assertFalse(state.diving(212));
        assertTrue(state.canDive(222));
        state.startHold(10);
        assertEquals(9, state.tickHold());
        state.releaseHold();
        assertFalse(state.holdingBall());
        state.suppressMagnetism(30, 0.25);
        assertTrue(state.magnetSuppressed(34));
        assertFalse(state.magnetSuppressed(35));
        assertFalse(state.lowStamina());
        state.spendStamina(0.90);
        assertTrue(state.lowStamina());
        state.regenerateStamina(1.0);
        assertEquals(1.0, state.stamina(), 1.0e-9);
    }

    @Test
    void deterministicNoiseRepeatsForTickAndPlayer() {
        UUID player = UUID.fromString("00000000-0000-0000-0000-000000000003");
        double first = DeterministicNoise.signed(42, player, 1);
        assertEquals(first, DeterministicNoise.signed(42, player, 1));
        assertTrue(first >= -1.0 && first < 1.0);
        assertNotEquals(first, DeterministicNoise.signed(43, player, 1));
        assertNotEquals(first, DeterministicNoise.signed(42, player, 2));
    }
}
