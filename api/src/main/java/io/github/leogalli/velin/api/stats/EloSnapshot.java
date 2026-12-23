package io.github.leogalli.velin.api.stats;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable ELO snapshot for one player.
 *
 * @param playerId player UUID
 * @param rating current ELO rating
 * @param rankedMatches ranked matches already counted toward the K-factor
 */
public record EloSnapshot(UUID playerId, int rating, int rankedMatches) {

    /**
     * Rejects a null UUID and a negative match count.
     */
    public EloSnapshot {
        Objects.requireNonNull(playerId, "playerId");
        if (rankedMatches < 0) {
            throw new IllegalArgumentException("rankedMatches must not be negative");
        }
    }
}
