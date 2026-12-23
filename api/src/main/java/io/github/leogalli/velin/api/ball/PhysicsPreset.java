package io.github.leogalli.velin.api.ball;

/**
 * Ball simulation preset.
 */
public enum PhysicsPreset {
    /** FIFA-like drag, Magnus scale, and six sub-steps per tick. */
    REALISTIC,
    /** Faster arcade flight with reduced drag and four sub-steps per tick. */
    FAST_ARCADE
}
