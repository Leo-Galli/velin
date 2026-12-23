package io.github.leogalli.velin.physics;

import java.util.Objects;

/**
 * Arena collision mesh in world space.
 *
 * <p>The local pitch frame matches the arena spec: origin at the centre spot on
 * the playing surface, {@code +Z} toward the positive-Z goal, {@code +X} toward
 * the right touchline when looking from Team A toward Team B. {@code yawDegrees}
 * rotates local {@code +Z} around world {@code +Y}.
 *
 * @param centre centre spot
 * @param lengthMetres touchline length
 * @param widthMetres goal-line width
 * @param yawDegrees rotation of local {@code +Z} around world {@code Y}
 * @param surfaceY playing-surface height
 * @param surface playing surface
 * @param wallsEnabled {@code true} when the pitch rectangle extrudes into walls
 * @param negativeZGoal goal at local negative Z, or {@code null} when absent
 * @param positiveZGoal goal at local positive Z, or {@code null} when absent
 */
public record ArenaCollisionMesh(
        Vec3 centre,
        double lengthMetres,
        double widthMetres,
        double yawDegrees,
        double surfaceY,
        SurfaceMaterial surface,
        boolean wallsEnabled,
        GoalFrame negativeZGoal,
        GoalFrame positiveZGoal) {

    /**
     * Validates pitch dimensions.
     */
    public ArenaCollisionMesh {
        Objects.requireNonNull(centre, "centre");
        Objects.requireNonNull(surface, "surface");
        if (!Double.isFinite(lengthMetres) || lengthMetres <= 0.0) {
            throw new IllegalArgumentException("lengthMetres must be positive and finite");
        }
        if (!Double.isFinite(widthMetres) || widthMetres <= 0.0) {
            throw new IllegalArgumentException("widthMetres must be positive and finite");
        }
        if (lengthMetres <= widthMetres) {
            throw new IllegalArgumentException("Pitch length must be greater than pitch width");
        }
        if (!Double.isFinite(yawDegrees) || !Double.isFinite(surfaceY)) {
            throw new IllegalArgumentException("yawDegrees and surfaceY must be finite");
        }
    }

    /**
     * Infinite ground plane with no walls and no goals, used by isolated bounce tests.
     *
     * @param ground pitch plane
     * @return mesh
     */
    public static ArenaCollisionMesh groundOnly(GroundPlane ground) {
        Objects.requireNonNull(ground, "ground");
        return new ArenaCollisionMesh(
                Vec3.ZERO,
                105.0,
                68.0,
                0.0,
                ground.surfaceY(),
                ground.surface(),
                false,
                null,
                null);
    }

    /**
     * Axis-aligned IFAB pitch with two canonical goals and walls disabled.
     *
     * @return mesh
     */
    public static ArenaCollisionMesh ifabOpen() {
        return ifab(false);
    }

    /**
     * Axis-aligned IFAB pitch with two canonical goals.
     *
     * @param wallsEnabled wall flag
     * @return mesh
     */
    public static ArenaCollisionMesh ifab(boolean wallsEnabled) {
        GoalFrame goal = GoalFrame.ifab();
        return new ArenaCollisionMesh(
                Vec3.ZERO,
                105.0,
                68.0,
                0.0,
                0.0,
                SurfaceMaterial.GRASS,
                wallsEnabled,
                goal,
                goal);
    }

    /**
     * Ground plane matching this mesh.
     *
     * @return ground
     */
    public GroundPlane ground() {
        return new GroundPlane(surfaceY, surface);
    }

    /**
     * Half touchline length.
     *
     * @return {@code length / 2}
     */
    public double halfLength() {
        return lengthMetres * 0.5;
    }

    /**
     * Half goal-line width.
     *
     * @return {@code width / 2}
     */
    public double halfWidth() {
        return widthMetres * 0.5;
    }

    /**
     * Goal at the given end, or {@code null}.
     *
     * @param end goal end
     * @return frame or {@code null}
     */
    public GoalFrame goal(GoalEnd end) {
        return end == GoalEnd.NEGATIVE_Z ? negativeZGoal : positiveZGoal;
    }

    /**
     * Local goal-line Z of the given end.
     *
     * @param end goal end
     * @return {@code -halfLength} or {@code +halfLength}
     */
    public double goalLineZ(GoalEnd end) {
        return end == GoalEnd.NEGATIVE_Z ? -halfLength() : halfLength();
    }

    /**
     * Outward local Z sign into the net: {@code -1} or {@code +1}.
     *
     * @param end goal end
     * @return outward sign
     */
    public double outwardSign(GoalEnd end) {
        return end == GoalEnd.NEGATIVE_Z ? -1.0 : 1.0;
    }

    /**
     * Converts a world position into the local pitch frame.
     *
     * @param world world position
     * @return local position
     */
    public Vec3 toLocal(Vec3 world) {
        double yaw = Math.toRadians(yawDegrees);
        double cos = Math.cos(yaw);
        double sin = Math.sin(yaw);
        double dx = world.x() - centre.x();
        double dz = world.z() - centre.z();
        return new Vec3(dx * cos - dz * sin, world.y() - surfaceY, dx * sin + dz * cos);
    }

    /**
     * Converts a local position into world space.
     *
     * @param local local position
     * @return world position
     */
    public Vec3 toWorld(Vec3 local) {
        double yaw = Math.toRadians(yawDegrees);
        double cos = Math.cos(yaw);
        double sin = Math.sin(yaw);
        return new Vec3(
                centre.x() + local.x() * cos + local.z() * sin,
                surfaceY + local.y(),
                centre.z() - local.x() * sin + local.z() * cos);
    }

    /**
     * Rotates a world vector into the local pitch frame.
     *
     * @param world world vector
     * @return local vector
     */
    public Vec3 vectorToLocal(Vec3 world) {
        double yaw = Math.toRadians(yawDegrees);
        double cos = Math.cos(yaw);
        double sin = Math.sin(yaw);
        return new Vec3(world.x() * cos - world.z() * sin, world.y(), world.x() * sin + world.z() * cos);
    }

    /**
     * Rotates a local vector into world space.
     *
     * @param local local vector
     * @return world vector
     */
    public Vec3 vectorToWorld(Vec3 local) {
        double yaw = Math.toRadians(yawDegrees);
        double cos = Math.cos(yaw);
        double sin = Math.sin(yaw);
        return new Vec3(local.x() * cos + local.z() * sin, local.y(), -local.x() * sin + local.z() * cos);
    }
}
