package io.github.leogalli.velin.core.arena;

/**
 * Stored goal geometry. Values may be illegal so the validator can report them.
 *
 * @param centre goal-line midpoint at ground level
 * @param facingYawDegrees outward yaw from the pitch into the net
 * @param widthMetres inner post-to-post width
 * @param heightMetres ground to underside of the crossbar
 * @param depthMetres mouth plane to net back plane
 * @param postRadiusMetres post and crossbar radius
 */
public record GoalSpec(
        ArenaPoint centre,
        double facingYawDegrees,
        double widthMetres,
        double heightMetres,
        double depthMetres,
        double postRadiusMetres) {

    /**
     * Rejects a null centre.
     */
    public GoalSpec {
        if (centre == null) {
            throw new IllegalArgumentException("centre must not be null");
        }
    }

    /**
     * Half of the inner width.
     *
     * @return {@code width / 2}
     */
    public double halfWidth() {
        return widthMetres * 0.5;
    }
}
