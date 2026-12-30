package io.github.leogalli.velin.core.control;

import io.github.leogalli.velin.api.event.KickType;
import io.github.leogalli.velin.physics.Vec3;

/**
 * Instantaneous velocity and spin change produced by a player contact.
 *
 * @param kickType public event kick type
 * @param velocity new ball velocity in m/s
 * @param spin new ball angular velocity in rad/s
 */
public record KickImpulse(KickType kickType, Vec3 velocity, Vec3 spin) {

    /**
     * Rejects nulls.
     */
    public KickImpulse {
        if (kickType == null || velocity == null || spin == null) {
            throw new IllegalArgumentException("Kick impulse fields must not be null");
        }
    }
}
