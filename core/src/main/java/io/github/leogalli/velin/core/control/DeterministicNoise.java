package io.github.leogalli.velin.core.control;

import java.util.UUID;

/**
 * Deterministic signed noise derived from a tick index and player identity.
 *
 * <p>Physics and control code must not call {@code Math.random}. The same tick
 * and player always produce the same value so tests and replays stay stable.
 */
public final class DeterministicNoise {

    private DeterministicNoise() {
    }

    /**
     * Returns a deterministic value in {@code [-1, 1)}.
     *
     * @param tick simulation tick index
     * @param playerId player identity
     * @param salt domain separator
     * @return signed noise
     */
    public static double signed(int tick, UUID playerId, int salt) {
        long state = 0x9E3779B97F4A7C15L
                ^ (tick * 0xBF58476D1CE4E5B9L)
                ^ playerId.getMostSignificantBits()
                ^ Long.rotateLeft(playerId.getLeastSignificantBits(), 29)
                ^ salt;
        long mixed = mix(state);
        double unit = (mixed >>> 11) * 0x1.0p-53;
        return unit * 2.0 - 1.0;
    }

    private static long mix(long value) {
        long z = value + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
