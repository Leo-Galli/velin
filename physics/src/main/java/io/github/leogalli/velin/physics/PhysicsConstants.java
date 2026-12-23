package io.github.leogalli.velin.physics;

/**
 * FIFA Size 5 ball constants and the Realistic versus Fast Arcade tuning tables.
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

    /** Fast Arcade quadratic drag coefficient. */
    public static final double DRAG_COEFFICIENT_ARCADE = 0.20;

    /** Realistic Magnus scale. */
    public static final double MAGNUS_SCALE = 1.00;

    /** Fast Arcade Magnus scale. */
    public static final double MAGNUS_SCALE_ARCADE = 0.70;

    /** Cross-section {@code pi * r^2} in square metres. */
    public static final double CROSS_SECTION_M2 = Math.PI * RADIUS_M * RADIUS_M;

    /** Thin spherical-shell moment of inertia {@code (2/3) * m * r^2}. */
    public static final double MOMENT_OF_INERTIA = (2.0 / 3.0) * MASS_KG * RADIUS_M * RADIUS_M;

    /** Server tick duration in seconds. */
    public static final double TICK_SECONDS = 0.05;

    /** Default Realistic sub-steps per tick. */
    public static final int DEFAULT_SUB_STEPS = 6;

    /** Fast Arcade sub-steps per tick. */
    public static final int ARCADE_SUB_STEPS = 4;

    /** Lowest legal sub-step count. */
    public static final int MIN_SUB_STEPS = 4;

    /** Highest legal sub-step count. */
    public static final int MAX_SUB_STEPS = 8;

    /** Realistic linear speed cap in m/s. */
    public static final double MAX_LINEAR_SPEED = 40.0;

    /** Fast Arcade linear speed cap in m/s. */
    public static final double MAX_LINEAR_SPEED_ARCADE = 48.0;

    /** Realistic angular speed cap in rad/s. */
    public static final double MAX_ANGULAR_SPEED = 80.0;

    /** Fast Arcade angular speed cap in rad/s. */
    public static final double MAX_ANGULAR_SPEED_ARCADE = 90.0;

    /** Realistic air spin-decay rate in s^-1. */
    public static final double AIR_SPIN_DECAY = 0.15;

    /** Fast Arcade air spin-decay rate in s^-1. */
    public static final double AIR_SPIN_DECAY_ARCADE = 0.25;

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

    /** IFAB post and crossbar radius in metres. */
    public static final double POST_RADIUS_M = 0.06;

    /** Sphere-to-cylinder contact distance: ball radius plus post radius. */
    public static final double FRAME_CONTACT_M = RADIUS_M + POST_RADIUS_M;

    /** IFAB goal width between the inner post faces, in metres. */
    public static final double GOAL_WIDTH_M = 7.32;

    /** IFAB goal height from the pitch to the underside of the crossbar. */
    public static final double GOAL_HEIGHT_M = 2.44;

    /** Default net depth from the goal line to the back netting, in metres. */
    public static final double GOAL_DEPTH_M = 2.00;

    /** Post and crossbar bounce restitution. */
    public static final double FRAME_RESTITUTION = 0.75;

    /** Tangential friction applied at a post or crossbar contact. */
    public static final double FRAME_TANGENTIAL_FRICTION = 0.20;

    /** Realistic wall restitution. */
    public static final double WALL_RESTITUTION = 0.55;

    /** Fast Arcade wall restitution. */
    public static final double WALL_RESTITUTION_ARCADE = 0.70;

    /** Tangential friction applied at a wall contact. */
    public static final double WALL_TANGENTIAL_FRICTION = 0.12;

    /** Wall extrusion above the pitch, in metres. */
    public static final double WALL_HEIGHT_M = 8.0;

    /** Realistic per-sub-step net velocity retention. */
    public static final double NET_VELOCITY_RETENTION = 0.82;

    /** Fast Arcade per-sub-step net velocity retention. */
    public static final double NET_VELOCITY_RETENTION_ARCADE = 0.88;

    /** Net restoring spring constant in s^-2. */
    public static final double NET_SPRING = 18.0;

    /** Rest-point offset behind the goal line, in metres. */
    public static final double NET_REST_BEHIND_LINE_M = 0.40;

    /** Outside side-netting restitution. */
    public static final double SIDE_NET_RESTITUTION = 0.25;

    /** Horizontal mouth slack used by the goal-line test, in metres. */
    public static final double MOUTH_SLACK_M = 0.005;

    /** Ground slack used by the goal-line test, in metres. */
    public static final double GOAL_GROUND_SLACK_M = 0.02;

    /**
     * A trailing edge exactly on the line is not a goal. Distances at or below
     * this extra metre count as still on the line.
     */
    public static final double GOAL_LINE_EPSILON_M = 1.0e-9;

    /** Realistic close-control magnetism acceleration cap in m/s^2. */
    public static final double CLOSE_CONTROL_ACCEL = 28.0;

    /** Realistic sprint-dribble magnetism acceleration cap in m/s^2. */
    public static final double SPRINT_DRIBBLE_ACCEL = 18.0;

    private PhysicsConstants() {
    }
}
