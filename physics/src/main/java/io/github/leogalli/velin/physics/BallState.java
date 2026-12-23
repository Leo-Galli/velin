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
    }

    /**
     * @return ball centre
     */
    public Vec3 position() {
        return position;
    }

    /**
     * @return linear velocity
     */
    public Vec3 velocity() {
        return velocity;
    }

    /**
     * @return angular velocity
     */
    public Vec3 angularVelocity() {
        return angularVelocity;
    }

    /**
     * @return visual orientation
     */
    public Quat orientation() {
        return orientation;
    }

    /**
     * @return current surface
     */
    public SurfaceMaterial surface() {
        return surface;
    }

    /**
     * @return in-play flag
     */
    public boolean inPlay() {
        return inPlay;
    }

    /**
     * @return grounded flag
     */
    public boolean grounded() {
        return grounded;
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
     * Deep copy of the current state.
     *
     * @return independent copy
     */
    public BallState copy() {
        return new BallState(
                position, velocity, angularVelocity, orientation, surface, inPlay, grounded);
    }
}
