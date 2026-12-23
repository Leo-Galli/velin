package io.github.leogalli.velin.core.arena;

import io.github.leogalli.velin.api.arena.RulesPreset;
import io.github.leogalli.velin.api.match.MatchFormat;
import io.github.leogalli.velin.api.match.TacticalRole;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Required spawn slots for each enabled format and rules preset.
 */
public final class RoleSpawnRules {

    private RoleSpawnRules() {
    }

    /**
     * Collects missing-spawn failures for one team.
     *
     * @param arena arena
     * @param teamASide {@code true} for Team A
     * @return failure messages
     */
    public static List<String> failures(Arena arena, boolean teamASide) {
        List<String> failures = new ArrayList<>();
        String team = teamASide ? "Team A" : "Team B";
        for (MatchFormat format : arena.formats()) {
            failures.addAll(failuresForFormat(arena, teamASide, team, format));
        }
        return failures;
    }

    /**
     * Total spawn poses available to a team, including generic slots.
     *
     * @param spawns spawn data
     * @param teamASide {@code true} for Team A
     * @return slot count
     */
    public static int slotCount(ArenaSpawns spawns, boolean teamASide) {
        int count = spawns.generic(teamASide).size();
        for (Map<Integer, ArenaPose> slots : spawns.team(teamASide).values()) {
            count += slots.size();
        }
        return count;
    }

    private static List<String> failuresForFormat(Arena arena, boolean teamASide, String team, MatchFormat format) {
        List<String> failures = new ArrayList<>();
        ArenaSpawns spawns = arena.spawns();
        int slots = slotCount(spawns, teamASide);
        return switch (format) {
            case ONE_V_ONE -> {
                if (slots < 1) {
                    failures.add(team + " needs at least 1 spawn for 1v1");
                }
                yield failures;
            }
            case TWO_V_TWO -> {
                if (slots < 2) {
                    failures.add(team + " needs at least 2 spawns for 2v2");
                }
                if (countRole(spawns, teamASide, TacticalRole.GOALKEEPER) == 0
                        && outfieldCount(spawns, teamASide) < 1) {
                    failures.add(team + " needs at least 1 outfield spawn for 2v2");
                }
                yield failures;
            }
            case THREE_V_THREE -> {
                if (slots < 3) {
                    failures.add(team + " needs at least 3 spawns for 3v3");
                }
                yield failures;
            }
            case FIVE_V_FIVE -> {
                failures.addAll(requireRoles(spawns, teamASide, team, format, roles(1, 2, 1, 1)));
                if (arena.rulesPreset() == RulesPreset.OFFICIAL
                        && countRole(spawns, teamASide, TacticalRole.GOALKEEPER) < 1) {
                    failures.add(team + " needs a goalkeeper spawn for Official 5v5");
                }
                yield failures;
            }
            case SEVEN_V_SEVEN -> {
                failures.addAll(requireRoles(spawns, teamASide, team, format, roles(1, 2, 2, 2)));
                yield failures;
            }
            case ELEVEN_V_ELEVEN -> {
                failures.addAll(requireRoles(spawns, teamASide, team, format, roles(1, 4, 3, 3)));
                yield failures;
            }
            case FREE_PLAY -> {
                if (slots < 1) {
                    failures.add(team + " needs at least 1 spawn for Free-Play");
                }
                yield failures;
            }
        };
    }

    private static List<String> requireRoles(
            ArenaSpawns spawns, boolean teamASide, String team, MatchFormat format, Map<TacticalRole, Integer> required) {
        List<String> failures = new ArrayList<>();
        for (Map.Entry<TacticalRole, Integer> entry : required.entrySet()) {
            int have = countRole(spawns, teamASide, entry.getKey());
            if (have < entry.getValue()) {
                failures.add(team
                        + " needs "
                        + entry.getValue()
                        + " "
                        + entry.getKey().name()
                        + " spawn(s) for "
                        + format.id()
                        + ", found "
                        + have);
            }
        }
        return failures;
    }

    private static Map<TacticalRole, Integer> roles(int goalkeeper, int defender, int midfielder, int forward) {
        Map<TacticalRole, Integer> roles = new EnumMap<>(TacticalRole.class);
        roles.put(TacticalRole.GOALKEEPER, goalkeeper);
        roles.put(TacticalRole.DEFENDER, defender);
        roles.put(TacticalRole.MIDFIELDER, midfielder);
        roles.put(TacticalRole.FORWARD, forward);
        return roles;
    }

    private static int countRole(ArenaSpawns spawns, boolean teamASide, TacticalRole role) {
        Map<Integer, ArenaPose> slots = spawns.team(teamASide).get(role);
        return slots == null ? 0 : slots.size();
    }

    private static int outfieldCount(ArenaSpawns spawns, boolean teamASide) {
        return countRole(spawns, teamASide, TacticalRole.DEFENDER)
                + countRole(spawns, teamASide, TacticalRole.MIDFIELDER)
                + countRole(spawns, teamASide, TacticalRole.FORWARD)
                + spawns.generic(teamASide).size();
    }
}
