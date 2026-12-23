package io.github.leogalli.velin.api.arena;

import io.github.leogalli.velin.api.geom.Vector3;
import java.util.Objects;

/**
 * Immutable 3D association football goal volume.
 *
 * @param centre midpoint of the goal line at ground level
 * @param facingYawDegrees outward yaw from the pitch into the net
 * @param widthMetres inner post-to-post width
 * @param heightMetres ground to underside of the crossbar
 * @param depthMetres mouth plane to net back plane, minimum {@code 1.50}
 * @param postRadiusMetres post and crossbar radius
 */
public record GoalVolume(
        Vector3 centre,
        double facingYawDegrees,
        double widthMetres,
        double heightMetres,
        double depthMetres,
        double postRadiusMetres) {

    /**
     * Validates goal dimensions.
     */
    public GoalVolume {
        Objects.requireNonNull(centre, "centre");
        requireFinite(facingYawDegrees, "facingYawDegrees");
        requirePositiveFinite(widthMetres, "widthMetres");
        requirePositiveFinite(heightMetres, "heightMetres");
        requirePositiveFinite(depthMetres, "depthMetres");
        requirePositiveFinite(postRadiusMetres, "postRadiusMetres");
        if (depthMetres < 1.50) {
            throw new IllegalArgumentException("Goal depth must be at least 1.50 metres");
        }
    }

    private static void requirePositiveFinite(double value, String name) {
        requireFinite(value, name);
        if (value <= 0.0) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }

    private static void requireFinite(double value, String name) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(name + " must be finite");
        }
    }
}
