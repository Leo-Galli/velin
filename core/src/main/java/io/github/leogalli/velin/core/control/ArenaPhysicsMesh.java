package io.github.leogalli.velin.core.control;

import io.github.leogalli.velin.api.ball.SurfaceType;
import io.github.leogalli.velin.core.arena.Arena;
import io.github.leogalli.velin.core.arena.ArenaPoint;
import io.github.leogalli.velin.core.arena.GoalSpec;
import io.github.leogalli.velin.core.arena.PitchSpec;
import io.github.leogalli.velin.physics.ArenaCollisionMesh;
import io.github.leogalli.velin.physics.GoalFrame;
import io.github.leogalli.velin.physics.IntegratorSettings;
import io.github.leogalli.velin.physics.SurfaceMaterial;
import io.github.leogalli.velin.physics.Vec3;

/**
 * Converts a stored arena into the physics collision mesh and integrator settings.
 */
public final class ArenaPhysicsMesh {

    private ArenaPhysicsMesh() {
    }

    /**
     * Builds the collision mesh for an arena.
     *
     * @param arena stored arena
     * @return collision mesh
     */
    public static ArenaCollisionMesh mesh(Arena arena) {
        PitchSpec pitch = arena.pitch();
        ArenaPoint centre = pitch.centre();
        return new ArenaCollisionMesh(
                new Vec3(centre.x(), pitch.surfaceY(), centre.z()),
                pitch.lengthMetres(),
                pitch.widthMetres(),
                pitch.yawDegrees(),
                pitch.surfaceY(),
                surface(arena.surface()),
                arena.wallsEnabled(),
                frame(arena.negativeZGoal()),
                frame(arena.positiveZGoal()));
    }

    /**
     * Builds integrator settings for an arena.
     *
     * @param arena stored arena
     * @return integrator settings
     */
    public static IntegratorSettings settings(Arena arena) {
        io.github.leogalli.velin.physics.PhysicsPreset preset =
                io.github.leogalli.velin.physics.PhysicsPreset.valueOf(arena.physicsPreset().name());
        return preset.integratorSettings();
    }

    /**
     * Maps an API surface type to a physics surface material.
     *
     * @param surface API surface
     * @return physics surface
     */
    public static SurfaceMaterial surface(SurfaceType surface) {
        return SurfaceMaterial.valueOf(surface.name());
    }

    private static GoalFrame frame(GoalSpec goal) {
        return new GoalFrame(
                goal.widthMetres(), goal.heightMetres(), goal.depthMetres(), goal.postRadiusMetres());
    }
}
