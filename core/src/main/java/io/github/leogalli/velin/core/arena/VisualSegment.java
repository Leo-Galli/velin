package io.github.leogalli.velin.core.arena;

/**
 * A particle line used by the setup visualizer.
 *
 * @param start first endpoint
 * @param end second endpoint
 * @param layer owning layer
 * @param palette colour key
 */
public record VisualSegment(ArenaPoint start, ArenaPoint end, VisualLayer layer, String palette) {

    /**
     * Rejects nulls.
     */
    public VisualSegment {
        if (start == null || end == null || layer == null || palette == null) {
            throw new IllegalArgumentException("Visual segment fields must not be null");
        }
    }
}
