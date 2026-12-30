package io.github.leogalli.velin.core.match;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Temporary in-memory player ratings used for matchmaking balancing.
 *
 * <p>Ratings default to {@value #DEFAULT_RATING}. Persistent storage replaces
 * this source in a later module.
 */
public final class InMemoryRatings {

    /** Default rating for unrated players. */
    public static final int DEFAULT_RATING = 1000;

    private final Map<UUID, Integer> ratings = new ConcurrentHashMap<>();

    /**
     * Rating for a player.
     *
     * @param playerId player id
     * @return rating
     */
    public int ratingOf(UUID playerId) {
        return ratings.getOrDefault(Objects.requireNonNull(playerId, "playerId"), DEFAULT_RATING);
    }

    /**
     * Stores a rating for a player.
     *
     * @param playerId player id
     * @param rating rating
     */
    public void set(UUID playerId, int rating) {
        ratings.put(Objects.requireNonNull(playerId, "playerId"), rating);
    }
}
