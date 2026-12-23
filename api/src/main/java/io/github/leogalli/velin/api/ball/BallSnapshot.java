package io.github.leogalli.velin.api.ball;

import io.github.leogalli.velin.api.geom.Vector3;
import java.util.Objects;

/**
 * Immutable published ball state.
 *
 * @param position centre of the ball in metres
 * @param velocity linear velocity in metres per second
 * @param angularVelocity spin in radians per second
 * @param orientationX quaternion X
 * @param orientationY quaternion Y
 * @param orientationZ quaternion Z
 * @param orientationW quaternion W
 * @param surface surface currently under the ball
 * @param inPlay {@code true} while the ball is in play
 */
public record BallSnapshot(
        Vector3 position,
        Vector3 velocity,
        Vector3 angularVelocity,
        double orientationX,
        double orientationY,
        double orientationZ,
        double orientationW,
        SurfaceType surface,
        boolean inPlay) {

    /**
     * Validates vectors, surface, and quaternion components.
     */
    public BallSnapshot {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(velocity, "velocity");
        Objects.requireNonNull(angularVelocity, "angularVelocity");
        Objects.requireNonNull(surface, "surface");
        requireFinite(orientationX, "orientationX");
        requireFinite(orientationY, "orientationY");
        requireFinite(orientationZ, "orientationZ");
        requireFinite(orientationW, "orientationW");
    }

    /**
     * Snapshot with identity orientation.
     *
     * @param position centre of the ball
     * @param velocity linear velocity
     * @param angularVelocity spin
     * @param surface playing surface
     * @param inPlay in-play flag
     * @return the snapshot
     */
    public static BallSnapshot of(
            Vector3 position,
            Vector3 velocity,
            Vector3 angularVelocity,
            SurfaceType surface,
            boolean inPlay) {
        return new BallSnapshot(
                position, velocity, angularVelocity, 0.0, 0.0, 0.0, 1.0, surface, inPlay);
    }

    private static void requireFinite(double value, String name) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(name + " must be finite");
        }
    }
}
