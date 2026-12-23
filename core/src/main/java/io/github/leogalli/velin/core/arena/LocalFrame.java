package io.github.leogalli.velin.core.arena;

/**
 * Converts between world space and the arena local pitch frame.
 *
 * <p>The yaw convention matches {@code ArenaCollisionMesh}: {@code yawDegrees}
 * rotates local {@code +Z} around world {@code +Y}.
 */
public final class LocalFrame {

    private final PitchSpec pitch;
    private final double cos;
    private final double sin;

    /**
     * Creates a frame for {@code pitch}.
     *
     * @param pitch stored pitch
     */
    public LocalFrame(PitchSpec pitch) {
        this.pitch = pitch;
        double yaw = Math.toRadians(pitch.yawDegrees());
        this.cos = Math.cos(yaw);
        this.sin = Math.sin(yaw);
    }

    /**
     * Converts a world point into local coordinates relative to the surface plane.
     *
     * @param world world point
     * @return local point
     */
    public ArenaPoint toLocal(ArenaPoint world) {
        double dx = world.x() - pitch.centre().x();
        double dz = world.z() - pitch.centre().z();
        return new ArenaPoint(dx * cos - dz * sin, world.y() - pitch.surfaceY(), dx * sin + dz * cos);
    }

    /**
     * Converts a local point into world space.
     *
     * @param local local point
     * @return world point
     */
    public ArenaPoint toWorld(ArenaPoint local) {
        return new ArenaPoint(
                pitch.centre().x() + local.x() * cos + local.z() * sin,
                pitch.surfaceY() + local.y(),
                pitch.centre().z() - local.x() * sin + local.z() * cos);
    }

    /**
     * Local goal-line Z of the given end.
     *
     * @param end goal end
     * @return {@code -halfLength} or {@code +halfLength}
     */
    public double goalLineZ(GoalEnd end) {
        return end == GoalEnd.NEGATIVE_Z ? -pitch.halfLength() : pitch.halfLength();
    }

    /**
     * Outward local Z sign into the net.
     *
     * @param end goal end
     * @return {@code -1} or {@code +1}
     */
    public double outwardSign(GoalEnd end) {
        return end == GoalEnd.NEGATIVE_Z ? -1.0 : 1.0;
    }

    /**
     * Expected outward facing yaw in world degrees.
     *
     * @param end goal end
     * @return world yaw
     */
    public double expectedFacingYaw(GoalEnd end) {
        return end == GoalEnd.NEGATIVE_Z ? pitch.yawDegrees() + 180.0 : pitch.yawDegrees();
    }
}
