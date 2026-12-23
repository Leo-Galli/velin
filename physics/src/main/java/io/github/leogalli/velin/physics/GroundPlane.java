package io.github.leogalli.velin.physics;

import java.util.Objects;

/**
 * Infinite horizontal pitch plane used by ground bounce and friction.
 *
 * @param surfaceY world Y of the pitch surface
 * @param surface playing surface
 */
public record GroundPlane(double surfaceY, SurfaceMaterial surface) {

    /**
     * Validates the surface height and material.
     */
    public GroundPlane {
        if (!Double.isFinite(surfaceY)) {
            throw new IllegalArgumentException("surfaceY must be finite");
        }
        Objects.requireNonNull(surface, "surface");
    }

    /**
     * Grass pitch at {@code y = 0}.
     *
     * @return default ground
     */
    public static GroundPlane grassAtOrigin() {
        return new GroundPlane(0.0, SurfaceMaterial.GRASS);
    }

    /**
     * Ball-centre height at rest on this plane.
     *
     * @return {@code surfaceY + radius}
     */
    public double restHeight() {
        return surfaceY + PhysicsConstants.RADIUS_M;
    }
}
