package io.github.leogalli.velin.physics;

import java.util.Objects;

/**
 * Mutable ball simulation state.
 *
 * <p>The integrator advances this object in place. Callers that need an immutable
 * view must {@link #copy()} before the next tick.
 */
public final class BallState {

    private Vec3 position;
    private Vec3 velocity;
    private Vec3 angularVelocity;
    private Quat orientation;
    private SurfaceMaterial surface;
    private boolean inPlay;
    private boolean grounded;
    private boolean inNet;
    private GoalEnd netGoal;
    private double netEntryY;

    /**
     * Creates a ball with identity orientation.
     *
     * @param position centre in metres
     * @param velocity linear velocity in m/s
     * @param angularVelocity spin in rad/s
     * @param surface surface under the ball
     * @param inPlay in-play flag
     */
    public BallState(
            Vec3 position,
            Vec3 velocity,
            Vec3 angularVelocity,
            SurfaceMaterial surface,
            boolean inPlay) {
        this(position, velocity, angularVelocity, Quat.IDENTITY, surface, inPlay, false);
    }

    /**
     * Creates a fully specified ball.
     *
     * @param position centre in metres
     * @param velocity linear velocity in m/s
     * @param angularVelocity spin in rad/s
     * @param orientation visual orientation
     * @param surface surface under the ball
     * @param inPlay in-play flag
     * @param grounded {@code true} when the ball is resting or rolling on the pitch
     */
    public BallState(
            Vec3 position,
            Vec3 velocity,
            Vec3 angularVelocity,
            Quat orientation,
            SurfaceMaterial surface,
            boolean inPlay,
            boolean grounded) {
        this.position = Objects.requireNonNull(position, "position");
        this.velocity = Objects.requireNonNull(velocity, "velocity");
        this.angularVelocity = Objects.requireNonNull(angularVelocity, "angularVelocity");
        this.orientation = Objects.requireNonNull(orientation, "orientation").normalized();
        this.surface = Objects.requireNonNull(surface, "surface");
        this.inPlay = inPlay;
        this.grounded = grounded;
        this.inNet = false;
        this.netGoal = null;
        this.netEntryY = PhysicsConstants.RADIUS_M;
    }

    /**
     * Returns the ball centre.
     *
     * @return ball centre
     */
    public Vec3 position() {
        return position;
    }

    /**
     * Returns the linear velocity.
     *
     * @return linear velocity
     */
    public Vec3 velocity() {
        return velocity;
    }

    /**
     * Returns the angular velocity.
     *
     * @return angular velocity
     */
    public Vec3 angularVelocity() {
        return angularVelocity;
    }

    /**
     * Returns the visual orientation.
     *
     * @return visual orientation
     */
    public Quat orientation() {
        return orientation;
    }

    /**
     * Returns the current surface.
     *
     * @return current surface
     */
    public SurfaceMaterial surface() {
        return surface;
    }

    /**
     * Returns the in-play flag.
     *
     * @return in-play flag
     */
    public boolean inPlay() {
        return inPlay;
    }

    /**
     * Returns the grounded flag.
     *
     * @return grounded flag
     */
    public boolean grounded() {
        return grounded;
    }

    /**
     * Returns whether the ball is captured by a goal net.
     *
     * @return {@code true} while the ball is captured by a goal net
     */
    public boolean inNet() {
        return inNet;
    }

    /**
     * Returns the goal currently holding the ball, or {@code null}.
     *
     * @return net goal
     */
    public GoalEnd netGoal() {
        return netGoal;
    }

    /**
     * Returns the height at which the ball entered the net.
     *
     * @return entry height
     */
    public double netEntryY() {
        return netEntryY;
    }

    /**
     * Replaces the centre position.
     *
     * @param position new position
     */
    public void setPosition(Vec3 position) {
        this.position = Objects.requireNonNull(position, "position");
    }

    /**
     * Replaces linear velocity.
     *
     * @param velocity new velocity
     */
    public void setVelocity(Vec3 velocity) {
        this.velocity = Objects.requireNonNull(velocity, "velocity");
    }

    /**
     * Replaces angular velocity.
     *
     * @param angularVelocity new spin
     */
    public void setAngularVelocity(Vec3 angularVelocity) {
        this.angularVelocity = Objects.requireNonNull(angularVelocity, "angularVelocity");
    }

    /**
     * Replaces orientation after normalizing.
     *
     * @param orientation new orientation
     */
    public void setOrientation(Quat orientation) {
        this.orientation = Objects.requireNonNull(orientation, "orientation").normalized();
    }

    /**
     * Replaces the surface.
     *
     * @param surface new surface
     */
    public void setSurface(SurfaceMaterial surface) {
        this.surface = Objects.requireNonNull(surface, "surface");
    }

    /**
     * Sets the in-play flag.
     *
     * @param inPlay new flag
     */
    public void setInPlay(boolean inPlay) {
        this.inPlay = inPlay;
    }

    /**
     * Sets the grounded flag.
     *
     * @param grounded new flag
     */
    public void setGrounded(boolean grounded) {
        this.grounded = grounded;
    }

    /**
     * Sets the net-capture flag.
     *
     * @param inNet new flag
     */
    public void setInNet(boolean inNet) {
        this.inNet = inNet;
    }

    /**
     * Sets the goal that currently holds the ball.
     *
     * @param netGoal goal end, or {@code null}
     */
    public void setNetGoal(GoalEnd netGoal) {
        this.netGoal = netGoal;
    }

    /**
     * Sets the net entry height.
     *
     * @param netEntryY height in the current simulation frame
     */
    public void setNetEntryY(double netEntryY) {
        if (!Double.isFinite(netEntryY)) {
            throw new IllegalArgumentException("netEntryY must be finite");
        }
        this.netEntryY = netEntryY;
    }

    /**
     * Deep copy of the current state.
     *
     * @return independent copy
     */
    public BallState copy() {
        BallState copy = new BallState(
                position, velocity, angularVelocity, orientation, surface, inPlay, grounded);
        copy.inNet = inNet;
        copy.netGoal = netGoal;
        copy.netEntryY = netEntryY;
        return copy;
    }
}
