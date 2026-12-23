package io.github.leogalli.velin.core.arena;

/**
 * Stored pitch rectangle. Length and width may be illegal so validation can fail closed.
 *
 * @param centre centre spot on the playing surface
 * @param lengthMetres touchline length along local Z
 * @param widthMetres goal-line width along local X
 * @param yawDegrees rotation of local {@code +Z} around world {@code Y}
 * @param surfaceY playing-surface height
 * @param invertedStoredBounds {@code true} when a stored min/max box had min greater than max
 */
public record PitchSpec(
        ArenaPoint centre,
        double lengthMetres,
        double widthMetres,
        double yawDegrees,
        double surfaceY,
        boolean invertedStoredBounds) {

    /**
     * Rejects a null centre.
     */
    public PitchSpec {
        if (centre == null) {
            throw new IllegalArgumentException("centre must not be null");
        }
    }

    /**
     * Half length.
     *
     * @return {@code length / 2}
     */
    public double halfLength() {
        return lengthMetres * 0.5;
    }

    /**
     * Half width.
     *
     * @return {@code width / 2}
     */
    public double halfWidth() {
        return widthMetres * 0.5;
    }
}
