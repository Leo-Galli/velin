package io.github.leogalli.velin.core.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.api.arena.ValidationStatus;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ArenaSetupSessionTest {

    @Test
    void incompleteDraftCannotBeEnabled() {
        ArenaSetupSession session = new ArenaSetupSession(UUID.randomUUID(), new ArenaDraft(ArenaId.of("newsoccer"), "world"));
        ArenaSetupSession.SaveResult result = session.save(true, null);
        assertTrue(result.arena().isEmpty());
        assertFalse(result.enabled());
        assertFalse(result.validation().valid());
        assertTrue(result.validation().failures().stream().anyMatch(line -> line.contains("Pitch corners")));
    }

    @Test
    void exclusiveLockRejectsASecondEditor() {
        ArenaSetupBoard board = new ArenaSetupBoard();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        ArenaDraft draft = new ArenaDraft(ArenaId.of("riverside"), "world");
        assertTrue(board.start(new ArenaSetupSession(first, draft)).isEmpty());
        assertTrue(board.start(new ArenaSetupSession(second, new ArenaDraft(ArenaId.of("riverside"), "world")))
                .orElseThrow()
                .contains("already being edited"));
        assertTrue(board.start(new ArenaSetupSession(first, new ArenaDraft(ArenaId.of("othersoccer"), "world")))
                .orElseThrow()
                .contains("already have a setup session"));
        assertTrue(board.statusLines().getFirst().contains("Active setup sessions"));
        board.end(first);
        assertEquals("No setup sessions. Arena setup requires a player.", board.statusLines().getFirst());
    }

    @Test
    void undoRemovesTheLastCorner() {
        ArenaSetupSession session = filledToCorners();
        session.place(pose(-34.0, 64.0, -52.5));
        assertEquals(-34.0, session.draft().cornerA().x());
        session.undoLast();
        assertEquals(null, session.draft().cornerA());
    }

    @Test
    void nextUsesStandingSurfaceAndAutomaticGoals() {
        ArenaSetupSession session = new ArenaSetupSession(UUID.randomUUID(), new ArenaDraft(ArenaId.of("riverside"), "world"));
        session.next();
        session.place(pose(-34.0, 64.0, -52.5));
        session.place(pose(34.0, 64.0, 52.5));
        session.next();
        assertEquals(SetupStep.SURFACE, session.step());
        session.acceptStandingSurface(64.0);
        session.next();
        assertEquals(SetupStep.GOALS, session.step());
        session.next();
        assertEquals(SetupStep.GOAL_SIZE, session.step());
        assertEquals(-52.5, session.draft().negativeZGoalCentre().z(), 1.0e-9);
        assertEquals(52.5, session.draft().positiveZGoalCentre().z(), 1.0e-9);
        session.chat("width 7.32");
        session.next();
        session.next();
        session.next();
        assertEquals(SetupStep.ROLE_SPAWNS, session.step());
        assertTrue(session.prompt().stream().anyMatch(line -> line.contains("GENERIC")));
    }

    @Test
    void automaticIfabMarkingsMatchTheValidator() {
        ArenaSetupSession session = completeFreePlayDraft();
        ValidationStatus status = session.validate();
        assertTrue(status.valid(), status.failures().toString());
        Arena arena = session.draft().toArena(false).orElseThrow();
        assertEquals(0.0, arena.markings().centreSpot().x(), 1.0e-9);
        assertEquals(-41.5, arena.markings().negativeZPenaltyMark().z(), 1.0e-9);
        assertEquals(4, arena.markings().cornerArcs().size());
    }

    @Test
    void visualizerIncludesPostsCrossbarNetPlanesAndMarkings() {
        ArenaSetupSession session = completeFreePlayDraft();
        var goals = VisualizerGeometry.segments(session.draft(), VisualLayer.GOALS);
        assertTrue(goals.stream().anyMatch(segment -> "left_post".equals(segment.palette())));
        assertTrue(goals.stream().anyMatch(segment -> "right_post".equals(segment.palette())));
        assertTrue(goals.stream().anyMatch(segment -> "crossbar".equals(segment.palette())));
        assertTrue(goals.stream().anyMatch(segment -> "net_back".equals(segment.palette())));
        assertTrue(goals.stream().anyMatch(segment -> "net_side".equals(segment.palette())));
        var pitch = VisualizerGeometry.segments(session.draft(), VisualLayer.PITCH);
        assertTrue(pitch.stream().anyMatch(segment -> "touchline".equals(segment.palette())));
        assertTrue(pitch.stream().anyMatch(segment -> "halfway".equals(segment.palette())));
        var markings = VisualizerGeometry.segments(session.draft(), VisualLayer.MARKINGS);
        assertTrue(markings.stream().anyMatch(segment -> "centre".equals(segment.palette())));
        assertTrue(markings.stream().anyMatch(segment -> "corner".equals(segment.palette())));
        var areas = VisualizerGeometry.segments(session.draft(), VisualLayer.AREAS);
        assertTrue(areas.stream().anyMatch(segment -> "penalty".equals(segment.palette())));
        assertTrue(areas.stream().anyMatch(segment -> "goal_area".equals(segment.palette())));
        var markers = VisualizerGeometry.markers(session.draft(), VisualLayer.ALL);
        assertTrue(markers.stream().anyMatch(marker -> marker.label().contains("FORWARD")));
        assertTrue(markers.stream().anyMatch(marker -> "Lobby".equals(marker.label())));
        assertTrue(markers.stream().anyMatch(marker -> marker.label().startsWith("Spectator")));
        assertTrue(markers.stream().anyMatch(marker -> marker.label().startsWith("Camera")));
    }

    @Test
    void saveWithoutEnableKeepsAValidArenaDisabled() {
        ArenaSetupSession session = completeFreePlayDraft();
        ArenaSetupSession.SaveResult result = session.save(false, new FakeArenaWorldAccess(true, 64.0));
        assertTrue(result.arena().isPresent());
        assertFalse(result.enabled());
        assertTrue(result.validation().valid(), result.validation().failures().toString());
        assertFalse(result.arena().orElseThrow().enabledRequested());
    }

    @Test
    void enableSucceedsOnlyWhenValidationPasses() {
        ArenaSetupSession session = completeFreePlayDraft();
        ArenaSetupSession.SaveResult result = session.save(true, new FakeArenaWorldAccess(true, 64.0));
        assertTrue(result.enabled());
        assertTrue(result.arena().orElseThrow().enabledRequested());
    }

    @Test
    void invalidGeometryCannotBeEnabled() {
        ArenaSetupSession session = completeFreePlayDraft();
        session.draft().setGoalSize(session.draft().goalWidth(), session.draft().goalHeight(), 1.0);
        ArenaSetupSession.SaveResult result = session.save(true, new FakeArenaWorldAccess(true, 64.0));
        assertTrue(result.arena().isPresent());
        assertFalse(result.enabled());
        assertFalse(result.validation().valid());
        assertFalse(result.arena().orElseThrow().enabledRequested());
    }

    @Test
    void layerCycleAndChatControlsAreReachable() {
        ArenaSetupSession session = completeFreePlayDraft();
        assertEquals(VisualLayer.PITCH, session.cycleLayer());
        assertEquals(VisualLayer.GOALS, session.cycleLayer());
        assertTrue(session.consumesChat("validate"));
        assertTrue(session.consumesChat("enable"));
        assertFalse(session.consumesChat("hello from the stands"));
        assertTrue(session.chat("cancel").getFirst().equals("cancel"));
        session.next();
        assertEquals(SetupStep.PITCH_CORNERS, session.step());
        session.back();
        assertEquals(SetupStep.IDENTITY, session.step());
    }

    private static ArenaSetupSession filledToCorners() {
        ArenaSetupSession session = new ArenaSetupSession(UUID.randomUUID(), new ArenaDraft(ArenaId.of("riverside"), "world"));
        session.next();
        return session;
    }

    private static ArenaSetupSession completeFreePlayDraft() {
        Arena arena = ArenaFixtures.ifab();
        ArenaDraft draft = ArenaDraft.from(arena);
        return new ArenaSetupSession(UUID.randomUUID(), draft);
    }

    private static ArenaPose pose(double x, double y, double z) {
        return ArenaPose.of(new ArenaPoint(x, y, z), 0.0);
    }
}
