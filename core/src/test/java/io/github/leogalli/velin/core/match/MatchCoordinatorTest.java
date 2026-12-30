package io.github.leogalli.velin.core.match;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.api.arena.RulesPreset;
import io.github.leogalli.velin.api.match.MatchEndReason;
import io.github.leogalli.velin.api.match.MatchFormat;
import io.github.leogalli.velin.api.match.MatchPhase;
import io.github.leogalli.velin.api.match.TeamSide;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MatchCoordinatorTest {

    private static final ArenaId ARENA_A = ArenaId.of("arena_a");
    private static final ArenaId ARENA_B = ArenaId.of("arena_b");

    @Test
    void queueFillsMatchAndFiresStartAndEndEvents() {
        MatchCoordinator coordinator = coordinator(twoArenas(4), recordingSink(new RecordingSink()), new InMemoryRatings());
        UUID first = player(1);
        UUID second = player(2);
        assertTrue(coordinator.joinQueue(first, MatchFormat.ONE_V_ONE).accepted());
        assertEquals(1, coordinator.queuedCount(MatchFormat.ONE_V_ONE));
        assertTrue(coordinator.joinQueue(second, MatchFormat.ONE_V_ONE).accepted());
        assertEquals(0, coordinator.queuedCount(MatchFormat.ONE_V_ONE));
        assertTrue(coordinator.matchByPlayer(first).isPresent());
        assertEquals(MatchPhase.COUNTDOWN, coordinator.matchByPlayer(first).orElseThrow().phase());
        for (int tick = 0; tick < MatchCoordinator.COUNTDOWN_TICKS; tick++) {
            coordinator.tick();
        }
        assertEquals(MatchPhase.KICKOFF, coordinator.matchByPlayer(first).orElseThrow().phase());
        for (int tick = 0; tick < MatchCoordinator.KICKOFF_LOCK_TICKS; tick++) {
            coordinator.tick();
        }
        assertEquals(MatchPhase.IN_PLAY, coordinator.matchByPlayer(first).orElseThrow().phase());
        MatchActionResult ended = coordinator.endMatch(ARENA_A, MatchEndReason.FULL_TIME);
        assertTrue(ended.accepted());
        assertTrue(coordinator.matchByArena(ARENA_A).isEmpty());
        assertTrue(coordinator.matchByPlayer(first).isEmpty());
        assertEquals(1, coordinator.matches().isEmpty() ? 1 : 0);
    }

    @Test
    void eventsFiredOnRealLifecycle() {
        RecordingSink sink = new RecordingSink();
        MatchCoordinator coordinator = coordinator(twoArenas(4), recordingSink(sink), new InMemoryRatings());
        coordinator.joinQueue(player(1), MatchFormat.ONE_V_ONE);
        coordinator.joinQueue(player(2), MatchFormat.ONE_V_ONE);
        tick(coordinator, MatchCoordinator.COUNTDOWN_TICKS + MatchCoordinator.KICKOFF_LOCK_TICKS);
        assertEquals(1, sink.started);
        coordinator.endMatch(ARENA_A, MatchEndReason.ADMIN_STOP);
        assertEquals(1, sink.ended);
        assertEquals(MatchEndReason.ADMIN_STOP, sink.lastReason);
    }

    @Test
    void cancelledStartEventKeepsMatchFromLockingKickoff() {
        RecordingSink sink = new RecordingSink();
        sink.cancelStart = true;
        MatchCoordinator coordinator = coordinator(twoArenas(4), recordingSink(sink), new InMemoryRatings());
        coordinator.joinQueue(player(1), MatchFormat.ONE_V_ONE);
        coordinator.joinQueue(player(2), MatchFormat.ONE_V_ONE);
        tick(coordinator, MatchCoordinator.COUNTDOWN_TICKS);
        assertEquals(MatchPhase.COUNTDOWN, coordinator.matchByArena(ARENA_A).orElseThrow().phase());
        assertEquals(1, sink.startAttempts);
    }

    @Test
    void twoArenasKeepIsolatedBallEntitiesAndMatchState() {
        MatchCoordinator coordinator = coordinator(twoArenas(4), recordingSink(new RecordingSink()), new InMemoryRatings());
        for (int index = 1; index <= 4; index++) {
            assertTrue(coordinator.joinQueue(player(index), MatchFormat.ONE_V_ONE).accepted());
        }
        var matchA = coordinator.activeMatch(ARENA_A).orElseThrow();
        var matchB = coordinator.activeMatch(ARENA_B).orElseThrow();
        assertNotEquals(matchA.matchId(), matchB.matchId());
        assertEquals(ARENA_A, matchA.arenaId());
        assertEquals(ARENA_B, matchB.arenaId());
        assertTrue(matchA.participantIds().stream().noneMatch(id -> matchB.participantIds().contains(id)));
        tick(coordinator, MatchCoordinator.COUNTDOWN_TICKS + MatchCoordinator.KICKOFF_LOCK_TICKS);
        assertEquals(MatchPhase.IN_PLAY, matchA.phase());
        assertEquals(MatchPhase.IN_PLAY, matchB.phase());

        ArenaMatchEntities entities = new ArenaMatchEntities(new FakeRenderer());
        entities.spawn(ARENA_A, location(), ArenaMatchEntities.restingSnapshot(io.github.leogalli.velin.api.ball.SurfaceType.GRASS));
        entities.spawn(ARENA_B, location(), ArenaMatchEntities.restingSnapshot(io.github.leogalli.velin.api.ball.SurfaceType.GRASS));
        var displayA = entities.displayFor(ARENA_A).orElseThrow();
        var displayB = entities.displayFor(ARENA_B).orElseThrow();
        assertNotEquals(displayA.id(), displayB.id());
        assertTrue(entities.remove(ARENA_A));
        assertTrue(entities.displayFor(ARENA_A).isEmpty());
        assertTrue(entities.displayFor(ARENA_B).isPresent());

        UUID spectator = player(9);
        assertTrue(coordinator.spectate(spectator, ARENA_B).accepted());
        assertTrue(coordinator.endMatch(ARENA_A, MatchEndReason.ADMIN_STOP).accepted());
        assertTrue(coordinator.matchByArena(ARENA_A).isEmpty());
        assertEquals(MatchPhase.IN_PLAY, coordinator.matchByArena(ARENA_B).orElseThrow().phase());
        assertTrue(coordinator.matchByPlayer(player(3)).isPresent());
        assertTrue(coordinator.matchByPlayer(spectator).isPresent());
    }

    @Test
    void spectatorRespectsCapacityAndSingleArenaMembership() {
        MatchCoordinator coordinator = coordinator(twoArenas(1), recordingSink(new RecordingSink()), new InMemoryRatings());
        UUID first = player(1);
        UUID second = player(2);
        coordinator.joinQueue(first, MatchFormat.ONE_V_ONE);
        coordinator.joinQueue(second, MatchFormat.ONE_V_ONE);
        UUID spectatorOne = player(10);
        UUID spectatorTwo = player(11);
        assertTrue(coordinator.spectate(spectatorOne, ARENA_A).accepted());
        assertFalse(coordinator.spectate(spectatorTwo, ARENA_A).accepted());
        assertFalse(coordinator.spectate(first, ARENA_A).accepted());
        assertFalse(coordinator.joinQueue(spectatorOne, MatchFormat.ONE_V_ONE).accepted());
        assertTrue(coordinator.leave(spectatorOne).accepted());
        assertTrue(coordinator.spectate(spectatorTwo, ARENA_A).accepted());
    }

    @Test
    void partyQueuesTogetherAndOversizedPartyIsRejected() {
        MatchCoordinator coordinator = coordinator(twoArenas(4), recordingSink(new RecordingSink()), new InMemoryRatings());
        UUID leader = player(1);
        UUID member = player(2);
        coordinator.parties().create(leader);
        coordinator.parties().join(leader, member);
        assertFalse(coordinator.joinQueue(member, MatchFormat.TWO_V_TWO).accepted(), "Only leader may queue party");
        assertTrue(coordinator.joinQueue(leader, MatchFormat.TWO_V_TWO).accepted());
        assertEquals(2, coordinator.queuedCount(MatchFormat.TWO_V_TWO));
        assertTrue(coordinator.joinQueue(player(3), MatchFormat.TWO_V_TWO).accepted());
        assertTrue(coordinator.joinQueue(player(4), MatchFormat.TWO_V_TWO).accepted());
        var match = coordinator.activeMatch(ARENA_A).orElseThrow();
        assertEquals(match.teamOf(leader), match.teamOf(member));

        UUID bigLeader = player(20);
        coordinator.parties().create(bigLeader);
        coordinator.parties().join(bigLeader, player(21));
        coordinator.parties().join(bigLeader, player(22));
        MatchActionResult result = coordinator.joinQueue(bigLeader, MatchFormat.TWO_V_TWO);
        assertFalse(result.accepted());
        assertTrue(result.message().toLowerCase().contains("party"));
    }

    @Test
    void disconnectReservesSlotForFortyFiveSeconds() {
        RecordingSink sink = new RecordingSink();
        MatchCoordinator coordinator = coordinator(twoArenas(4), recordingSink(sink), new InMemoryRatings());
        UUID first = player(1);
        UUID second = player(2);
        coordinator.joinQueue(first, MatchFormat.ONE_V_ONE);
        coordinator.joinQueue(second, MatchFormat.ONE_V_ONE);
        tick(coordinator, MatchCoordinator.COUNTDOWN_TICKS + MatchCoordinator.KICKOFF_LOCK_TICKS);
        coordinator.disconnect(first);
        assertTrue(coordinator.isReserved(first));
        assertEquals(MatchCoordinator.RECONNECT_WINDOW_TICKS, coordinator.reserveTicksRemaining(first));
        assertEquals(MatchPhase.IN_PLAY, coordinator.matchByArena(ARENA_A).orElseThrow().phase());
        assertTrue(coordinator.reconnect(first).accepted());
        assertFalse(coordinator.isReserved(first));
        assertEquals(2, coordinator.activeMatch(ARENA_A).orElseThrow().participantIds().size());
        assertEquals(TeamSide.TEAM_A, coordinator.activeMatch(ARENA_A).orElseThrow().teamOf(first).orElseThrow());

        coordinator.disconnect(first);
        tick(coordinator, MatchCoordinator.RECONNECT_WINDOW_TICKS);
        assertFalse(coordinator.isReserved(first));
        assertFalse(coordinator.reconnect(first).accepted());
        assertTrue(coordinator.matchByArena(ARENA_A).isEmpty());
        assertEquals(MatchEndReason.ABANDONED, sink.lastReason);
    }

    @Test
    void leavingCountdownReturnsMatchToWaiting() {
        MatchCoordinator coordinator = coordinator(twoArenas(4), recordingSink(new RecordingSink()), new InMemoryRatings());
        UUID first = player(1);
        UUID second = player(2);
        coordinator.joinQueue(first, MatchFormat.ONE_V_ONE);
        coordinator.joinQueue(second, MatchFormat.ONE_V_ONE);
        assertEquals(MatchPhase.COUNTDOWN, coordinator.matchByArena(ARENA_A).orElseThrow().phase());
        assertTrue(coordinator.leave(second).accepted());
        assertEquals(MatchPhase.WAITING, coordinator.matchByArena(ARENA_A).orElseThrow().phase());
        assertTrue(coordinator.leave(first).accepted());
        assertTrue(coordinator.matchByArena(ARENA_A).isEmpty());
    }

    @Test
    void freePlayStartsImmediatelyForOnePlayer() {
        MatchArenaView arena = new MatchArenaView(
                ARENA_A, true, true, Set.of(MatchFormat.FREE_PLAY), RulesPreset.ARCADE, 4);
        MatchCoordinator coordinator = coordinator(List.of(arena), recordingSink(new RecordingSink()), new InMemoryRatings());
        UUID solo = player(1);
        MatchActionResult result = coordinator.quickJoin(solo);
        assertTrue(result.accepted());
        assertTrue(coordinator.matchByPlayer(solo).isPresent());
        assertEquals(MatchFormat.FREE_PLAY, coordinator.matchByPlayer(solo).orElseThrow().format());
        assertEquals(MatchPhase.COUNTDOWN, coordinator.matchByArena(ARENA_A).orElseThrow().phase());
    }

    @Test
    void shutdownEndsEveryMatchAndClearsState() {
        RecordingSink sink = new RecordingSink();
        MatchCoordinator coordinator = coordinator(twoArenas(4), recordingSink(sink), new InMemoryRatings());
        for (int index = 1; index <= 4; index++) {
            coordinator.joinQueue(player(index), MatchFormat.ONE_V_ONE);
        }
        tick(coordinator, MatchCoordinator.COUNTDOWN_TICKS + MatchCoordinator.KICKOFF_LOCK_TICKS);
        coordinator.shutdown(MatchEndReason.DISABLE);
        assertTrue(coordinator.matches().isEmpty());
        assertTrue(coordinator.queueLines().stream().allMatch(line -> line.contains(": 0/")));
        assertEquals(2, sink.ended);
        assertEquals(MatchEndReason.DISABLE, sink.lastReason);
    }

    @Test
    void ratingsBalanceTeamsInMatch() {
        InMemoryRatings ratings = new InMemoryRatings();
        ratings.set(player(1), 1900);
        ratings.set(player(2), 1500);
        ratings.set(player(3), 1400);
        ratings.set(player(4), 1200);
        MatchCoordinator coordinator = coordinator(twoArenas(4), recordingSink(new RecordingSink()), ratings);
        for (int index = 1; index <= 4; index++) {
            coordinator.joinQueue(player(index), MatchFormat.TWO_V_TWO);
        }
        var match = coordinator.activeMatch(ARENA_A).orElseThrow();
        int sumA = match.roster(TeamSide.TEAM_A).stream().mapToInt(slot -> ratings.ratingOf(slot.playerId())).sum();
        int sumB = match.roster(TeamSide.TEAM_B).stream().mapToInt(slot -> ratings.ratingOf(slot.playerId())).sum();
        assertTrue(Math.abs(sumA - sumB) <= 200, "Ratings should balance the teams");
    }

    private static MatchCoordinator coordinator(
            List<MatchArenaView> arenas, MatchEventSink sink, InMemoryRatings ratings) {
        return new MatchCoordinator(() -> arenas, sink, ratings, new PartyManager());
    }

    private static MatchEventSink recordingSink(RecordingSink sink) {
        return sink;
    }

    private static List<MatchArenaView> twoArenas(int maxSpectators) {
        return List.of(
                new MatchArenaView(
                        ARENA_A, true, true, Set.of(MatchFormat.ONE_V_ONE, MatchFormat.TWO_V_TWO, MatchFormat.THREE_V_THREE, MatchFormat.FIVE_V_FIVE), RulesPreset.ARCADE, maxSpectators),
                new MatchArenaView(
                        ARENA_B, true, true, Set.of(MatchFormat.ONE_V_ONE, MatchFormat.TWO_V_TWO, MatchFormat.THREE_V_THREE, MatchFormat.FIVE_V_FIVE), RulesPreset.OFFICIAL, maxSpectators));
    }

    private static void tick(MatchCoordinator coordinator, int ticks) {
        for (int index = 0; index < ticks; index++) {
            coordinator.tick();
        }
    }

    private static UUID player(int seed) {
        return new UUID(99L, seed);
    }

    private static org.bukkit.Location location() {
        return new org.bukkit.Location(null, 0.0, 0.0, 0.0);
    }

    private static final class RecordingSink implements MatchEventSink {

        private int startAttempts;
        private int started;
        private int ended;
        private MatchEndReason lastReason;
        private boolean cancelStart;

        @Override
        public boolean onMatchStart(ArenaMatch match, io.github.leogalli.velin.api.match.MatchSnapshot snapshot) {
            startAttempts++;
            if (cancelStart) {
                return false;
            }
            started++;
            return true;
        }

        @Override
        public void onMatchEnd(
                ArenaMatch match, io.github.leogalli.velin.api.match.MatchSnapshot snapshot, MatchEndReason reason) {
            ended++;
            lastReason = reason;
        }
    }

    private static final class FakeRenderer implements io.github.leogalli.velin.core.platform.BallRenderer {

        private final List<io.github.leogalli.velin.core.platform.BallDisplay> live = new ArrayList<>();

        @Override
        public io.github.leogalli.velin.core.platform.BallDisplay spawn(
                org.bukkit.Location location, io.github.leogalli.velin.api.ball.BallSnapshot snapshot) {
            io.github.leogalli.velin.core.platform.BallDisplay display =
                    new io.github.leogalli.velin.core.platform.BallDisplay(UUID.randomUUID());
            live.add(display);
            return display;
        }

        @Override
        public void update(
                io.github.leogalli.velin.core.platform.BallDisplay display,
                org.bukkit.Location location,
                io.github.leogalli.velin.api.ball.BallSnapshot snapshot) {
        }

        @Override
        public void remove(io.github.leogalli.velin.core.platform.BallDisplay display) {
            live.remove(display);
        }

        @Override
        public void removeAll() {
            live.clear();
        }

        @Override
        public int liveCount() {
            return live.size();
        }
    }
}
