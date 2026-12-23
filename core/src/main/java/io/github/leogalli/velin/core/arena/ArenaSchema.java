package io.github.leogalli.velin.core.arena;

/**
 * Frozen schema version and IFAB / Arcade measurement constants.
 */
public final class ArenaSchema {

    /** Current on-disk schema version. */
    public static final int VERSION = 1;

    /** Geometry slack in metres for stored points versus computed markings. */
    public static final double SLACK_M = 0.05;

    /** Maximum playing-surface sample deviation in metres. */
    public static final double SURFACE_SLACK_M = 0.25;

    /** Minimum net depth in metres. */
    public static final double MIN_GOAL_DEPTH_M = 1.50;

    /** IFAB inner goal width. */
    public static final double IFAB_GOAL_WIDTH_M = 7.32;

    /** IFAB goal height. */
    public static final double IFAB_GOAL_HEIGHT_M = 2.44;

    /** IFAB post radius. */
    public static final double IFAB_POST_RADIUS_M = 0.06;

    /** Recommended net depth. */
    public static final double DEFAULT_GOAL_DEPTH_M = 2.00;

    /** IFAB penalty-area depth and extra width beyond each post. */
    public static final double PENALTY_AREA_M = 16.50;

    /** IFAB goal-area depth and extra width beyond each post. */
    public static final double GOAL_AREA_M = 5.50;

    /** IFAB penalty-mark distance from the goal-line midpoint. */
    public static final double PENALTY_MARK_M = 11.00;

    /** IFAB centre-circle and penalty-arc radius. */
    public static final double CENTRE_CIRCLE_M = 9.15;

    /** IFAB corner-arc radius. */
    public static final double CORNER_ARC_M = 1.00;

    /** Official Rules minimum touchline. */
    public static final double OFFICIAL_MIN_LENGTH_M = 90.0;

    /** Official Rules maximum touchline. */
    public static final double OFFICIAL_MAX_LENGTH_M = 120.0;

    /** Official Rules minimum goal line. */
    public static final double OFFICIAL_MIN_WIDTH_M = 45.0;

    /** Official Rules maximum goal line. */
    public static final double OFFICIAL_MAX_WIDTH_M = 90.0;

    /** Reference IFAB length used to scale Arcade markings. */
    public static final double REFERENCE_LENGTH_M = 105.0;

    /** Reference IFAB width used to scale Arcade markings. */
    public static final double REFERENCE_WIDTH_M = 68.0;

    /** Smallest Arcade goal width for 1v1 and 2v2. */
    public static final double MIN_SCALED_GOAL_WIDTH_M = 3.66;

    /** Smallest Arcade goal height for 1v1 and 2v2. */
    public static final double MIN_SCALED_GOAL_HEIGHT_M = 1.22;

    /** Goal line at or above this width may keep a full-size goal in Arcade. */
    public static final double FULL_GOAL_MIN_PITCH_WIDTH_M = 16.0;

    /** Facing slack in degrees. */
    public static final double FACING_SLACK_DEG = 5.0;

    private ArenaSchema() {
    }
}
