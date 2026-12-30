package io.github.leogalli.velin.core.control;

import io.github.leogalli.velin.api.arena.RulesPreset;
import io.github.leogalli.velin.api.event.SaveType;
import io.github.leogalli.velin.physics.Vec3;
import java.util.UUID;

/**
 * Goalkeeper catch envelopes, dive, hold, punt, and hand throw.
 */
public final class GoalkeeperMath {

    /**
     * Catch envelope dimensions relative to the keeper's feet.
     *
     * @param horizontal horizontal reach in metres
     * @param vertical vertical reach in metres
     */
    public record Envelope(double horizontal, double vertical) {
    }

    private GoalkeeperMath() {
    }

    /**
     * Returns the catch envelope for outfield players or goalkeepers.
     *
     * @param goalkeeper {@code true} for a designated goalkeeper
     * @return envelope
     */
    public static Envelope envelope(boolean goalkeeper) {
        if (goalkeeper) {
            return new Envelope(
                    ControlTuning.KEEPER_CATCH_HORIZONTAL_M, ControlTuning.KEEPER_CATCH_VERTICAL_M);
        }
        return new Envelope(ControlTuning.OUTFIELD_CATCH_M, ControlTuning.OUTFIELD_CATCH_M);
    }

    /**
     * Tests whether a ball centre lies inside the catch envelope.
     *
     * @param ballCentre ball centre
     * @param keeperFeet keeper foot position
     * @param goalkeeper {@code true} for a designated goalkeeper
     * @param diving {@code true} while the keeper is diving
     * @param diveDirection horizontal dive direction, ignored when not diving
     * @return {@code true} when reachable
     */
    public static boolean inCatchEnvelope(
            Vec3 ballCentre, Vec3 keeperFeet, boolean goalkeeper, boolean diving, Vec3 diveDirection) {
        Envelope envelope = envelope(goalkeeper);
        Vec3 offset = ballCentre.subtract(keeperFeet);
        double vertical = offset.y();
        if (vertical < 0.0 || vertical > envelope.vertical()) {
            return false;
        }
        Vec3 horizontal = offset.horizontal();
        double horizontalDistance = horizontal.length();
        double horizontalLimit = envelope.horizontal();
        if (goalkeeper && diving && diveDirection != null) {
            Vec3 direction = diveDirection.horizontal().normalized();
            if (direction.lengthSquared() > 0.5) {
                double alongDive = horizontal.dot(direction);
                if (alongDive > 0.0) {
                    double perpendicular = horizontal.subtract(direction.scale(alongDive)).length();
                    horizontalLimit += ControlTuning.DIVE_CATCH_EXTENSION_M;
                    return perpendicular <= envelope.horizontal() && alongDive <= horizontalLimit;
                }
            }
        }
        return horizontalDistance <= horizontalLimit;
    }

    /**
     * Dive impulse in the given horizontal direction.
     *
     * @param direction horizontal direction
     * @return impulse in m/s
     */
    public static Vec3 diveVelocity(Vec3 direction) {
        Vec3 horizontal = direction == null ? Vec3.ZERO : direction.horizontal().normalized();
        if (horizontal.lengthSquared() < 0.5) {
            horizontal = new Vec3(1.0, 0.0, 0.0);
        }
        return horizontal
                .scale(ControlTuning.DIVE_HORIZONTAL_SPEED)
                .add(Vec3.UP.scale(ControlTuning.DIVE_UPWARD_SPEED));
    }

    /**
     * Dive direction from strafe and look.
     *
     * @param strafe lateral input, positive to the right
     * @param look player look vector
     * @return horizontal dive direction
     */
    public static Vec3 diveDirection(double strafe, Vec3 look) {
        Vec3 forward = look == null ? Vec3.ZERO : look.horizontal().normalized();
        if (forward.lengthSquared() < 0.5) {
            forward = new Vec3(0.0, 0.0, 1.0);
        }
        Vec3 right = Vec3.UP.cross(forward).normalized();
        double sign = strafe < 0.0 ? -1.0 : 1.0;
        return right.scale(sign);
    }

    /**
     * Dive duration in ticks.
     *
     * @return ticks
     */
    public static int diveDurationTicks() {
        return (int) Math.round(ControlTuning.DIVE_DURATION_SECONDS / 0.05);
    }

    /**
     * Dive cooldown in ticks.
     *
     * @return ticks
     */
    public static int diveCooldownTicks() {
        return (int) Math.round(ControlTuning.DIVE_COOLDOWN_SECONDS / 0.05);
    }

    /**
     * Save type for a contact inside the envelope.
     *
     * @param ballSpeed ball speed in m/s
     * @param faceAngleDegrees angle between keeper look and direction to the ball
     * @return catch when slow and facing, otherwise parry
     */
    public static SaveType saveType(double ballSpeed, double faceAngleDegrees) {
        if (ballSpeed < ControlTuning.CATCH_SPEED_LIMIT && faceAngleDegrees <= ControlTuning.KEEPER_FACING_DEGREES) {
            return SaveType.CATCH;
        }
        return SaveType.PARRY;
    }

    /**
     * Parry velocity with restitution and deterministic deflection.
     *
     * @param incoming incoming ball velocity
     * @param tick simulation tick
     * @param keeperId keeper identity
     * @return parried velocity in m/s
     */
    public static Vec3 parryVelocity(Vec3 incoming, int tick, UUID keeperId) {
        Vec3 base = incoming.scale(-ControlTuning.PARRY_RESTITUTION);
        double deflectScale = Math.max(1.0, incoming.length() * ControlTuning.PARRY_RESTITUTION * 0.35);
        Vec3 deflection = new Vec3(
                DeterministicNoise.signed(tick, keeperId, 11),
                Math.abs(DeterministicNoise.signed(tick, keeperId, 12)) * 0.5,
                DeterministicNoise.signed(tick, keeperId, 13));
        return base.add(deflection.scale(deflectScale));
    }

    /**
     * Returns whether the ball velocity points toward the defended goal.
     *
     * @param ballVelocity ball velocity
     * @param ballPosition ball position
     * @param defendedGoalCentre defended goal centre on the goal line
     * @return {@code true} when goal-bound
     */
    public static boolean ballTowardsGoal(Vec3 ballVelocity, Vec3 ballPosition, Vec3 defendedGoalCentre) {
        Vec3 toGoal = defendedGoalCentre.subtract(ballPosition);
        return ballVelocity.dot(toGoal) > 0.0;
    }

    /**
     * Hold limit in ticks.
     *
     * @param preset rules preset
     * @return ticks
     */
    public static int holdTicks(RulesPreset preset) {
        double seconds = preset == RulesPreset.OFFICIAL
                ? ControlTuning.OFFICIAL_HOLD_SECONDS
                : ControlTuning.ARCADE_HOLD_SECONDS;
        return (int) Math.round(seconds / 0.05);
    }

    /**
     * Punt velocity: {@code 26 m/s} at {@code 32} degrees along horizontal look.
     *
     * @param look player look vector
     * @return velocity in m/s
     */
    public static Vec3 puntVelocity(Vec3 look) {
        return elevatedVelocity(look, ControlTuning.PUNT_SPEED, ControlTuning.PUNT_ELEVATION_DEGREES);
    }

    /**
     * Hand throw velocity: {@code 16 m/s} with a flat arc along look.
     *
     * @param look player look vector
     * @return velocity in m/s
     */
    public static Vec3 handThrowVelocity(Vec3 look) {
        return elevatedVelocity(look, ControlTuning.THROW_SPEED, ControlTuning.THROW_ELEVATION_DEGREES);
    }

    private static Vec3 elevatedVelocity(Vec3 look, double speed, double elevationDegrees) {
        Vec3 safeLook = look == null ? new Vec3(0.0, 0.0, 1.0) : look;
        Vec3 horizontal = safeLook.horizontal().normalized();
        if (horizontal.lengthSquared() < 0.5) {
            horizontal = new Vec3(0.0, 0.0, 1.0);
        }
        double elevation = Math.toRadians(elevationDegrees);
        return horizontal
                .scale(speed * Math.cos(elevation))
                .add(Vec3.UP.scale(speed * Math.sin(elevation)));
    }
}
