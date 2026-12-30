package io.github.leogalli.velin.core.rules;

import io.github.leogalli.velin.core.arena.Arena;
import io.github.leogalli.velin.core.arena.ArenaPoint;
import io.github.leogalli.velin.core.arena.LocalFrame;

/**
 * Point in the arena local pitch frame in metres.
 *
 * <p>Origin is the centre spot on the playing surface, {@code +X} is the right
 * touchline when looking toward {@code +Z}, and {@code +Y} is up.
 *
 * @param x local X in metres
 * @param y local Y in metres above the surface
 * @param z local Z in metres
 */
public record PitchPoint(double x, double y, double z) {

    /**
     * Rejects non-finite coordinates.
     */
    public PitchPoint {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Pitch point coordinates must be finite");
        }
    }

    /**
     * Horizontal distance to another local point.
     *
     * @param other other point
     * @return planar distance in metres
     */
    public double horizontalDistanceTo(PitchPoint other) {
        return Math.hypot(x - other.x, z - other.z);
    }

    /**
     * Converts this local point into arena world space.
     *
     * @param arena arena owning the frame
     * @return world point
     */
    public ArenaPoint toWorld(Arena arena) {
        LocalFrame frame = new LocalFrame(arena.pitch());
        return frame.toWorld(new ArenaPoint(x, y, z));
    }
}
