package io.github.leogalli.velin.core.rules;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Detects players with no movement and no look change during live play.
 *
 * <p>A player is warned after {@value #AFK_WARNING_SECONDS} seconds of inactivity
 * and becomes eligible for spectator transfer after
 * {@value #AFK_SPECTATOR_SECONDS} seconds.
 */
public final class ActivityMonitor {

    /** Seconds without movement before a warning. */
    public static final int AFK_WARNING_SECONDS = 20;

    /** Seconds without movement before a spectator move. */
    public static final int AFK_SPECTATOR_SECONDS = 30;

    private static final double POSITION_EPSILON_METRES = 0.05;
    private static final double LOOK_EPSILON_DEGREES = 1.0;

    private final Map<UUID, PlayerActivity> states = new HashMap<>();

    /**
     * Creates an empty activity monitor.
     */
    public ActivityMonitor() {
    }

    /**
     * Updates activity for one player for one second.
     *
     * @param playerId player id
     * @param x world X in metres
     * @param y world Y in metres
     * @param z world Z in metres
     * @param yaw look yaw in degrees
     * @param pitch look pitch in degrees
     * @param inPlay {@code true} while the match is in a live play phase
     * @return activity status for this second
     */
    public ActivityStatus tick(
            UUID playerId, double x, double y, double z, double yaw, double pitch, boolean inPlay) {
        Objects.requireNonNull(playerId, "playerId");
        PlayerActivity state = states.get(playerId);
        if (state == null) {
            states.put(playerId, new PlayerActivity(x, y, z, yaw, pitch));
            return ActivityStatus.ACTIVE;
        }
        boolean moved = Math.abs(x - state.x) > POSITION_EPSILON_METRES
                || Math.abs(y - state.y) > POSITION_EPSILON_METRES
                || Math.abs(z - state.z) > POSITION_EPSILON_METRES
                || Math.abs(yaw - state.yaw) > LOOK_EPSILON_DEGREES
                || Math.abs(pitch - state.pitch) > LOOK_EPSILON_DEGREES;
        state.x = x;
        state.y = y;
        state.z = z;
        state.yaw = yaw;
        state.pitch = pitch;
        if (!inPlay || moved) {
            state.idleSeconds = 0;
            return ActivityStatus.ACTIVE;
        }
        state.idleSeconds++;
        if (state.idleSeconds >= AFK_SPECTATOR_SECONDS) {
            return ActivityStatus.TIMEOUT;
        }
        if (state.idleSeconds == AFK_WARNING_SECONDS) {
            return ActivityStatus.WARNING;
        }
        return ActivityStatus.ACTIVE;
    }

    /**
     * Current idle seconds for a player.
     *
     * @param playerId player id
     * @return idle seconds
     */
    public int idleSeconds(UUID playerId) {
        PlayerActivity state = states.get(Objects.requireNonNull(playerId, "playerId"));
        return state == null ? 0 : state.idleSeconds;
    }

    /**
     * Removes tracked state for a player.
     *
     * @param playerId player id
     */
    public void remove(UUID playerId) {
        states.remove(Objects.requireNonNull(playerId, "playerId"));
    }

    /**
     * Clears all tracked players.
     */
    public void clear() {
        states.clear();
    }

    private static final class PlayerActivity {

        private double x;
        private double y;
        private double z;
        private double yaw;
        private double pitch;
        private int idleSeconds;

        private PlayerActivity(double x, double y, double z, double yaw, double pitch) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
        }
    }
}
