package io.github.leogalli.velin.physics;

/**
 * FIFA Size 5 ball constants and the default Realistic integrator tuning.
 *
 * <p>Fast Arcade later reuses the same equations with a different constant table.
 * This module currently integrates the Realistic values, with a configurable
 * sub-step count from 4 to 8.
 */
public final class PhysicsConstants {

    /** Ball mass in kilograms. */
    public static final double MASS_KG = 0.430;

    /** Ball radius in metres. */
    public static final double RADIUS_M = 0.11;

    /** Downward gravitational acceleration in m/s^2. */
    public static final double GRAVITY = 9.81;

    /** Sea-level air density in kg/m^3. */
    public static final double AIR_DENSITY = 1.225;

    /** Realistic quadratic drag coefficient. */
    public static final double DRAG_COEFFICIENT = 0.25;

    /** Cross-section {@code pi * r^2} in square metres. */
    public static final double CROSS_SECTION_M2 = Math.PI * RADIUS_M * RADIUS_M;

    /** Server tick duration in seconds. */
    public static final double TICK_SECONDS = 0.05;

    /** Default Realistic sub-steps per tick. */
    public static final int DEFAULT_SUB_STEPS = 6;

    /** Lowest legal sub-step count. */
    public static final int MIN_SUB_STEPS = 4;

    /** Highest legal sub-step count. */
    public static final int MAX_SUB_STEPS = 8;

    /** Realistic linear speed cap in m/s. */
    public static final double MAX_LINEAR_SPEED = 40.0;

    /** Realistic angular speed cap in rad/s. */
    public static final double MAX_ANGULAR_SPEED = 80.0;

    /** Realistic air spin-decay rate in s^-1. */
    public static final double AIR_SPIN_DECAY = 0.15;

    /** Slip speed that separates sliding from rolling, in m/s. */
    public static final double SLIP_SPEED_THRESHOLD = 0.15;

    /** Post-bounce vertical speed that collapses into grounded rest, in m/s. */
    public static final double BOUNCE_SLEEP_SPEED = 0.35;

    /** Speed below which quadratic drag is treated as zero. */
    public static final double DRAG_SPEED_EPSILON = 1.0e-6;

    /**
     * Exponential rate that converts the surface spin-grip fraction into a
     * grounded coupling speed. A grip of 1.0 approaches rolling in a few ticks.
     */
    public static final double SPIN_GRIP_RATE = 24.0;

    private PhysicsConstants() {
    }
}
