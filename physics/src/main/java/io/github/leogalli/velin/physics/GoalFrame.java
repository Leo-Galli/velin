package io.github.leogalli.velin.physics;

/**
 * Association-football goal dimensions used by collision and goal-line tests.
 *
 * @param widthMetres inner post-to-post width
 * @param heightMetres ground to underside of the crossbar
 * @param depthMetres mouth plane to net back plane
 * @param postRadiusMetres post and crossbar radius
 */
public record GoalFrame(double widthMetres, double heightMetres, double depthMetres, double postRadiusMetres) {

    /**
     * Validates goal dimensions.
     */
    public GoalFrame {
        requirePositive(widthMetres, "widthMetres");
        requirePositive(heightMetres, "heightMetres");
        requirePositive(depthMetres, "depthMetres");
        requirePositive(postRadiusMetres, "postRadiusMetres");
        if (depthMetres < 1.50) {
            throw new IllegalArgumentException("Goal depth must be at least 1.50 metres");
        }
    }

    /**
     * IFAB Law 1 goal with a 2.00 m net depth.
     *
     * @return canonical goal
     */
    public static GoalFrame ifab() {
        return new GoalFrame(
                PhysicsConstants.GOAL_WIDTH_M,
                PhysicsConstants.GOAL_HEIGHT_M,
                PhysicsConstants.GOAL_DEPTH_M,
                PhysicsConstants.POST_RADIUS_M);
    }

    /**
     * Half-width from the goal centre to an inner post face.
     *
     * @return {@code width / 2}
     */
    public double halfWidth() {
        return widthMetres * 0.5;
    }

    /**
     * Distance from the goal centre to a post cylinder axis.
     *
     * @return half-width plus post radius
     */
    public double postAxisOffset() {
        return halfWidth() + postRadiusMetres;
    }

    /**
     * Sphere-to-cylinder contact distance.
     *
     * @return ball radius plus post radius
     */
    public double contactDistance() {
        return PhysicsConstants.RADIUS_M + postRadiusMetres;
    }

    private static void requirePositive(double value, String name) {
        if (!Double.isFinite(value) || value <= 0.0) {
            throw new IllegalArgumentException(name + " must be positive and finite");
        }
    }
}
