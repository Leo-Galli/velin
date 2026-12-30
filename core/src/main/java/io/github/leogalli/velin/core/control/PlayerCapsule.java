package io.github.leogalli.velin.core.control;

import io.github.leogalli.velin.physics.Vec3;

/**
 * Vertical player capsule used for lag-compensated sphere and capsule hit tests.
 *
 * @param feet foot position in metres
 * @param height capsule height in metres
 */
public record PlayerCapsule(Vec3 feet, double height) {

    /**
     * Validates position and height.
     */
    public PlayerCapsule {
        if (feet == null) {
            throw new IllegalArgumentException("feet must not be null");
        }
        if (!Double.isFinite(height) || height <= 0.0) {
            throw new IllegalArgumentException("height must be positive and finite");
        }
    }

    /**
     * Creates a standing or sneaking capsule.
     *
     * @param feet foot position
     * @param sneaking {@code true} when sneaking
     * @return capsule
     */
    public static PlayerCapsule of(Vec3 feet, boolean sneaking) {
        return new PlayerCapsule(
                feet,
                sneaking ? ControlTuning.CAPSULE_SNEAKING_HEIGHT_M : ControlTuning.CAPSULE_STANDING_HEIGHT_M);
    }

    /**
     * Closest point on the capsule axis segment to a point.
     *
     * @param point world point
     * @return closest point on the axis
     */
    public Vec3 closestAxisPoint(Vec3 point) {
        double y = Math.max(feet.y(), Math.min(feet.y() + height, point.y()));
        return new Vec3(feet.x(), y, feet.z());
    }

    /**
     * Distance from the capsule surface to a sphere centre, clamped at zero.
     *
     * @param sphereCentre sphere centre
     * @param sphereRadius sphere radius
     * @return distance between surfaces, zero when intersecting
     */
    public double surfaceDistance(Vec3 sphereCentre, double sphereRadius) {
        double axisDistance = sphereCentre.subtract(closestAxisPoint(sphereCentre)).length();
        return Math.max(0.0, axisDistance - ControlTuning.CAPSULE_RADIUS_M - sphereRadius);
    }

    /**
     * Tests sphere-capsule overlap.
     *
     * @param sphereCentre sphere centre
     * @param sphereRadius sphere radius
     * @return {@code true} when the sphere touches the capsule
     */
    public boolean intersectsSphere(Vec3 sphereCentre, double sphereRadius) {
        double axisDistance = sphereCentre.subtract(closestAxisPoint(sphereCentre)).length();
        return axisDistance <= ControlTuning.CAPSULE_RADIUS_M + sphereRadius;
    }
}
