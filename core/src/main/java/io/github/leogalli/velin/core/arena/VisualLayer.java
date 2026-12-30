package io.github.leogalli.velin.core.arena;

/**
 * Setup visualizer layers cycled by sneak-right click.
 */
public enum VisualLayer {
    /** Every layer. */
    ALL,
    /** Pitch outline, halfway line, touchlines, and goal lines. */
    PITCH,
    /** Goal posts, crossbar, net back, and net sides. */
    GOALS,
    /** Penalty areas and goal areas. */
    AREAS,
    /** Centre spot, centre circle, and corner arcs. */
    MARKINGS,
    /** Team role spawns. */
    SPAWNS,
    /** Spectator spawns, lobby, and celebration cameras. */
    CAMERAS
}
