package io.github.leogalli.velin.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.api.arena.ArenaSnapshot;
import io.github.leogalli.velin.api.arena.PitchBounds;
import io.github.leogalli.velin.api.arena.ValidationStatus;
import io.github.leogalli.velin.api.ball.BallSnapshot;
import io.github.leogalli.velin.api.geom.Vector3;
import io.github.leogalli.velin.api.match.MatchFormat;
import io.github.leogalli.velin.api.match.MatchSnapshot;
import io.github.leogalli.velin.api.match.PlayerMatchStatsSnapshot;
import io.github.leogalli.velin.api.match.RosterSlot;
import io.github.leogalli.velin.api.match.Score;
import io.github.leogalli.velin.api.match.TacticalRole;
import io.github.leogalli.velin.api.match.TeamRoster;
import io.github.leogalli.velin.api.match.TeamSide;
import io.github.leogalli.velin.api.stats.EloSnapshot;
import io.github.leogalli.velin.api.stats.LeaderboardEntry;
import io.github.leogalli.velin.api.stats.LeaderboardMetric;
import io.github.leogalli.velin.api.stats.LeaderboardPage;
import io.github.leogalli.velin.api.stats.PlayerStatsSnapshot;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DtoImmutabilityTest {

    @Test
    void arenaSnapshotCopiesFormatsAndRejectsMutation() {
        Set<MatchFormat> formats = EnumSet.of(MatchFormat.FIVE_V_FIVE);
        ArenaSnapshot snapshot = Fixtures.arena(formats);
        formats.add(MatchFormat.ONE_V_ONE);
        assertEquals(Set.of(MatchFormat.FIVE_V_FIVE), snapshot.formats());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.formats().add(MatchFormat.FREE_PLAY));
        assertEquals(2, snapshot.goals().size());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.goals().clear());
    }

    @Test
    void matchSnapshotCopiesRostersAndStats() {
        List<RosterSlot> slots = new ArrayList<>();
        slots.add(new RosterSlot(Fixtures.PLAYER_A, TacticalRole.FORWARD));
        TeamRoster roster = new TeamRoster(TeamSide.TEAM_A, slots);
        slots.clear();
        assertEquals(1, roster.players().size());
        assertThrows(UnsupportedOperationException.class, () -> roster.players().clear());

        List<PlayerMatchStatsSnapshot> stats = new ArrayList<>();
        stats.add(new PlayerMatchStatsSnapshot(
                Fixtures.PLAYER_A, TeamSide.TEAM_A, TacticalRole.FORWARD, 1, 0, 0, 4));
        MatchSnapshot match = Fixtures.match(stats);
        stats.clear();
        assertEquals(1, match.playerStats().size());
        assertThrows(UnsupportedOperationException.class, () -> match.playerStats().clear());
    }

    @Test
    void validationStatusCopiesFailures() {
        List<String> failures = new ArrayList<>();
        failures.add("missing lobby");
        ValidationStatus status = ValidationStatus.failure(failures);
        failures.add("missing spawn");
        assertEquals(List.of("missing lobby"), status.failures());
        assertThrows(UnsupportedOperationException.class, () -> status.failures().add("extra"));
        assertTrue(ValidationStatus.success().valid());
        assertFalse(status.valid());
    }

    @Test
    void leaderboardPageCopiesEntries() {
        List<LeaderboardEntry> entries = new ArrayList<>();
        entries.add(new LeaderboardEntry(1, Fixtures.PLAYER_A, "Ada", 12.0));
        LeaderboardPage page = new LeaderboardPage(LeaderboardMetric.GOALS, 0, 10, 1, entries);
        entries.clear();
        assertEquals(1, page.entries().size());
        assertThrows(UnsupportedOperationException.class, () -> page.entries().clear());
    }

    @Test
    void recordsRejectInvalidValues() {
        assertThrows(IllegalArgumentException.class, () -> ArenaId.of("A"));
        assertThrows(IllegalArgumentException.class, () -> new Vector3(Double.NaN, 0.0, 0.0));
        assertThrows(
                IllegalArgumentException.class,
                () -> new PitchBounds(Vector3.ZERO, 40.0, 40.0, 0.0, 64.0));
        assertThrows(IllegalArgumentException.class, () -> new Score(-1, 0));
        assertThrows(
                IllegalArgumentException.class,
                () -> new EloSnapshot(Fixtures.PLAYER_A, 1000, -1));
        assertThrows(
                IllegalArgumentException.class,
                () -> new PlayerStatsSnapshot(
                        Fixtures.PLAYER_A,
                        "Ada",
                        0,
                        0,
                        0,
                        0,
                        0,
                        0,
                        0,
                        0,
                        0,
                        -1.0,
                        0.0,
                        1000));
        BallSnapshot ball = Fixtures.ball();
        assertEquals(0.11, ball.position().y());
        assertEquals(TeamSide.TEAM_A, Fixtures.match().teamA().side());
    }
}
