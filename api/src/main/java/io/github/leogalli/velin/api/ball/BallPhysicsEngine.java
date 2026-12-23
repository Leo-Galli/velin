package io.github.leogalli.velin.api.ball;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.api.geom.Vector3;
import java.util.Optional;

/**
 * Read-only access to the last published ball snapshot and the active physics preset.
 *
 * <p>Arbitrary callers must not mutate ball state. Player kicks, headers, tackles,
 * and goalkeeper contacts go through match controls. The only public mutation is
 * {@link #applyAdminImpulse(ArenaId, Vector3)}, reserved for training tools.
 */
public interface BallPhysicsEngine {

    /**
     * Returns the last published ball snapshot for an arena.
     *
     * @param arenaId arena identity
     * @return the snapshot, or empty if the arena has no live ball
     */
    Optional<BallSnapshot> snapshot(ArenaId arenaId);

    /**
     * Returns the physics preset currently used by an arena.
     *
     * @param arenaId arena identity
     * @return the preset, or empty if the arena is not loaded
     */
    Optional<PhysicsPreset> preset(ArenaId arenaId);

    /**
     * Applies an instantaneous linear impulse in newton-seconds.
     *
     * <p>Must be called on the arena region thread. Intended only for documented
     * training and admin tools.
     *
     * @param arenaId arena identity
     * @param impulseNewtonSeconds impulse vector
     */
    void applyAdminImpulse(ArenaId arenaId, Vector3 impulseNewtonSeconds);
}
