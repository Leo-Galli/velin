package io.github.leogalli.velin.core.control;

import io.github.leogalli.velin.physics.Vec3;

/**
 * Dribbling magnetism: a critically damped spring toward a point ahead of the
 * controlling player, capped by preset acceleration and relative speed.
 */
public final class DribbleMath {

    /**
     * Result of one magnetism evaluation.
     *
     * @param active {@code true} when magnetism applies this tick
     * @param sprint {@code true} for sprint dribble
     * @param acceleration acceleration to add to the ball in m/s^2
     * @param heavyTouch {@code true} when a sprint touch triggers the heavy-touch window
     */
    public record MagnetResult(boolean active, boolean sprint, Vec3 acceleration, boolean heavyTouch) {

        /** Inactive result. */
        public static final MagnetResult INACTIVE = new MagnetResult(false, false, Vec3.ZERO, false);
    }

    private DribbleMath() {
    }

    /**
     * Evaluates magnetism for the owning player.
     *
     * @param ballCentre ball centre
     * @param ballVelocity ball velocity
     * @param playerFeet player foot position
     * @param playerVelocity player velocity
     * @param look player look vector
     * @param charging {@code true} while charging a shot
     * @param sprinting {@code true} while sprinting
     * @param suppressed {@code true} during a heavy-touch suppression window
     * @param stamina stamina fraction in {@code [0, 1]}
     * @param closeAccel max close-control acceleration
     * @param sprintAccel max sprint-dribble acceleration
     * @return magnetism result
     */
    public static MagnetResult evaluate(
            Vec3 ballCentre,
            Vec3 ballVelocity,
            Vec3 playerFeet,
            Vec3 playerVelocity,
            Vec3 look,
            boolean charging,
            boolean sprinting,
            boolean suppressed,
            double stamina,
            double closeAccel,
            double sprintAccel) {
        if (charging || suppressed) {
            return MagnetResult.INACTIVE;
        }
        Vec3 toBall = ballCentre.subtract(playerFeet);
        double distance = toBall.length();
        Vec3 forward = forwardDirection(look, playerVelocity);
        boolean sprint = sprinting;
        if (sprint) {
            if (distance > ControlTuning.SPRINT_MAGNET_RANGE_M) {
                return MagnetResult.INACTIVE;
            }
        } else {
            if (distance > ControlTuning.CLOSE_MAGNET_RANGE_M) {
                return MagnetResult.INACTIVE;
            }
            if (KickMath.angleDegrees(look, toBall) > ControlTuning.CLOSE_MAGNET_ANGLE_DEGREES) {
                return MagnetResult.INACTIVE;
            }
        }
        Vec3 relativeVelocity = ballVelocity.subtract(playerVelocity);
        if (sprint) {
            double intoBall = relativeVelocity.dot(forward);
            if (intoBall > ControlTuning.HEAVY_TOUCH_SPEED && distance <= ControlTuning.SPRINT_MAGNET_RANGE_M) {
                return new MagnetResult(false, true, Vec3.ZERO, true);
            }
        }
        double targetDistance = sprint ? ControlTuning.SPRINT_MAGNET_TARGET_M : ControlTuning.CLOSE_MAGNET_TARGET_M;
        Vec3 target = new Vec3(
                playerFeet.x() + forward.x() * targetDistance,
                ballCentre.y(),
                playerFeet.z() + forward.z() * targetDistance);
        double stiffness = sprint ? ControlTuning.SPRINT_MAGNET_STIFFNESS : ControlTuning.CLOSE_MAGNET_STIFFNESS;
        // Critical damping uses c = 2 * sqrt(k) so the ball does not overshoot its target.
        double damping = 2.0 * Math.sqrt(stiffness);
        Vec3 acceleration = target
                .subtract(ballCentre)
                .scale(stiffness)
                .subtract(relativeVelocity.scale(damping));
        double cap = sprint ? sprintAccel : closeAccel;
        if (sprint && stamina < ControlTuning.LOW_STAMINA_FRACTION) {
            cap *= ControlTuning.LOW_STAMINA_MAGNET_SCALE;
        }
        return new MagnetResult(true, sprint, acceleration.clampLength(cap), false);
    }

    /**
     * Caps the ball speed relative to the player.
     *
     * @param ballVelocity current ball velocity
     * @param playerVelocity controlling player velocity
     * @param playerSpeed current player speed
     * @return velocity inside the documented relative cap
     */
    public static Vec3 capRelativeSpeed(Vec3 ballVelocity, Vec3 playerVelocity, double playerSpeed) {
        Vec3 relative = ballVelocity.subtract(playerVelocity);
        double maxRelative = playerSpeed + ControlTuning.MAGNET_SPEED_MARGIN;
        if (relative.length() <= maxRelative) {
            return ballVelocity;
        }
        return playerVelocity.add(relative.clampLength(maxRelative));
    }

    /**
     * Forward vector from look with movement fallback.
     *
     * @param look player look vector
     * @param velocity player velocity
     * @return horizontal unit vector
     */
    public static Vec3 forwardDirection(Vec3 look, Vec3 velocity) {
        Vec3 horizontal = look == null ? Vec3.ZERO : look.horizontal().normalized();
        if (horizontal.lengthSquared() < 0.5 && velocity != null) {
            horizontal = velocity.horizontal().normalized();
        }
        if (horizontal.lengthSquared() < 0.5) {
            return new Vec3(0.0, 0.0, 1.0);
        }
        return horizontal;
    }
}
