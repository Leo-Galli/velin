package io.github.leogalli.velin.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.leogalli.velin.api.event.BallKickEvent;
import io.github.leogalli.velin.api.event.BallTackleEvent;
import io.github.leogalli.velin.api.event.GoalScoredEvent;
import io.github.leogalli.velin.api.event.GoalkeeperSaveEvent;
import io.github.leogalli.velin.api.event.KickType;
import io.github.leogalli.velin.api.event.MatchEndEvent;
import io.github.leogalli.velin.api.event.MatchStartEvent;
import io.github.leogalli.velin.api.event.SaveType;
import io.github.leogalli.velin.api.event.TackleType;
import io.github.leogalli.velin.api.geom.Vector3;
import io.github.leogalli.velin.api.match.MatchEndReason;
import io.github.leogalli.velin.api.match.MatchSnapshot;
import io.github.leogalli.velin.api.match.TeamSide;
import java.util.Optional;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.junit.jupiter.api.Test;

class EventAccessorsTest {

    @Test
    void matchStartEventExposesSnapshotAndCancellation() {
        MatchSnapshot match = Fixtures.match();
        MatchStartEvent event = new MatchStartEvent(match);
        assertSame(match, event.match());
        assertFalse(event.isCancelled());
        event.setCancelled(true);
        assertTrue(event.isCancelled());
        assertTrue(event instanceof Cancellable);
        assertSame(MatchStartEvent.getHandlerList(), event.getHandlers());
    }

    @Test
    void matchEndEventIsNotCancellable() {
        MatchSnapshot match = Fixtures.match();
        MatchEndEvent event = new MatchEndEvent(match, MatchEndReason.FULL_TIME);
        assertSame(match, event.match());
        assertEquals(MatchEndReason.FULL_TIME, event.reason());
        assertFalse(Cancellable.class.isInstance(event));
        assertSame(MatchEndEvent.getHandlerList(), event.getHandlers());
    }

    @Test
    void goalScoredEventExposesScorerAndCancellation() {
        MatchSnapshot match = Fixtures.match();
        GoalScoredEvent event = new GoalScoredEvent(
                match,
                TeamSide.TEAM_A,
                Fixtures.PLAYER_A,
                Optional.of(Fixtures.PLAYER_B),
                Fixtures.ball());
        assertSame(match, event.match());
        assertEquals(TeamSide.TEAM_A, event.scoringTeam());
        assertEquals(Fixtures.PLAYER_A, event.scorerId());
        assertEquals(Optional.of(Fixtures.PLAYER_B), event.assisterId());
        assertEquals(Fixtures.ball(), event.ball());
        event.setCancelled(true);
        assertTrue(event.isCancelled());
        assertSame(GoalScoredEvent.getHandlerList(), event.getHandlers());
    }

    @Test
    void ballKickEventExposesPlayerAndImpulse() {
        Player player = TestPlayers.stub(Fixtures.PLAYER_A);
        Vector3 impulse = new Vector3(0.0, 2.0, 18.0);
        Vector3 spin = new Vector3(0.0, -28.0, 0.0);
        BallKickEvent event = new BallKickEvent(
                player,
                Fixtures.match().matchId(),
                KickType.FINESSE,
                impulse,
                spin,
                Fixtures.ball());
        assertSame(player, event.player());
        assertEquals(KickType.FINESSE, event.kickType());
        assertEquals(impulse, event.impulse());
        assertEquals(spin, event.spin());
        event.setCancelled(true);
        assertTrue(event.isCancelled());
        assertSame(BallKickEvent.getHandlerList(), event.getHandlers());
    }

    @Test
    void ballTackleEventExposesTacklerAndVictim() {
        Player tackler = TestPlayers.stub(Fixtures.PLAYER_A);
        Player victim = TestPlayers.stub(Fixtures.PLAYER_B);
        BallTackleEvent event = new BallTackleEvent(
                tackler,
                Optional.of(victim),
                Fixtures.match().matchId(),
                TackleType.SLIDING,
                Fixtures.ball());
        assertSame(tackler, event.tackler());
        assertEquals(Optional.of(victim), event.victim());
        assertEquals(TackleType.SLIDING, event.tackleType());
        event.setCancelled(true);
        assertTrue(event.isCancelled());
        assertSame(BallTackleEvent.getHandlerList(), event.getHandlers());
    }

    @Test
    void goalkeeperSaveEventIsNotCancellable() {
        Player goalkeeper = TestPlayers.stub(Fixtures.PLAYER_B);
        GoalkeeperSaveEvent event = new GoalkeeperSaveEvent(
                goalkeeper, Fixtures.match().matchId(), SaveType.CATCH, Fixtures.ball());
        assertSame(goalkeeper, event.goalkeeper());
        assertEquals(SaveType.CATCH, event.saveType());
        assertFalse(Cancellable.class.isInstance(event));
        assertSame(GoalkeeperSaveEvent.getHandlerList(), event.getHandlers());
    }
}
