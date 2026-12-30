package io.github.leogalli.velin.core.match;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.leogalli.velin.api.match.MatchPhase;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MatchLifecycleTest {

    @Test
    void everyLegalTransitionIsAccepted() {
        for (MatchPhase from : MatchPhase.values()) {
            for (MatchPhase to : MatchLifecycle.allowedTargets(from)) {
                MatchLifecycle lifecycle = new MatchLifecycle(from);
                assertTrue(lifecycle.canTransition(to), from + " should reach " + to);
                assertTrue(lifecycle.transition(to), from + " should transition to " + to);
                assertEquals(to, lifecycle.phase());
            }
        }
    }

    @Test
    void everyIllegalTransitionIsRejected() {
        for (MatchPhase from : MatchPhase.values()) {
            Set<MatchPhase> legal = MatchLifecycle.allowedTargets(from);
            for (MatchPhase to : MatchPhase.values()) {
                if (legal.contains(to)) {
                    continue;
                }
                MatchLifecycle lifecycle = new MatchLifecycle(from);
                assertFalse(lifecycle.canTransition(to), from + " must not reach " + to);
                assertFalse(lifecycle.transition(to), from + " must reject " + to);
                assertEquals(from, lifecycle.phase());
            }
        }
    }

    @Test
    void liveStatesCanBeForcedToIdleAndDisabledCannotSkipIdle() {
        Set<MatchPhase> live = EnumSet.complementOf(EnumSet.of(MatchPhase.DISABLED, MatchPhase.IDLE));
        for (MatchPhase phase : live) {
            MatchLifecycle lifecycle = new MatchLifecycle(phase);
            assertTrue(lifecycle.transition(MatchPhase.IDLE), phase + " must allow forced cleanup");
        }
        MatchLifecycle disabled = new MatchLifecycle(MatchPhase.DISABLED);
        assertFalse(disabled.transition(MatchPhase.WAITING));
        assertFalse(disabled.transition(MatchPhase.IN_PLAY));
        assertTrue(disabled.transition(MatchPhase.IDLE));
        assertFalse(disabled.transition(MatchPhase.DISABLED));
    }

    @Test
    void waitingRoomAndPlayTransitionsAreExplicit() {
        MatchLifecycle lifecycle = new MatchLifecycle(MatchPhase.IDLE);
        assertEquals(Set.of(MatchPhase.WAITING), MatchLifecycle.allowedTargets(lifecycle.phase()));
        assertTrue(lifecycle.transition(MatchPhase.WAITING));
        assertFalse(lifecycle.transition(MatchPhase.IN_PLAY));
        assertTrue(lifecycle.transition(MatchPhase.COUNTDOWN));
        assertTrue(lifecycle.transition(MatchPhase.KICKOFF));
        assertFalse(lifecycle.transition(MatchPhase.KICKOFF));
        assertTrue(lifecycle.transition(MatchPhase.IN_PLAY));
        assertTrue(lifecycle.transition(MatchPhase.HALFTIME));
        assertTrue(lifecycle.transition(MatchPhase.KICKOFF));
        assertTrue(lifecycle.transition(MatchPhase.IN_PLAY));
        assertTrue(lifecycle.transition(MatchPhase.FULLTIME));
        assertTrue(lifecycle.transition(MatchPhase.POST_MATCH));
        assertTrue(lifecycle.transition(MatchPhase.WAITING));
    }
}
