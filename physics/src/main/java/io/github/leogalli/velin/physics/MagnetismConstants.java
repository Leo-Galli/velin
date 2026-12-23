package io.github.leogalli.velin.physics;

/**
 * Dribble-magnetism caps owned by the physics preset table.
 *
 * <p>The control loop that applies these springs lives outside this module.
 * Fast Arcade scales the Realistic caps by the linear-speed ratio {@code 48 / 40}
 * so a preset switch changes magnetism together with drag and restitution.
 *
 * @param closeControlMaxAccel close-control acceleration cap in m/s^2
 * @param sprintMaxAccel sprint-dribble acceleration cap in m/s^2
 */
public record MagnetismConstants(double closeControlMaxAccel, double sprintMaxAccel) {

    /**
     * Rejects non-positive acceleration caps.
     */
    public MagnetismConstants {
        if (!Double.isFinite(closeControlMaxAccel) || closeControlMaxAccel <= 0.0) {
            throw new IllegalArgumentException("closeControlMaxAccel must be positive and finite");
        }
        if (!Double.isFinite(sprintMaxAccel) || sprintMaxAccel <= 0.0) {
            throw new IllegalArgumentException("sprintMaxAccel must be positive and finite");
        }
    }
}
