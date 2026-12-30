package io.github.leogalli.velin.core.arena;

import io.github.leogalli.velin.api.match.TacticalRole;

/**
 * One required team spawn in wizard order.
 *
 * @param teamASide {@code true} for Team A
 * @param role tactical role, or {@code null} for a generic small-format slot
 * @param slot slot index
 */
public record SetupSpawnSlot(boolean teamASide, TacticalRole role, int slot) {

    /**
     * Human-readable prompt for the next required spawn.
     *
     * @return label
     */
    public String label() {
        String team = teamASide ? "Team A" : "Team B";
        String roleName = role == null ? "GENERIC" : role.name();
        return team + " " + roleName + " slot " + slot;
    }
}
