package io.github.leogalli.velin.core.match;

import io.github.leogalli.velin.api.arena.RulesPreset;
import io.github.leogalli.velin.api.match.MatchFormat;
import io.github.leogalli.velin.api.match.RosterSlot;
import io.github.leogalli.velin.api.match.TacticalRole;
import io.github.leogalli.velin.api.match.TeamSide;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Balances queued players into two teams by rating and assigns tactical roles.
 */
public final class TeamBalancer {

    private TeamBalancer() {
    }

    /**
     * Player entry used for balancing.
     *
     * @param playerId player id
     * @param rating current rating
     * @param preferredRole selected role, or {@code null}
     * @param partyId party identity, or {@code null}
     */
    public record Entry(UUID playerId, int rating, TacticalRole preferredRole, UUID partyId) {

        /**
         * Rejects a null player id.
         */
        public Entry {
            Objects.requireNonNull(playerId, "playerId");
        }
    }

    /**
     * Resulting team rosters.
     *
     * @param teamA Team A slots
     * @param teamB Team B slots
     */
    public record Assignment(List<RosterSlot> teamA, List<RosterSlot> teamB) {

        /**
         * Copies roster lists.
         */
        public Assignment {
            teamA = List.copyOf(teamA);
            teamB = List.copyOf(teamB);
        }
    }

    /**
     * Balances players into teams and assigns roles.
     *
     * <p>Party members stay on the same team. Groups are placed greedily by
     * average rating into the team with the lower total rating. Goalkeepers are
     * chosen first from players who selected the goalkeeper role, then from
     * remaining players when the official rules preset requires a keeper.
     *
     * @param entries queued players
     * @param format match format
     * @param rulesPreset rules preset
     * @return team assignment
     */
    public static Assignment balance(List<Entry> entries, MatchFormat format, RulesPreset rulesPreset) {
        Objects.requireNonNull(entries, "entries");
        Objects.requireNonNull(format, "format");
        Objects.requireNonNull(rulesPreset, "rulesPreset");
        if (format == MatchFormat.FREE_PLAY) {
            List<RosterSlot> teamA = new ArrayList<>();
            for (Entry entry : entries) {
                TacticalRole role = entry.preferredRole() == null ? TacticalRole.FORWARD : entry.preferredRole();
                teamA.add(new RosterSlot(entry.playerId(), role));
            }
            return new Assignment(teamA, List.of());
        }
        int teamSize = format.playersPerTeam();
        if (entries.size() != teamSize * 2) {
            throw new IllegalArgumentException(
                    "Format " + format.id() + " needs " + (teamSize * 2) + " players, got " + entries.size());
        }
        List<Entry> sorted = new ArrayList<>(entries);
        sorted.sort(Comparator.comparingInt(Entry::rating).reversed().thenComparing(entry -> entry.playerId().toString()));
        Map<UUID, List<Entry>> groups = new LinkedHashMap<>();
        for (Entry entry : sorted) {
            UUID key = entry.partyId() == null ? entry.playerId() : entry.partyId();
            groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(entry);
        }
        List<List<Entry>> orderedGroups = new ArrayList<>(groups.values());
        // Larger groups are placed first so a party is never blocked by solo
        // players that already filled both rosters.
        orderedGroups.sort(Comparator.comparingInt((List<Entry> group) -> group.size())
                .reversed()
                .thenComparing(Comparator.comparingDouble((List<Entry> group) -> averageRating(group)).reversed()));
        List<Entry> teamAEntries = new ArrayList<>();
        List<Entry> teamBEntries = new ArrayList<>();
        long totalA = 0;
        long totalB = 0;
        for (List<Entry> group : orderedGroups) {
            long groupTotal = group.stream().mapToLong(Entry::rating).sum();
            boolean fitsA = teamAEntries.size() + group.size() <= teamSize;
            boolean fitsB = teamBEntries.size() + group.size() <= teamSize;
            boolean placeInA;
            if (fitsA && fitsB) {
                placeInA = totalA <= totalB;
            } else if (fitsA) {
                placeInA = true;
            } else if (fitsB) {
                placeInA = false;
            } else {
                throw new IllegalArgumentException("Cannot balance parties into team size " + teamSize);
            }
            if (placeInA) {
                teamAEntries.addAll(group);
                totalA += groupTotal;
            } else {
                teamBEntries.addAll(group);
                totalB += groupTotal;
            }
        }
        return new Assignment(
                assignRoles(teamAEntries, format, rulesPreset), assignRoles(teamBEntries, format, rulesPreset));
    }

    /**
     * Builds the roster for one side with role assignment.
     *
     * @param entries team entries sorted by rating descending
     * @param format format
     * @param rulesPreset rules preset
     * @return roster slots
     */
    public static List<RosterSlot> assignRoles(List<Entry> entries, MatchFormat format, RulesPreset rulesPreset) {
        EnumMap<TacticalRole, Integer> slots = roleSlots(format, rulesPreset);
        Map<UUID, TacticalRole> assigned = new HashMap<>();
        List<Entry> remaining = new ArrayList<>(entries);
        remaining.sort(Comparator.comparingInt(Entry::rating).reversed().thenComparing(entry -> entry.playerId().toString()));
        // Goalkeeper preference has priority over every outfield preference.
        for (Entry entry : new ArrayList<>(remaining)) {
            if (entry.preferredRole() == TacticalRole.GOALKEEPER && slots.getOrDefault(TacticalRole.GOALKEEPER, 0) > 0) {
                assigned.put(entry.playerId(), TacticalRole.GOALKEEPER);
                slots.merge(TacticalRole.GOALKEEPER, -1, Integer::sum);
                remaining.remove(entry);
            }
        }
        if (slots.getOrDefault(TacticalRole.GOALKEEPER, 0) > 0) {
            if (rulesPreset == RulesPreset.OFFICIAL && !remaining.isEmpty()) {
                Entry keeper = remaining.remove(remaining.size() - 1);
                assigned.put(keeper.playerId(), TacticalRole.GOALKEEPER);
                slots.merge(TacticalRole.GOALKEEPER, -1, Integer::sum);
            } else {
                // Arcade without a volunteer converts the keeper slot to an outfield slot.
                int extra = slots.remove(TacticalRole.GOALKEEPER);
                slots.merge(TacticalRole.MIDFIELDER, extra, Integer::sum);
            }
        }
        for (Entry entry : new ArrayList<>(remaining)) {
            TacticalRole preferred = entry.preferredRole();
            if (preferred != null && preferred != TacticalRole.GOALKEEPER
                    && slots.getOrDefault(preferred, 0) > 0) {
                assigned.put(entry.playerId(), preferred);
                slots.merge(preferred, -1, Integer::sum);
                remaining.remove(entry);
            }
        }
        for (TacticalRole role : new TacticalRole[] {
            TacticalRole.DEFENDER, TacticalRole.MIDFIELDER, TacticalRole.FORWARD, TacticalRole.GOALKEEPER
        }) {
            while (slots.getOrDefault(role, 0) > 0 && !remaining.isEmpty()) {
                Entry entry = remaining.remove(0);
                assigned.put(entry.playerId(), role);
                slots.merge(role, -1, Integer::sum);
            }
        }
        List<RosterSlot> roster = new ArrayList<>();
        for (Entry entry : entries) {
            TacticalRole role = assigned.get(entry.playerId());
            if (role == null) {
                role = entry.preferredRole() == null ? TacticalRole.FORWARD : entry.preferredRole();
            }
            roster.add(new RosterSlot(entry.playerId(), role));
        }
        return roster;
    }

    /**
     * Team-side roster helper for tests.
     *
     * @param side team side
     * @param entries entries
     * @param format format
     * @param rulesPreset rules preset
     * @return slots with the requested side
     */
    public static List<RosterSlot> assignRoles(TeamSide side, List<Entry> entries, MatchFormat format, RulesPreset rulesPreset) {
        Objects.requireNonNull(side, "side");
        return assignRoles(entries, format, rulesPreset);
    }

    private static EnumMap<TacticalRole, Integer> roleSlots(MatchFormat format, RulesPreset rulesPreset) {
        EnumMap<TacticalRole, Integer> slots = new EnumMap<>(TacticalRole.class);
        switch (format) {
            case ONE_V_ONE -> slots.put(TacticalRole.FORWARD, 1);
            case TWO_V_TWO -> {
                if (rulesPreset == RulesPreset.OFFICIAL) {
                    slots.put(TacticalRole.GOALKEEPER, 1);
                    slots.put(TacticalRole.FORWARD, 1);
                } else {
                    slots.put(TacticalRole.DEFENDER, 1);
                    slots.put(TacticalRole.FORWARD, 1);
                }
            }
            case THREE_V_THREE -> {
                if (rulesPreset == RulesPreset.OFFICIAL) {
                    slots.put(TacticalRole.GOALKEEPER, 1);
                    slots.put(TacticalRole.MIDFIELDER, 1);
                    slots.put(TacticalRole.FORWARD, 1);
                } else {
                    slots.put(TacticalRole.DEFENDER, 1);
                    slots.put(TacticalRole.MIDFIELDER, 1);
                    slots.put(TacticalRole.FORWARD, 1);
                }
            }
            case FIVE_V_FIVE -> {
                slots.put(TacticalRole.GOALKEEPER, 1);
                slots.put(TacticalRole.DEFENDER, 2);
                slots.put(TacticalRole.MIDFIELDER, 1);
                slots.put(TacticalRole.FORWARD, 1);
            }
            case SEVEN_V_SEVEN -> {
                slots.put(TacticalRole.GOALKEEPER, 1);
                slots.put(TacticalRole.DEFENDER, 2);
                slots.put(TacticalRole.MIDFIELDER, 2);
                slots.put(TacticalRole.FORWARD, 2);
            }
            case ELEVEN_V_ELEVEN -> {
                slots.put(TacticalRole.GOALKEEPER, 1);
                slots.put(TacticalRole.DEFENDER, 4);
                slots.put(TacticalRole.MIDFIELDER, 3);
                slots.put(TacticalRole.FORWARD, 3);
            }
            case FREE_PLAY -> slots.put(TacticalRole.FORWARD, 1);
            default -> throw new IllegalArgumentException("Unsupported format " + format);
        }
        return slots;
    }

    private static double averageRating(List<Entry> group) {
        long total = 0;
        for (Entry entry : group) {
            total += entry.rating();
        }
        return (double) total / group.size();
    }
}
