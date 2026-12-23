package io.github.leogalli.velin.core.arena;

import io.github.leogalli.velin.api.match.TacticalRole;
import java.util.List;
import java.util.Map;

/**
 * Team, spectator, and lobby spawn data.
 *
 * @param teamA Team A role slots
 * @param teamB Team B role slots
 * @param genericA generic Team A slots used by small formats
 * @param genericB generic Team B slots used by small formats
 * @param spectator spectator spawn poses
 * @param lobby lobby spawn
 * @param waitingRegion optional waiting region
 */
public record ArenaSpawns(
        Map<TacticalRole, Map<Integer, ArenaPose>> teamA,
        Map<TacticalRole, Map<Integer, ArenaPose>> teamB,
        Map<Integer, ArenaPose> genericA,
        Map<Integer, ArenaPose> genericB,
        List<ArenaPose> spectator,
        ArenaPose lobby,
        AxisBox waitingRegion) {

    /**
     * Copies collections and rejects a missing lobby.
     */
    public ArenaSpawns {
        if (teamA == null || teamB == null || genericA == null || genericB == null || spectator == null || lobby == null) {
            throw new IllegalArgumentException("Arena spawns must not contain nulls");
        }
        teamA = copyRoles(teamA);
        teamB = copyRoles(teamB);
        genericA = Map.copyOf(genericA);
        genericB = Map.copyOf(genericB);
        spectator = List.copyOf(spectator);
    }

    /**
     * Role map for a team side. Team A is {@code true}.
     *
     * @param teamASide {@code true} for Team A
     * @return role slots
     */
    public Map<TacticalRole, Map<Integer, ArenaPose>> team(boolean teamASide) {
        return teamASide ? teamA : teamB;
    }

    /**
     * Generic slots for a team side.
     *
     * @param teamASide {@code true} for Team A
     * @return generic slots
     */
    public Map<Integer, ArenaPose> generic(boolean teamASide) {
        return teamASide ? genericA : genericB;
    }

    private static Map<TacticalRole, Map<Integer, ArenaPose>> copyRoles(Map<TacticalRole, Map<Integer, ArenaPose>> source) {
        return source.entrySet().stream()
                .collect(java.util.stream.Collectors.toUnmodifiableMap(Map.Entry::getKey, entry -> Map.copyOf(entry.getValue())));
    }
}
