package io.github.leogalli.velin.core.arena;

/**
 * World-space spawn or camera pose.
 *
 * @param point location in metres
 * @param yawDegrees horizontal facing
 * @param pitchDegrees vertical facing
 */
public record ArenaPose(ArenaPoint point, double yawDegrees, double pitchDegrees) {

    /**
     * Rejects non-finite angles.
     */
    public ArenaPose {
        if (point == null) {
            throw new IllegalArgumentException("point must not be null");
        }
        if (!Double.isFinite(yawDegrees) || !Double.isFinite(pitchDegrees)) {
            throw new IllegalArgumentException("Pose angles must be finite");
        }
    }

    /**
     * Creates a pose looking along {@code yawDegrees} with zero pitch.
     *
     * @param point location
     * @param yawDegrees horizontal facing
     * @return pose
     */
    public static ArenaPose of(ArenaPoint point, double yawDegrees) {
        return new ArenaPose(point, yawDegrees, 0.0);
    }
}
