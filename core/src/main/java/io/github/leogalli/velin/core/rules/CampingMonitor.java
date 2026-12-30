package io.github.leogalli.velin.core.rules;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Detects a non-goalkeeper who keeps the ball inside their own goal area.
 *
 * <p>A warning is issued after more than {@value #WARNING_SECONDS} seconds. If
 * the camping continues, the monitor reports an infringement on the next
 * second so Official Rules can award an indirect free kick.
 */
public final class CampingMonitor {

    /** Seconds inside the own goal area with the ball before a warning. */
    public static final int WARNING_SECONDS = 8;

    /** Seconds at which continued camping after the warning becomes an infringement. */
    public static final int INFRINGEMENT_SECONDS = 10;

    private final Map<UUID, CampingState> states = new HashMap<>();

    /**
     * Creates an empty camping monitor.
     */
    public CampingMonitor() {
    }

    /**
     * Updates camping state for one player for one second.
     *
     * @param playerId player id
     * @param goalkeeper {@code true} when the player is the goalkeeper
     * @param inOwnGoalAreaWithBall {@code true} when camping with the ball
     * @return camping status for this second
     */
    public CampingStatus tick(UUID playerId, boolean goalkeeper, boolean inOwnGoalAreaWithBall) {
        Objects.requireNonNull(playerId, "playerId");
        CampingState state = states.computeIfAbsent(playerId, key -> new CampingState());
        if (goalkeeper || !inOwnGoalAreaWithBall) {
            state.seconds = 0;
            state.warned = false;
            return CampingStatus.ACTIVE;
        }
        state.seconds++;
        if (!state.warned && state.seconds > WARNING_SECONDS) {
            state.warned = true;
            return CampingStatus.WARNING;
        }
        if (state.warned && state.seconds >= INFRINGEMENT_SECONDS) {
            return CampingStatus.INFRINGEMENT;
        }
        return CampingStatus.ACTIVE;
    }

    /**
     * Seconds spent camping for a player.
     *
     * @param playerId player id
     * @return seconds
     */
    public int campingSeconds(UUID playerId) {
        CampingState state = states.get(Objects.requireNonNull(playerId, "playerId"));
        return state == null ? 0 : state.seconds;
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

    private static final class CampingState {

        private int seconds;
        private boolean warned;
    }
}
