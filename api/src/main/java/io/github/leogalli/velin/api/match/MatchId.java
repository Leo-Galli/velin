package io.github.leogalli.velin.api.match;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable match identity.
 *
 * @param value unique match UUID
 */
public record MatchId(UUID value) {

    /**
     * Rejects a null UUID.
     */
    public MatchId {
        Objects.requireNonNull(value, "value");
    }

    /**
     * Creates a match id from a UUID.
     *
     * @param value match UUID
     * @return the match id
     */
    public static MatchId of(UUID value) {
        return new MatchId(value);
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
