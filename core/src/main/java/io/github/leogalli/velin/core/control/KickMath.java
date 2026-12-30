package io.github.leogalli.velin.core.control;

import io.github.leogalli.velin.physics.Vec3;

/**
 * Charge-to-impulse mapping for shots and debug kicks.
 *
 * <p>Frame: {@code +Y} is up and right is {@code UP x forward}. For a ball
 * travelling toward {@code +Z} the right axis is {@code +X}. Topspin is a
 * positive spin around the right axis because {@code (+X) x (+Z) = -Y} pushes
 * the ball down. Backspin is negative around the right axis and lifts the ball.
 * Finesse sidespin is around {@code +Y}: a right-side sign curves the ball
 * toward the local right because {@code (+Y) x (+Z) = +X}.
 */
public final class KickMath {

    private KickMath() {
    }

    /**
     * Maps a charge fraction to power.
     *
     * @param charge charge fraction, clamped to {@code [0, 1]}
     * @return power in {@code [0.25, 1.0]}
     */
    public static double power(double charge) {
        double clamped = clamp(charge, 0.0, 1.0);
        return ControlTuning.MIN_POWER + (ControlTuning.MAX_POWER - ControlTuning.MIN_POWER) * clamped;
    }

    /**
     * Maps a hold duration to a charge fraction.
     *
     * @param heldSeconds time the kick button was held
     * @return charge fraction in {@code [0, 1]}
     */
    public static double chargeFraction(double heldSeconds) {
        if (!Double.isFinite(heldSeconds) || heldSeconds <= 0.0) {
            return 0.0;
        }
        return clamp(heldSeconds / ControlTuning.FULL_CHARGE_SECONDS, 0.0, 1.0);
    }

    /**
     * Builds a kick impulse from look direction and strafe.
     *
     * @param mode shot mode
     * @param charge charge fraction in {@code [0, 1]}
     * @param look player look vector
     * @param strafe lateral input, positive to the right
     * @return kick impulse
     */
    public static KickImpulse kick(ShotMode mode, double charge, Vec3 look, double strafe) {
        return kick(mode, charge, look, Vec3.ZERO, strafe);
    }

    /**
     * Builds a kick impulse from look, movement, and strafe.
     *
     * @param mode shot mode
     * @param charge charge fraction in {@code [0, 1]}
     * @param look player look vector
     * @param movement horizontal movement vector; used for finesse curve when strafe is zero
     * @param strafe lateral input, positive to the right
     * @return kick impulse
     */
    public static KickImpulse kick(ShotMode mode, double charge, Vec3 look, Vec3 movement, double strafe) {
        if (mode == null) {
            throw new IllegalArgumentException("mode must not be null");
        }
        Vec3 safeLook = finite(look, new Vec3(0.0, 0.0, 1.0));
        Vec3 safeMovement = finite(movement, Vec3.ZERO);
        double power = power(charge);
        Vec3 forward = flightDirection(mode, safeLook);
        Vec3 right = Vec3.UP.cross(forward).normalized();
        double speed = mode.fullSpeed() * power;
        double elevation = Math.toRadians(mode.elevationDegrees());
        Vec3 velocity = forward
                .scale(speed * Math.cos(elevation))
                .add(Vec3.UP.scale(speed * Math.sin(elevation)));
        double spinMagnitude = mode.fullSpin() * power;
        Vec3 spin = switch (mode.spinKind()) {
            case TOPSPIN -> right.scale(spinMagnitude);
            case BACKSPIN -> right.scale(-spinMagnitude);
            case SIDESPIN -> Vec3.UP.scale(curveSign(strafe, safeMovement, right) * spinMagnitude);
        };
        return new KickImpulse(mode.kickType(), velocity, spin);
    }

    /**
     * Checks whether a ball is in kick range and inside the kick cone.
     *
     * @param playerFeet player foot position
     * @param look player look vector
     * @param ballCentre ball centre
     * @return {@code true} when the kick can connect
     */
    public static boolean inKickRange(Vec3 playerFeet, Vec3 look, Vec3 ballCentre) {
        Vec3 toBall = ballCentre.subtract(playerFeet);
        if (toBall.length() > ControlTuning.KICK_RANGE_M) {
            return false;
        }
        return angleDegrees(look, toBall) <= ControlTuning.KICK_CONE_DEGREES;
    }

    /**
     * Angle between two vectors in degrees.
     *
     * @param first first vector
     * @param second second vector
     * @return angle in degrees, or {@code 180} when a vector is zero
     */
    public static double angleDegrees(Vec3 first, Vec3 second) {
        Vec3 a = first.normalized();
        Vec3 b = second.normalized();
        if (a.lengthSquared() < 0.5 || b.lengthSquared() < 0.5) {
            return 180.0;
        }
        double cosine = clamp(a.dot(b), -1.0, 1.0);
        return Math.toDegrees(Math.acos(cosine));
    }

    /**
     * Horizontal flight direction for a mode.
     *
     * @param mode shot mode
     * @param look normalized look vector
     * @return unit horizontal direction
     */
    static Vec3 flightDirection(ShotMode mode, Vec3 look) {
        Vec3 horizontal = fallbackForward(look.horizontal());
        if (mode == ShotMode.DRIVEN) {
            Vec3 blended = look.normalized()
                    .scale(ControlTuning.DRIVEN_LOOK_BLEND)
                    .add(horizontal.scale(ControlTuning.DRIVEN_HORIZONTAL_BLEND));
            Vec3 blendedHorizontal = blended.horizontal();
            if (blendedHorizontal.length() > 1.0e-9) {
                return blendedHorizontal.normalized();
            }
        }
        return horizontal;
    }

    /**
     * Finesse curve sign from strafe or lateral movement offset.
     *
     * @param strafe positive to the right
     * @param movement horizontal movement vector
     * @param right local right unit vector
     * @return negative for left curve, positive for right curve
     */
    static double curveSign(double strafe, Vec3 movement, Vec3 right) {
        if (Double.isFinite(strafe) && Math.abs(strafe) > 1.0e-6) {
            return Math.signum(strafe);
        }
        Vec3 horizontalMovement = movement.horizontal();
        if (horizontalMovement.length() < 1.0e-9) {
            return 0.0;
        }
        return Math.signum(horizontalMovement.normalized().dot(right));
    }

    private static Vec3 fallbackForward(Vec3 horizontal) {
        Vec3 normalized = horizontal.normalized();
        if (normalized.lengthSquared() < 0.5) {
            return new Vec3(0.0, 0.0, 1.0);
        }
        return normalized;
    }

    private static Vec3 finite(Vec3 value, Vec3 fallback) {
        return value == null ? fallback : value;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
