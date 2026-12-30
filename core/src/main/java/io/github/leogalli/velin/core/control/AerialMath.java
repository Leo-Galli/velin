package io.github.leogalli.velin.core.control;

import io.github.leogalli.velin.physics.Vec3;
import java.util.UUID;

/**
 * Volley, half-volley, and header timing windows and impulses.
 */
public final class AerialMath {

    /**
     * Volley timing outcome.
     *
     * @param inWindow {@code true} when the contact falls inside the timing window
     * @param scale power scale in {@code [0.60, 0.95]} when in window, {@code 0} otherwise
     * @param error deterministic velocity error in m/s
     */
    public record Timing(boolean inWindow, double scale, Vec3 error) {
    }

    private AerialMath() {
    }

    /**
     * Evaluates a volley contact timing offset.
     *
     * @param offsetSeconds signed time from ideal contact, in seconds
     * @param tick simulation tick index
     * @param playerId player identity
     * @return timing result
     */
    public static Timing volleyTiming(double offsetSeconds, int tick, UUID playerId) {
        double window = ControlTuning.VOLLEY_TIMING_WINDOW_SECONDS;
        double abs = Math.abs(offsetSeconds);
        if (!Double.isFinite(abs) || abs > window) {
            return new Timing(false, 0.0, Vec3.ZERO);
        }
        double fraction = abs / window;
        double scale = ControlTuning.VOLLEY_PERFECT_SCALE
                - (ControlTuning.VOLLEY_PERFECT_SCALE - ControlTuning.VOLLEY_EDGE_SCALE) * fraction;
        if (fraction == 0.0) {
            return new Timing(true, scale, Vec3.ZERO);
        }
        double jitter = 1.50 * fraction;
        Vec3 error = new Vec3(
                DeterministicNoise.signed(tick, playerId, 1) * jitter,
                DeterministicNoise.signed(tick, playerId, 2) * jitter * 0.5,
                DeterministicNoise.signed(tick, playerId, 3) * jitter);
        return new Timing(true, scale, error);
    }

    /**
     * Returns whether a volley contact is allowed.
     *
     * @param ballHeightAboveFeet ball centre height above the feet in metres
     * @param playerAirborneOrBallDescending {@code true} when the player left the ground or the ball is falling
     * @return {@code true} when eligible
     */
    public static boolean volleyEligible(double ballHeightAboveFeet, boolean playerAirborneOrBallDescending) {
        return playerAirborneOrBallDescending
                && ballHeightAboveFeet >= ControlTuning.VOLLEY_MIN_HEIGHT_M
                && ballHeightAboveFeet <= ControlTuning.VOLLEY_MAX_HEIGHT_M;
    }

    /**
     * Builds a scaled volley velocity along the look direction.
     *
     * @param look player look vector
     * @param scale power scale from {@link #volleyTiming}
     * @return velocity in m/s
     */
    public static Vec3 volleyVelocity(Vec3 look, double scale) {
        return elevatedVelocity(look, ControlTuning.VOLLEY_SPEED * scale, ControlTuning.VOLLEY_ELEVATION_DEGREES);
    }

    /**
     * Returns whether a half-volley contact is allowed.
     *
     * @param timeSinceBounce seconds since the last ground bounce
     * @param ballHeightAboveFeet ball centre height above the feet in metres
     * @return {@code true} when eligible
     */
    public static boolean halfVolleyEligible(double timeSinceBounce, double ballHeightAboveFeet) {
        return timeSinceBounce >= 0.0
                && timeSinceBounce <= ControlTuning.HALF_VOLLEY_WINDOW_SECONDS
                && ballHeightAboveFeet < ControlTuning.HALF_VOLLEY_MAX_HEIGHT_M;
    }

    /**
     * Builds a half-volley velocity along the look direction.
     *
     * @param look player look vector
     * @param charge charge fraction in {@code [0, 1]}
     * @return velocity in m/s
     */
    public static Vec3 halfVolleyVelocity(Vec3 look, double charge) {
        double speed = ControlTuning.HALF_VOLLEY_SPEED * KickMath.power(charge);
        return elevatedVelocity(look, speed, ControlTuning.HALF_VOLLEY_ELEVATION_DEGREES);
    }

    /**
     * Returns whether a header is allowed.
     *
     * @param jumping {@code true} when the player is jumping
     * @param ballHeightAboveFeet ball centre height above the feet in metres
     * @param angleDegrees angle between look direction and ball direction
     * @return {@code true} when the header connects
     */
    public static boolean headerEligible(boolean jumping, double ballHeightAboveFeet, double angleDegrees) {
        return jumping
                && ballHeightAboveFeet >= ControlTuning.HEADER_MIN_HEIGHT_M
                && ballHeightAboveFeet <= ControlTuning.HEADER_MAX_HEIGHT_M
                && angleDegrees <= ControlTuning.HEADER_CONE_DEGREES;
    }

    /**
     * Header velocity: {@code 14 m/s} along look plus a small upward component.
     *
     * @param look player look vector
     * @return velocity in m/s
     */
    public static Vec3 headerVelocity(Vec3 look) {
        Vec3 forward = look.normalized();
        if (forward.lengthSquared() < 0.5) {
            forward = new Vec3(0.0, 0.0, 1.0);
        }
        return forward.scale(ControlTuning.HEADER_SPEED).add(Vec3.UP.scale(ControlTuning.HEADER_LIFT));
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
