package io.github.leogalli.velin.core.arena;

/**
 * Axis-aligned box that may be inverted so the validator can reject min greater than max.
 *
 * @param min first corner as stored
 * @param max opposite corner as stored
 */
public record AxisBox(ArenaPoint min, ArenaPoint max) {

    /**
     * Rejects null corners.
     */
    public AxisBox {
        if (min == null || max == null) {
            throw new IllegalArgumentException("Axis box corners must not be null");
        }
    }

    /**
     * Returns whether any stored minimum is greater than the matching maximum.
     *
     * @return {@code true} when the box is inverted
     */
    public boolean inverted() {
        return min.x() > max.x() || min.y() > max.y() || min.z() > max.z();
    }

    /**
     * Inclusive containment with a small metre slack.
     *
     * @param point query point
     * @param slackMetres allowed miss distance
     * @return {@code true} when the point lies inside the ordered box
     */
    public boolean contains(ArenaPoint point, double slackMetres) {
        if (inverted()) {
            return false;
        }
        return point.x() >= min.x() - slackMetres
                && point.x() <= max.x() + slackMetres
                && point.y() >= min.y() - slackMetres
                && point.y() <= max.y() + slackMetres
                && point.z() >= min.z() - slackMetres
                && point.z() <= max.z() + slackMetres;
    }

    /**
     * Ordered copy with component-wise minima and maxima.
     *
     * @return ordered box
     */
    public AxisBox ordered() {
        return new AxisBox(
                new ArenaPoint(Math.min(min.x(), max.x()), Math.min(min.y(), max.y()), Math.min(min.z(), max.z())),
                new ArenaPoint(Math.max(min.x(), max.x()), Math.max(min.y(), max.y()), Math.max(min.z(), max.z())));
    }
}
