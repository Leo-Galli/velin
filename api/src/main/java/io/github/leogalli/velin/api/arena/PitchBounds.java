package io.github.leogalli.velin.api.arena;

import io.github.leogalli.velin.api.geom.Vector3;
import java.util.Objects;

/**
 * Immutable pitch rectangle in the arena local frame.
 *
 * <p>The origin is the centre spot on the playing surface. Length runs along
 * local {@code Z}. Width runs along local {@code X}. One Minecraft block equals
 * one metre.
 *
 * @param centre centre spot
 * @param lengthMetres touchline length, must be greater than width
 * @param widthMetres goal-line width
 * @param yawDegrees rotation of local {@code +Z} around world {@code Y}
 * @param surfaceY playing-surface height in metres
 */
public record PitchBounds(
        Vector3 centre,
        double lengthMetres,
        double widthMetres,
        double yawDegrees,
        double surfaceY) {

    /**
     * Validates pitch dimensions.
     */
    public PitchBounds {
        Objects.requireNonNull(centre, "centre");
        requirePositiveFinite(lengthMetres, "lengthMetres");
        requirePositiveFinite(widthMetres, "widthMetres");
        requireFinite(yawDegrees, "yawDegrees");
        requireFinite(surfaceY, "surfaceY");
        if (lengthMetres <= widthMetres) {
            throw new IllegalArgumentException("Pitch length must be greater than pitch width");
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
