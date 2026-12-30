package io.github.leogalli.velin.core.control;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Bounded pose history for lag-compensated capsule hit tests.
 *
 * <p>Poses are rewound by {@code min(ping, 200 ms)} rounded to ticks, never
 * beyond the stored history. Hit tests use the rewound capsule and leave the
 * live player position untouched.
 */
public final class LagCompensation {

    private static final int MAX_POSES = 24;

    private final Deque<TimedPose> history = new ArrayDeque<>();

    /**
     * Stored capsule pose at a simulation tick.
     *
     * @param tick simulation tick
     * @param capsule capsule pose
     */
    public record TimedPose(int tick, PlayerCapsule capsule) {

        /**
         * Rejects nulls.
         */
        public TimedPose {
            if (capsule == null) {
                throw new IllegalArgumentException("capsule must not be null");
            }
        }
    }

    /**
     * Rewind delay in ticks.
     *
     * @param pingMillis reported latency in milliseconds
     * @return delay in ticks, clamped to {@code 0..4}
     */
    public static int rewindTicks(int pingMillis) {
        double clamped = Math.max(0.0, Math.min(ControlTuning.MAX_LAG_COMPENSATION_MS, pingMillis));
        return (int) Math.round(clamped / ControlTuning.TICK_MILLIS);
    }

    /**
     * Records a pose at {@code tick}. Older poses beyond the bounded window drop off.
     *
     * @param tick simulation tick
     * @param capsule capsule pose
     */
    public void record(int tick, PlayerCapsule capsule) {
        if (!history.isEmpty() && history.peekLast().tick() > tick) {
            history.clear();
        }
        history.addLast(new TimedPose(tick, capsule));
        while (history.size() > MAX_POSES) {
            history.removeFirst();
        }
    }

    /**
     * Returns the rewound capsule for a hit test.
     *
     * @param currentTick current simulation tick
     * @param pingMillis reported latency in milliseconds
     * @return rewound capsule, or {@code null} when no pose is stored
     */
    public PlayerCapsule rewind(int currentTick, int pingMillis) {
        if (history.isEmpty()) {
            return null;
        }
        int targetTick = currentTick - rewindTicks(pingMillis);
        PlayerCapsule selected = history.peekFirst().capsule();
        for (TimedPose pose : history) {
            if (pose.tick() <= targetTick) {
                selected = pose.capsule();
            } else {
                break;
            }
        }
        return selected;
    }

    /**
     * Tests whether a lag-compensated capsule touches a sphere.
     *
     * @param currentTick current tick
     * @param pingMillis reported latency in milliseconds
     * @param sphereCentre sphere centre
     * @param sphereRadius sphere radius
     * @return {@code true} when the rewound capsule touches the sphere
     */
    public boolean touchesSphere(int currentTick, int pingMillis, io.github.leogalli.velin.physics.Vec3 sphereCentre, double sphereRadius) {
        PlayerCapsule capsule = rewind(currentTick, pingMillis);
        if (capsule == null) {
            return false;
        }
        return capsule.intersectsSphere(sphereCentre, sphereRadius);
    }

    /**
     * Number of stored poses.
     *
     * @return pose count
     */
    public int size() {
        return history.size();
    }
}
