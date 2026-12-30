package io.github.leogalli.velin.core.control;

/**
 * Numeric tuning for player and goalkeeper controls.
 *
 * <p>All values come from the controls specification. Integrating the values
 * in one place keeps the control math and its tests aligned.
 */
public final class ControlTuning {

    /** Charge time to reach full power, in seconds. */
    public static final double FULL_CHARGE_SECONDS = 0.85;

    /** Minimum power at zero charge. */
    public static final double MIN_POWER = 0.25;

    /** Maximum power at full charge. */
    public static final double MAX_POWER = 1.00;

    /** Maximum distance between player and ball for a kick, in metres. */
    public static final double KICK_RANGE_M = 1.35;

    /** Maximum angle between look direction and ball for a kick, in degrees. */
    public static final double KICK_CONE_DEGREES = 70.0;

    /** Driven shots blend this fraction of the look vector with the horizontal. */
    public static final double DRIVEN_LOOK_BLEND = 0.70;

    /** Driven shots blend this fraction of the horizontal vector with the look. */
    public static final double DRIVEN_HORIZONTAL_BLEND = 0.30;

    /** Close-control magnet range, in metres. */
    public static final double CLOSE_MAGNET_RANGE_M = 1.15;

    /** Close-control target distance ahead of the player, in metres. */
    public static final double CLOSE_MAGNET_TARGET_M = 0.55;

    /** Close-control look tolerance, in degrees. */
    public static final double CLOSE_MAGNET_ANGLE_DEGREES = 50.0;

    /** Close-control critically damped spring stiffness, in s^-2. */
    public static final double CLOSE_MAGNET_STIFFNESS = 90.0;

    /** Sprint-dribble magnet range, in metres. */
    public static final double SPRINT_MAGNET_RANGE_M = 1.60;

    /** Sprint-dribble target distance ahead of the player, in metres. */
    public static final double SPRINT_MAGNET_TARGET_M = 1.05;

    /** Sprint-dribble critically damped spring stiffness, in s^-2. */
    public static final double SPRINT_MAGNET_STIFFNESS = 60.0;

    /** Maximum relative ball speed above player speed while magnetized, in m/s. */
    public static final double MAGNET_SPEED_MARGIN = 1.20;

    /** Relative speed that triggers a heavy sprint touch, in m/s. */
    public static final double HEAVY_TOUCH_SPEED = 4.50;

    /** Heavy-touch magnetism suppression time, in seconds. */
    public static final double HEAVY_TOUCH_SECONDS = 0.25;

    /** Heavy-touch forward impulse, in m/s. */
    public static final double HEAVY_TOUCH_IMPULSE = 2.50;

    /** Stamina fraction below which sprint magnetism weakens. */
    public static final double LOW_STAMINA_FRACTION = 0.15;

    /** Sprint magnetism multiplier below the stamina threshold. */
    public static final double LOW_STAMINA_MAGNET_SCALE = 0.70;

    /** Volley height band above the feet, in metres. */
    public static final double VOLLEY_MIN_HEIGHT_M = 0.40;

    /** Volley maximum height above the feet, in metres. */
    public static final double VOLLEY_MAX_HEIGHT_M = 1.40;

    /** Volley timing window around ideal contact, in seconds. */
    public static final double VOLLEY_TIMING_WINDOW_SECONDS = 0.18;

    /** Power scale at perfect volley timing. */
    public static final double VOLLEY_PERFECT_SCALE = 0.95;

    /** Power scale at the edge of the volley timing window. */
    public static final double VOLLEY_EDGE_SCALE = 0.60;

    /** Half-volley window after the bounce, in seconds. */
    public static final double HALF_VOLLEY_WINDOW_SECONDS = 0.12;

    /** Half-volley maximum height above the feet, in metres. */
    public static final double HALF_VOLLEY_MAX_HEIGHT_M = 0.45;

    /** Half-volley full-charge speed, in m/s. */
    public static final double HALF_VOLLEY_SPEED = 20.0;

    /** Half-volley elevation, in degrees. */
    public static final double HALF_VOLLEY_ELEVATION_DEGREES = 8.0;

    /** Volley full-charge speed, in m/s. */
    public static final double VOLLEY_SPEED = 24.0;

    /** Volley elevation, in degrees. */
    public static final double VOLLEY_ELEVATION_DEGREES = 12.0;

    /** Header minimum height above the feet, in metres. */
    public static final double HEADER_MIN_HEIGHT_M = 1.40;

    /** Header maximum height above the feet, in metres. */
    public static final double HEADER_MAX_HEIGHT_M = 2.30;

    /** Header maximum angle between look and ball, in degrees. */
    public static final double HEADER_CONE_DEGREES = 35.0;

    /** Header forward speed along look, in m/s. */
    public static final double HEADER_SPEED = 14.0;

    /** Header small upward speed component, in m/s. */
    public static final double HEADER_LIFT = 1.50;

    /** Standing tackle range, in metres. */
    public static final double STANDING_TACKLE_RANGE_M = 1.50;

    /** Sliding tackle range, in metres. */
    public static final double SLIDING_TACKLE_RANGE_M = 2.10;

    /** Standing tackle cooldown, in seconds. */
    public static final double STANDING_TACKLE_COOLDOWN_SECONDS = 1.20;

    /** Sliding tackle cooldown, in seconds. */
    public static final double SLIDING_TACKLE_COOLDOWN_SECONDS = 2.40;

    /** Sliding tackle recovery window, in seconds. */
    public static final double SLIDING_RECOVERY_SECONDS = 0.70;

    /** Standing tackle knock speed, in m/s. */
    public static final double STANDING_TACKLE_KNOCK = 4.0;

    /** Sliding tackle knock speed, in m/s. */
    public static final double SLIDING_TACKLE_KNOCK = 6.5;

    /** Closing angle above which a challenge from behind is a foul, in degrees. */
    public static final double FOUL_FROM_BEHIND_DEGREES = 120.0;

    /** Maximum angle between tackler look and ball for a standing tackle. */
    public static final double TACKLE_FACING_DEGREES = 70.0;

    /** Outfield catch distance, in metres. */
    public static final double OUTFIELD_CATCH_M = 1.35;

    /** Goalkeeper horizontal catch distance, in metres. */
    public static final double KEEPER_CATCH_HORIZONTAL_M = 1.70;

    /** Goalkeeper vertical catch distance, in metres. */
    public static final double KEEPER_CATCH_VERTICAL_M = 2.20;

    /** Extra horizontal reach during a dive, in metres. */
    public static final double DIVE_CATCH_EXTENSION_M = 0.60;

    /** Dive horizontal impulse, in m/s. */
    public static final double DIVE_HORIZONTAL_SPEED = 7.5;

    /** Dive upward impulse, in m/s. */
    public static final double DIVE_UPWARD_SPEED = 3.2;

    /** Dive duration, in seconds. */
    public static final double DIVE_DURATION_SECONDS = 0.55;

    /** Dive cooldown, in seconds. */
    public static final double DIVE_COOLDOWN_SECONDS = 1.10;

    /** Ball speed below which a facing keeper catches instead of parrying, in m/s. */
    public static final double CATCH_SPEED_LIMIT = 24.0;

    /** Maximum angle between keeper look and ball for a clean catch, in degrees. */
    public static final double KEEPER_FACING_DEGREES = 80.0;

    /** Parry restitution for fast shots. */
    public static final double PARRY_RESTITUTION = 0.35;

    /** Official Rules hold limit, in seconds. */
    public static final double OFFICIAL_HOLD_SECONDS = 6.0;

    /** Arcade hold limit, in seconds. */
    public static final double ARCADE_HOLD_SECONDS = 4.0;

    /** Punt speed, in m/s. */
    public static final double PUNT_SPEED = 26.0;

    /** Punt elevation, in degrees. */
    public static final double PUNT_ELEVATION_DEGREES = 32.0;

    /** Hand throw speed, in m/s. */
    public static final double THROW_SPEED = 16.0;

    /** Hand throw elevation, in degrees. */
    public static final double THROW_ELEVATION_DEGREES = 3.0;

    /** Player capsule radius, in metres. */
    public static final double CAPSULE_RADIUS_M = 0.30;

    /** Standing capsule height, in metres. */
    public static final double CAPSULE_STANDING_HEIGHT_M = 1.80;

    /** Sneaking capsule height, in metres. */
    public static final double CAPSULE_SNEAKING_HEIGHT_M = 1.50;

    /** Maximum lag-compensation rewind, in milliseconds. */
    public static final double MAX_LAG_COMPENSATION_MS = 200.0;

    /** Physics tick length in milliseconds. */
    public static final double TICK_MILLIS = 50.0;

    /** Stamina cost per second of sprint dribble. */
    public static final double STAMINA_SPRINT_COST_PER_SECOND = 0.10;

    /** Stamina cost per slide tackle. */
    public static final double STAMINA_SLIDE_COST = 0.18;

    /** Stamina cost per dive. */
    public static final double STAMINA_DIVE_COST = 0.22;

    /** Stamina regeneration per second while walking. */
    public static final double STAMINA_REGEN_PER_SECOND = 0.12;

    private ControlTuning() {
    }
}
