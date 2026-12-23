package io.github.leogalli.velin.core.arena;

import io.github.leogalli.velin.api.geom.Vector3;

/**
 * World-space point in metres.
 *
 * @param x X coordinate
 * @param y Y coordinate, world up
 * @param z Z coordinate
 */
public record ArenaPoint(double x, double y, double z) {

    /**
     * Rejects non-finite coordinates.
     */
    public ArenaPoint {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Arena point coordinates must be finite");
        }
    }

    /**
     * Converts to the public API vector type.
     *
     * @return vector with the same components
     */
    public Vector3 toVector() {
        return new Vector3(x, y, z);
    }

    /**
     * Creates a point from a public API vector.
     *
     * @param vector source vector
     * @return point
     */
    public static ArenaPoint of(Vector3 vector) {
        return new ArenaPoint(vector.x(), vector.y(), vector.z());
    }
}
