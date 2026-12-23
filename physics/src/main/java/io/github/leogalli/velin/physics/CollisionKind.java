package io.github.leogalli.velin.physics;

/**
 * Contact types reported by one integrator tick.
 */
public enum CollisionKind {
    /** Pitch plane bounce or rest. */
    GROUND,
    /** Optional arena wall. */
    WALL,
    /** Goal post cylinder. */
    POST,
    /** Crossbar cylinder. */
    CROSSBAR,
    /** Interior net damping or interior net plane. */
    NET,
    /** Exterior side netting that did not enter through the mouth. */
    SIDE_NET
}
