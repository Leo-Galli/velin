package io.github.leogalli.velin.core.arena;

/**
 * A labelled setup marker for a spawn, lobby, or camera.
 *
 * @param point world point
 * @param label role or camera label
 * @param layer owning layer
 * @param palette colour key
 */
public record VisualMarker(ArenaPoint point, String label, VisualLayer layer, String palette) {

    /**
     * Rejects nulls.
     */
    public VisualMarker {
        if (point == null || label == null || layer == null || palette == null) {
            throw new IllegalArgumentException("Visual marker fields must not be null");
        }
    }
}
