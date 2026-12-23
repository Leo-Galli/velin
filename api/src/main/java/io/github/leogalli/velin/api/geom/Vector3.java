package io.github.leogalli.velin.api.geom;

/**
 * Immutable three-component vector in metres or metres per second.
 *
 * @param x X component
 * @param y Y component, world up
 * @param z Z component
 */
public record Vector3(double x, double y, double z) {

    /** Zero vector. */
    public static final Vector3 ZERO = new Vector3(0.0, 0.0, 0.0);

    /**
     * Rejects non-finite components.
     */
    public Vector3 {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Vector components must be finite");
        }
    }
}
