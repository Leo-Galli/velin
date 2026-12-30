package io.github.leogalli.velin.core.arena;

import io.github.leogalli.velin.api.arena.RulesPreset;
import java.util.List;

/**
 * Derives IFAB or Arcade pitch markings from a stored pitch and goal pair.
 *
 * <p>Official Rules keep Law 1 distances. Arcade arenas scale the same markings
 * by length and width against the 105 m by 68 m reference pitch.
 */
public final class ArenaMarkingFactory {

    private ArenaMarkingFactory() {
    }

    /**
     * Builds an axis-aligned or yawed pitch from two opposite corners.
     *
     * @param cornerA first corner
     * @param cornerB opposite corner
     * @param yawDegrees local {@code +Z} yaw
     * @param surfaceY playing-surface height
     * @return pitch
     */
    public static PitchSpec pitchFromCorners(ArenaPoint cornerA, ArenaPoint cornerB, double yawDegrees, double surfaceY) {
        double minX = Math.min(cornerA.x(), cornerB.x());
        double maxX = Math.max(cornerA.x(), cornerB.x());
        double minZ = Math.min(cornerA.z(), cornerB.z());
        double maxZ = Math.max(cornerA.z(), cornerB.z());
        boolean inverted = cornerA.x() > cornerB.x() || cornerA.z() > cornerB.z();
        ArenaPoint centre = new ArenaPoint((minX + maxX) * 0.5, surfaceY, (minZ + maxZ) * 0.5);
        return new PitchSpec(centre, maxZ - minZ, maxX - minX, yawDegrees, surfaceY, inverted);
    }

    /**
     * Places a goal on the midpoint of the given goal line, facing outward.
     *
     * @param pitch pitch
     * @param end goal end
     * @param widthMetres inner width
     * @param heightMetres crossbar underside height
     * @param depthMetres net depth
     * @param postRadiusMetres post radius
     * @return goal
     */
    public static GoalSpec goalOnLine(
            PitchSpec pitch,
            GoalEnd end,
            double widthMetres,
            double heightMetres,
            double depthMetres,
            double postRadiusMetres) {
        LocalFrame frame = new LocalFrame(pitch);
        ArenaPoint centre = frame.toWorld(new ArenaPoint(0.0, 0.0, frame.goalLineZ(end)));
        return new GoalSpec(
                centre, frame.expectedFacingYaw(end), widthMetres, heightMetres, depthMetres, postRadiusMetres);
    }

    /**
     * Rebuilds penalty areas, goal areas, centre spot, penalty marks, and corner arcs.
     *
     * @param rules rules preset used for scaling
     * @param pitch pitch
     * @param negativeZGoal negative-Z goal
     * @param positiveZGoal positive-Z goal
     * @param centreSpot optional centre override, or {@code null} for the geometric centre
     * @param negativeZMark optional negative-Z penalty mark override
     * @param positiveZMark optional positive-Z penalty mark override
     * @return markings
     */
    public static ArenaMarkings markings(
            RulesPreset rules,
            PitchSpec pitch,
            GoalSpec negativeZGoal,
            GoalSpec positiveZGoal,
            ArenaPoint centreSpot,
            ArenaPoint negativeZMark,
            ArenaPoint positiveZMark) {
        LocalFrame frame = new LocalFrame(pitch);
        ArenaPoint centre = centreSpot == null ? pitch.centre() : centreSpot;
        return new ArenaMarkings(
                area(frame, pitch, rules, GoalEnd.NEGATIVE_Z, negativeZGoal, ArenaSchema.PENALTY_AREA_M),
                area(frame, pitch, rules, GoalEnd.POSITIVE_Z, positiveZGoal, ArenaSchema.PENALTY_AREA_M),
                area(frame, pitch, rules, GoalEnd.NEGATIVE_Z, negativeZGoal, ArenaSchema.GOAL_AREA_M),
                area(frame, pitch, rules, GoalEnd.POSITIVE_Z, positiveZGoal, ArenaSchema.GOAL_AREA_M),
                centre,
                negativeZMark == null ? penaltyMark(frame, pitch, rules, GoalEnd.NEGATIVE_Z) : negativeZMark,
                positiveZMark == null ? penaltyMark(frame, pitch, rules, GoalEnd.POSITIVE_Z) : positiveZMark,
                corners(frame, pitch));
    }

    /**
     * Spectator clamp that contains the pitch, lobby, and spectator spawns.
     *
     * @param pitch pitch
     * @param lobby lobby spawn
     * @param spectators spectator spawns
     * @return ordered bounds
     */
    public static AxisBox spectatorBounds(PitchSpec pitch, ArenaPose lobby, List<ArenaPose> spectators) {
        LocalFrame frame = new LocalFrame(pitch);
        double extra = 16.0;
        ArenaPoint a = frame.toWorld(new ArenaPoint(-pitch.halfWidth() - extra, -1.0, -pitch.halfLength() - extra));
        ArenaPoint b = frame.toWorld(new ArenaPoint(pitch.halfWidth() + extra, 24.0, pitch.halfLength() + extra));
        double minX = Math.min(a.x(), b.x());
        double minY = pitch.surfaceY() - 1.0;
        double minZ = Math.min(a.z(), b.z());
        double maxX = Math.max(a.x(), b.x());
        double maxY = pitch.surfaceY() + 24.0;
        double maxZ = Math.max(a.z(), b.z());
        minX = Math.min(minX, lobby.point().x());
        minY = Math.min(minY, lobby.point().y());
        minZ = Math.min(minZ, lobby.point().z());
        maxX = Math.max(maxX, lobby.point().x());
        maxY = Math.max(maxY, lobby.point().y() + 2.0);
        maxZ = Math.max(maxZ, lobby.point().z());
        for (ArenaPose spectator : spectators) {
            minX = Math.min(minX, spectator.point().x());
            minY = Math.min(minY, spectator.point().y());
            minZ = Math.min(minZ, spectator.point().z());
            maxX = Math.max(maxX, spectator.point().x());
            maxY = Math.max(maxY, spectator.point().y() + 2.0);
            maxZ = Math.max(maxZ, spectator.point().z());
        }
        return new AxisBox(new ArenaPoint(minX, minY, minZ), new ArenaPoint(maxX, maxY, maxZ));
    }

    /**
     * Scales an IFAB distance for Arcade arenas.
     *
     * @param rules rules preset
     * @param pitch pitch
     * @param ifabMetres Law 1 distance
     * @param lengthAxis {@code true} when the distance follows pitch length
     * @return scaled metres
     */
    public static double scaled(RulesPreset rules, PitchSpec pitch, double ifabMetres, boolean lengthAxis) {
        if (rules == RulesPreset.OFFICIAL) {
            return ifabMetres;
        }
        double scale = lengthAxis
                ? pitch.lengthMetres() / ArenaSchema.REFERENCE_LENGTH_M
                : pitch.widthMetres() / ArenaSchema.REFERENCE_WIDTH_M;
        return ifabMetres * scale;
    }

    private static AxisBox area(
            LocalFrame frame,
            PitchSpec pitch,
            RulesPreset rules,
            GoalEnd end,
            GoalSpec goal,
            double ifabDepthAndExtra) {
        double extra = scaled(rules, pitch, ifabDepthAndExtra, false);
        double depth = scaled(rules, pitch, ifabDepthAndExtra, true);
        double half = goal.halfWidth() + extra;
        double line = frame.goalLineZ(end);
        double inward = line - frame.outwardSign(end) * depth;
        ArenaPoint c1 = frame.toWorld(new ArenaPoint(-half, 0.0, line));
        ArenaPoint c2 = frame.toWorld(new ArenaPoint(half, 0.0, line));
        ArenaPoint c3 = frame.toWorld(new ArenaPoint(-half, 0.0, inward));
        ArenaPoint c4 = frame.toWorld(new ArenaPoint(half, 0.0, inward));
        double minX = Math.min(Math.min(c1.x(), c2.x()), Math.min(c3.x(), c4.x()));
        double maxX = Math.max(Math.max(c1.x(), c2.x()), Math.max(c3.x(), c4.x()));
        double minZ = Math.min(Math.min(c1.z(), c2.z()), Math.min(c3.z(), c4.z()));
        double maxZ = Math.max(Math.max(c1.z(), c2.z()), Math.max(c3.z(), c4.z()));
        double y = pitch.surfaceY();
        return new AxisBox(new ArenaPoint(minX, y, minZ), new ArenaPoint(maxX, y, maxZ));
    }

    private static ArenaPoint penaltyMark(LocalFrame frame, PitchSpec pitch, RulesPreset rules, GoalEnd end) {
        double distance = scaled(rules, pitch, ArenaSchema.PENALTY_MARK_M, true);
        double z = frame.goalLineZ(end) - frame.outwardSign(end) * distance;
        return frame.toWorld(new ArenaPoint(0.0, 0.0, z));
    }

    private static List<ArenaPoint> corners(LocalFrame frame, PitchSpec pitch) {
        double hx = pitch.halfWidth();
        double hz = pitch.halfLength();
        return List.of(
                frame.toWorld(new ArenaPoint(-hx, 0.0, -hz)),
                frame.toWorld(new ArenaPoint(hx, 0.0, -hz)),
                frame.toWorld(new ArenaPoint(-hx, 0.0, hz)),
                frame.toWorld(new ArenaPoint(hx, 0.0, hz)));
    }
}
