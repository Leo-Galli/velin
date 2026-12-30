package io.github.leogalli.velin.core.match;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.leogalli.velin.api.arena.RulesPreset;
import io.github.leogalli.velin.api.match.MatchFormat;
import io.github.leogalli.velin.api.match.RosterSlot;
import io.github.leogalli.velin.api.match.TacticalRole;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class TeamBalancerTest {

    @Test
    void balancesTeamRatings() {
        List<TeamBalancer.Entry> entries = new ArrayList<>();
        int[] ratings = {1600, 1400, 1200, 1000};
        for (int index = 0; index < ratings.length; index++) {
            entries.add(new TeamBalancer.Entry(
                    new UUID(1L, index + 1L), ratings[index], null, null));
        }
        TeamBalancer.Assignment assignment = TeamBalancer.balance(entries, MatchFormat.TWO_V_TWO, RulesPreset.ARCADE);
        assertEquals(2, assignment.teamA().size());
        assertEquals(2, assignment.teamB().size());
        int sumA = sumRatings(assignment.teamA(), entries);
        int sumB = sumRatings(assignment.teamB(), entries);
        assertEquals(0, Math.abs(sumA - sumB), "Greedy rating balance must produce equal sums for these entries");
    }

    @Test
    void partyMembersStayOnSameTeam() {
        UUID partyLeader = new UUID(2L, 1L);
        UUID partyMember = new UUID(2L, 2L);
        UUID partyId = UUID.randomUUID();
        List<TeamBalancer.Entry> entries = List.of(
                new TeamBalancer.Entry(partyLeader, 2000, null, partyId),
                new TeamBalancer.Entry(partyMember, 900, null, partyId),
                new TeamBalancer.Entry(new UUID(2L, 3L), 1600, null, null),
                new TeamBalancer.Entry(new UUID(2L, 4L), 1500, null, null));
        TeamBalancer.Assignment assignment = TeamBalancer.balance(entries, MatchFormat.TWO_V_TWO, RulesPreset.ARCADE);
        boolean leaderA = contains(assignment.teamA(), partyLeader);
        assertEquals(leaderA, contains(assignment.teamA(), partyMember));
        assertEquals(!leaderA, contains(assignment.teamB(), partyMember));
    }

    @Test
    void goalkeeperPreferenceIsAssignedFirst() {
        List<TeamBalancer.Entry> entries = new ArrayList<>();
        entries.add(new TeamBalancer.Entry(new UUID(3L, 1L), 1000, TacticalRole.GOALKEEPER, null));
        for (int index = 2; index <= 10; index++) {
            entries.add(new TeamBalancer.Entry(new UUID(3L, index), 1000 + index, TacticalRole.FORWARD, null));
        }
        TeamBalancer.Assignment assignment = TeamBalancer.balance(entries, MatchFormat.FIVE_V_FIVE, RulesPreset.OFFICIAL);
        long keepers = countRole(assignment.teamA(), TacticalRole.GOALKEEPER)
                + countRole(assignment.teamB(), TacticalRole.GOALKEEPER);
        assertEquals(2, keepers);
        assertEquals(1, countRole(assignment.teamA(), TacticalRole.GOALKEEPER));
        assertEquals(1, countRole(assignment.teamB(), TacticalRole.GOALKEEPER));
    }

    @Test
    void officialRulesAssignsKeeperWhenNobodySelected() {
        List<TeamBalancer.Entry> entries = new ArrayList<>();
        for (int index = 1; index <= 10; index++) {
            entries.add(new TeamBalancer.Entry(new UUID(4L, index), 1000, TacticalRole.FORWARD, null));
        }
        TeamBalancer.Assignment official = TeamBalancer.balance(entries, MatchFormat.FIVE_V_FIVE, RulesPreset.OFFICIAL);
        assertEquals(1, countRole(official.teamA(), TacticalRole.GOALKEEPER));
        assertEquals(1, countRole(official.teamB(), TacticalRole.GOALKEEPER));
        TeamBalancer.Assignment arcade = TeamBalancer.balance(entries, MatchFormat.FIVE_V_FIVE, RulesPreset.ARCADE);
        assertEquals(0, countRole(arcade.teamA(), TacticalRole.GOALKEEPER));
        assertEquals(0, countRole(arcade.teamB(), TacticalRole.GOALKEEPER));
    }

    @Test
    void allFormatsFillCorrectRosterSizes() {
        Map<MatchFormat, Integer> sizes = Map.of(
                MatchFormat.ONE_V_ONE, 1,
                MatchFormat.TWO_V_TWO, 2,
                MatchFormat.THREE_V_THREE, 3,
                MatchFormat.FIVE_V_FIVE, 5,
                MatchFormat.SEVEN_V_SEVEN, 7,
                MatchFormat.ELEVEN_V_ELEVEN, 11);
        int playerSeed = 100;
        for (Map.Entry<MatchFormat, Integer> entry : sizes.entrySet()) {
            int teamSize = entry.getValue();
            List<TeamBalancer.Entry> entries = new ArrayList<>();
            for (int index = 0; index < teamSize * 2; index++) {
                entries.add(new TeamBalancer.Entry(new UUID(5L, ++playerSeed), 900 + index * 10, null, null));
            }
            TeamBalancer.Assignment assignment = TeamBalancer.balance(
                    entries, entry.getKey(), RulesPreset.OFFICIAL);
            assertEquals(teamSize, assignment.teamA().size(), entry.getKey().id());
            assertEquals(teamSize, assignment.teamB().size(), entry.getKey().id());
            assertTrue(countRole(assignment.teamA(), TacticalRole.GOALKEEPER)
                    <= (entry.getKey() == MatchFormat.ONE_V_ONE ? 0 : 1));
        }
    }

    @Test
    void freePlayKeepsEveryoneOnTeamA() {
        List<TeamBalancer.Entry> entries = List.of(
                new TeamBalancer.Entry(new UUID(6L, 1L), 1000, null, null),
                new TeamBalancer.Entry(new UUID(6L, 2L), 1000, TacticalRole.DEFENDER, null));
        TeamBalancer.Assignment assignment = TeamBalancer.balance(entries, MatchFormat.FREE_PLAY, RulesPreset.ARCADE);
        assertEquals(2, assignment.teamA().size());
        assertTrue(assignment.teamB().isEmpty());
        assertEquals(TacticalRole.DEFENDER, assignment.teamA().get(1).role());
    }

    private static int sumRatings(List<RosterSlot> roster, List<TeamBalancer.Entry> entries) {
        int total = 0;
        for (RosterSlot slot : roster) {
            total += entries.stream()
                    .filter(entry -> entry.playerId().equals(slot.playerId()))
                    .mapToInt(TeamBalancer.Entry::rating)
                    .findFirst()
                    .orElse(0);
        }
        return total;
    }

    private static boolean contains(List<RosterSlot> roster, UUID playerId) {
        return roster.stream().anyMatch(slot -> slot.playerId().equals(playerId));
    }

    private static long countRole(List<RosterSlot> roster, TacticalRole role) {
        return roster.stream().map(RosterSlot::role).filter(role::equals).count();
    }
}
