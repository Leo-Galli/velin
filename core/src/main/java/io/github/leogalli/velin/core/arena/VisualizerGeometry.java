package io.github.leogalli.velin.core.arena;

import io.github.leogalli.velin.api.match.TacticalRole;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Builds particle lines and labelled markers from a setup draft.
 *
 * <p>Goal posts are vertical cylinders. The visualizer draws the post axis,
 * the crossbar, the net-back plane, and both side-net planes.
 */
public final class VisualizerGeometry {

    private VisualizerGeometry() {
    }

    /**
     * Particle segments for the current draft and layer.
     *
     * @param draft draft
     * @param layer visible layer
     * @return segments
     */
    public static List<VisualSegment> segments(ArenaDraft draft, VisualLayer layer) {
        List<VisualSegment> segments = new ArrayList<>();
        draft.pitch().ifPresent(pitch -> addPitch(segments, pitch, layer));
        draft.pitch().ifPresent(pitch -> {
            draft.negativeZGoal().ifPresent(goal -> addGoal(segments, pitch, goal, GoalEnd.NEGATIVE_Z, layer));
            draft.positiveZGoal().ifPresent(goal -> addGoal(segments, pitch, goal, GoalEnd.POSITIVE_Z, layer));
            if (visible(layer, VisualLayer.AREAS) && draft.negativeZGoal().isPresent() && draft.positiveZGoal().isPresent()) {
                ArenaMarkings markings = ArenaMarkingFactory.markings(
                        draft.rulesPreset(),
                        pitch,
                        draft.negativeZGoal().orElseThrow(),
                        draft.positiveZGoal().orElseThrow(),
                        draft.centreSpot(),
                        draft.negativeZPenaltyMark(),
                        draft.positiveZPenaltyMark());
                addBox(segments, markings.negativeZPenaltyArea(), VisualLayer.AREAS, "penalty");
                addBox(segments, markings.positiveZPenaltyArea(), VisualLayer.AREAS, "penalty");
                addBox(segments, markings.negativeZGoalArea(), VisualLayer.AREAS, "goal_area");
                addBox(segments, markings.positiveZGoalArea(), VisualLayer.AREAS, "goal_area");
            }
            if (visible(layer, VisualLayer.MARKINGS)) {
                ArenaPoint centre = draft.centreSpot() == null ? pitch.centre() : draft.centreSpot();
                addCross(segments, centre, 0.35, VisualLayer.MARKINGS, "centre");
                addCircle(segments, centre, ArenaSchema.CENTRE_CIRCLE_M, VisualLayer.MARKINGS, "centre");
                ArenaMarkings markings = draft.negativeZGoal().isPresent() && draft.positiveZGoal().isPresent()
                        ? ArenaMarkingFactory.markings(
                                draft.rulesPreset(),
                                pitch,
                                draft.negativeZGoal().orElseThrow(),
                                draft.positiveZGoal().orElseThrow(),
                                draft.centreSpot(),
                                draft.negativeZPenaltyMark(),
                                draft.positiveZPenaltyMark())
                        : null;
                if (markings != null) {
                    addCross(segments, markings.negativeZPenaltyMark(), 0.30, VisualLayer.MARKINGS, "penalty");
                    addCross(segments, markings.positiveZPenaltyMark(), 0.30, VisualLayer.MARKINGS, "penalty");
                }
                LocalFrame frame = new LocalFrame(pitch);
                double hx = pitch.halfWidth();
                double hz = pitch.halfLength();
                addCornerArc(segments, frame, -hx, -hz, 1.0, 1.0);
                addCornerArc(segments, frame, hx, -hz, -1.0, 1.0);
                addCornerArc(segments, frame, -hx, hz, 1.0, -1.0);
                addCornerArc(segments, frame, hx, hz, -1.0, -1.0);
            }
        });
        return List.copyOf(segments);
    }

    /**
     * Labelled markers for spawns, lobby, and cameras.
     *
     * @param draft draft
     * @param layer visible layer
     * @return markers
     */
    public static List<VisualMarker> markers(ArenaDraft draft, VisualLayer layer) {
        List<VisualMarker> markers = new ArrayList<>();
        if (visible(layer, VisualLayer.SPAWNS)) {
            addTeamMarkers(markers, true, draft.teamA(), draft.genericA());
            addTeamMarkers(markers, false, draft.teamB(), draft.genericB());
        }
        if (visible(layer, VisualLayer.CAMERAS)) {
            if (draft.lobby() != null) {
                markers.add(new VisualMarker(draft.lobby().point(), "Lobby", VisualLayer.CAMERAS, "lobby"));
            }
            int spectator = 0;
            for (ArenaPose pose : draft.spectators()) {
                markers.add(new VisualMarker(pose.point(), "Spectator " + spectator, VisualLayer.CAMERAS, "spectator"));
                spectator++;
            }
            int camera = 0;
            for (ArenaPose pose : draft.cameras()) {
                markers.add(new VisualMarker(pose.point(), "Camera " + camera, VisualLayer.CAMERAS, "camera"));
                camera++;
            }
        }
        if (visible(layer, VisualLayer.PITCH)) {
            if (draft.cornerA() != null) {
                markers.add(new VisualMarker(draft.cornerA(), "Corner A", VisualLayer.PITCH, "pitch"));
            }
            if (draft.cornerB() != null) {
                markers.add(new VisualMarker(draft.cornerB(), "Corner B", VisualLayer.PITCH, "pitch"));
            }
        }
        return List.copyOf(markers);
    }

    /**
     * Goal post, crossbar, and net display anchors.
     *
     * @param draft draft
     * @return goal volumes that can be drawn
     */
    public static List<GoalSpec> goals(ArenaDraft draft) {
        List<GoalSpec> goals = new ArrayList<>();
        draft.negativeZGoal().ifPresent(goals::add);
        draft.positiveZGoal().ifPresent(goals::add);
        return List.copyOf(goals);
    }

    private static void addPitch(List<VisualSegment> segments, PitchSpec pitch, VisualLayer layer) {
        if (!visible(layer, VisualLayer.PITCH)) {
            return;
        }
        LocalFrame frame = new LocalFrame(pitch);
        double hx = pitch.halfWidth();
        double hz = pitch.halfLength();
        ArenaPoint nw = frame.toWorld(new ArenaPoint(-hx, 0.0, -hz));
        ArenaPoint ne = frame.toWorld(new ArenaPoint(hx, 0.0, -hz));
        ArenaPoint sw = frame.toWorld(new ArenaPoint(-hx, 0.0, hz));
        ArenaPoint se = frame.toWorld(new ArenaPoint(hx, 0.0, hz));
        segments.add(new VisualSegment(nw, ne, VisualLayer.PITCH, "pitch"));
        segments.add(new VisualSegment(sw, se, VisualLayer.PITCH, "pitch"));
        segments.add(new VisualSegment(nw, sw, VisualLayer.PITCH, "touchline"));
        segments.add(new VisualSegment(ne, se, VisualLayer.PITCH, "touchline"));
        ArenaPoint midLeft = frame.toWorld(new ArenaPoint(-hx, 0.0, 0.0));
        ArenaPoint midRight = frame.toWorld(new ArenaPoint(hx, 0.0, 0.0));
        segments.add(new VisualSegment(midLeft, midRight, VisualLayer.PITCH, "halfway"));
    }

    private static void addGoal(
            List<VisualSegment> segments, PitchSpec pitch, GoalSpec goal, GoalEnd end, VisualLayer layer) {
        if (!visible(layer, VisualLayer.GOALS)) {
            return;
        }
        LocalFrame frame = new LocalFrame(pitch);
        ArenaPoint local = frame.toLocal(goal.centre());
        double half = goal.halfWidth() + goal.postRadiusMetres();
        double line = frame.goalLineZ(end);
        double back = line + frame.outwardSign(end) * goal.depthMetres();
        double height = goal.heightMetres();
        ArenaPoint leftBottom = raise(frame.toWorld(new ArenaPoint(local.x() - half, 0.0, line)), 0.0);
        ArenaPoint rightBottom = raise(frame.toWorld(new ArenaPoint(local.x() + half, 0.0, line)), 0.0);
        ArenaPoint leftTop = raise(leftBottom, height);
        ArenaPoint rightTop = raise(rightBottom, height);
        ArenaPoint backLeft = raise(frame.toWorld(new ArenaPoint(local.x() - half, 0.0, back)), 0.0);
        ArenaPoint backRight = raise(frame.toWorld(new ArenaPoint(local.x() + half, 0.0, back)), 0.0);
        ArenaPoint backLeftTop = raise(backLeft, height);
        ArenaPoint backRightTop = raise(backRight, height);
        segments.add(new VisualSegment(leftBottom, leftTop, VisualLayer.GOALS, "left_post"));
        segments.add(new VisualSegment(rightBottom, rightTop, VisualLayer.GOALS, "right_post"));
        segments.add(new VisualSegment(leftTop, rightTop, VisualLayer.GOALS, "crossbar"));
        segments.add(new VisualSegment(backLeft, backRight, VisualLayer.GOALS, "net_back"));
        segments.add(new VisualSegment(backLeftTop, backRightTop, VisualLayer.GOALS, "net_back"));
        segments.add(new VisualSegment(backLeft, backLeftTop, VisualLayer.GOALS, "net_back"));
        segments.add(new VisualSegment(backRight, backRightTop, VisualLayer.GOALS, "net_back"));
        segments.add(new VisualSegment(leftBottom, backLeft, VisualLayer.GOALS, "net_side"));
        segments.add(new VisualSegment(leftTop, backLeftTop, VisualLayer.GOALS, "net_side"));
        segments.add(new VisualSegment(rightBottom, backRight, VisualLayer.GOALS, "net_side"));
        segments.add(new VisualSegment(rightTop, backRightTop, VisualLayer.GOALS, "net_side"));
    }

    private static void addBox(List<VisualSegment> segments, AxisBox box, VisualLayer layer, String palette) {
        ArenaPoint min = box.min();
        ArenaPoint max = box.max();
        ArenaPoint a = new ArenaPoint(min.x(), min.y(), min.z());
        ArenaPoint b = new ArenaPoint(max.x(), min.y(), min.z());
        ArenaPoint c = new ArenaPoint(max.x(), min.y(), max.z());
        ArenaPoint d = new ArenaPoint(min.x(), min.y(), max.z());
        segments.add(new VisualSegment(a, b, layer, palette));
        segments.add(new VisualSegment(b, c, layer, palette));
        segments.add(new VisualSegment(c, d, layer, palette));
        segments.add(new VisualSegment(d, a, layer, palette));
    }

    private static void addCircle(
            List<VisualSegment> segments, ArenaPoint centre, double radius, VisualLayer layer, String palette) {
        ArenaPoint previous = null;
        ArenaPoint first = null;
        for (int i = 0; i <= 24; i++) {
            double angle = (Math.PI * 2.0 * i) / 24.0;
            ArenaPoint point = new ArenaPoint(
                    centre.x() + Math.cos(angle) * radius, centre.y(), centre.z() + Math.sin(angle) * radius);
            if (previous != null) {
                segments.add(new VisualSegment(previous, point, layer, palette));
            } else {
                first = point;
            }
            previous = point;
        }
        if (first != null && previous != null) {
            segments.add(new VisualSegment(previous, first, layer, palette));
        }
    }

    private static void addCornerArc(
            List<VisualSegment> segments,
            LocalFrame frame,
            double localX,
            double localZ,
            double inwardX,
            double inwardZ) {
        ArenaPoint previous = null;
        for (int i = 0; i <= 8; i++) {
            double angle = (Math.PI * 0.5 * i) / 8.0;
            ArenaPoint point = frame.toWorld(new ArenaPoint(
                    localX + inwardX * Math.cos(angle) * ArenaSchema.CORNER_ARC_M,
                    0.0,
                    localZ + inwardZ * Math.sin(angle) * ArenaSchema.CORNER_ARC_M));
            if (previous != null) {
                segments.add(new VisualSegment(previous, point, VisualLayer.MARKINGS, "corner"));
            }
            previous = point;
        }
    }

    private static void addCross(
            List<VisualSegment> segments, ArenaPoint centre, double radius, VisualLayer layer, String palette) {
        segments.add(new VisualSegment(
                new ArenaPoint(centre.x() - radius, centre.y(), centre.z()),
                new ArenaPoint(centre.x() + radius, centre.y(), centre.z()),
                layer,
                palette));
        segments.add(new VisualSegment(
                new ArenaPoint(centre.x(), centre.y(), centre.z() - radius),
                new ArenaPoint(centre.x(), centre.y(), centre.z() + radius),
                layer,
                palette));
    }

    private static void addTeamMarkers(
            List<VisualMarker> markers,
            boolean teamASide,
            Map<TacticalRole, Map<Integer, ArenaPose>> roles,
            Map<Integer, ArenaPose> generic) {
        String team = teamASide ? "Team A" : "Team B";
        for (Map.Entry<Integer, ArenaPose> entry : generic.entrySet()) {
            markers.add(new VisualMarker(
                    entry.getValue().point(), team + " GENERIC " + entry.getKey(), VisualLayer.SPAWNS, "spawn"));
        }
        for (Map.Entry<TacticalRole, Map<Integer, ArenaPose>> role : roles.entrySet()) {
            for (Map.Entry<Integer, ArenaPose> slot : role.getValue().entrySet()) {
                markers.add(new VisualMarker(
                        slot.getValue().point(),
                        team + " " + role.getKey().name() + " " + slot.getKey(),
                        VisualLayer.SPAWNS,
                        "spawn"));
            }
        }
    }

    private static boolean visible(VisualLayer selected, VisualLayer target) {
        return selected == VisualLayer.ALL || selected == target;
    }

    private static ArenaPoint raise(ArenaPoint point, double height) {
        return new ArenaPoint(point.x(), point.y() + height, point.z());
    }
}
