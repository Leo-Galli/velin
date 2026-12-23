package io.github.leogalli.velin.api.match;

import java.util.List;
import java.util.Objects;

/**
 * Immutable roster for one team.
 *
 * @param side team side
 * @param players unmodifiable player slots
 */
public record TeamRoster(TeamSide side, List<RosterSlot> players) {

    /**
     * Copies the player list.
     */
    public TeamRoster {
        Objects.requireNonNull(side, "side");
        Objects.requireNonNull(players, "players");
        players = List.copyOf(players);
    }
}
