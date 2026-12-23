package io.github.leogalli.velin.api.match;

import java.util.Objects;
import java.util.UUID;

/**
 * One player assignment on a team roster.
 *
 * @param playerId player UUID
 * @param role tactical role
 */
public record RosterSlot(UUID playerId, TacticalRole role) {

    /**
     * Rejects null identifiers.
     */
    public RosterSlot {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(role, "role");
    }
}
