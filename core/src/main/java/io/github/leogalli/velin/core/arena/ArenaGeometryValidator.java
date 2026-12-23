package io.github.leogalli.velin.core.arena;

import io.github.leogalli.velin.api.arena.RulesPreset;
import io.github.leogalli.velin.api.arena.ValidationStatus;
import io.github.leogalli.velin.api.match.MatchFormat;
import io.github.leogalli.velin.api.match.TacticalRole;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Strict association-football geometry validator.
 *
 * <p>An arena can be enabled only when {@link #validate(Arena, ArenaWorldAccess)}
 * returns a successful status. Failures are precise and fail closed.
 */
public final class ArenaGeometryValidator {

    /**
     * Creates a validator with no mutable configuration.
     */
    public ArenaGeometryValidator() {
    }

    /**
     * Validates stored geometry without sampling a live world.
     *
     * @param arena arena
     * @return validation status
     */
    public ValidationStatus validate(Arena arena) {
        return validate(arena, null);
    }

    /**
     * Validates stored geometry and, when {@code world} is present, the live surface.
     *
     * @param arena arena
     * @param world optional world access used for load and surface checks
     * @return validation status
     */
    public ValidationStatus validate(Arena arena, ArenaWorldAccess world) {
        List<String> failures = new ArrayList<>();
        PitchSpec pitch = arena.pitch();
        if (pitch.invertedStoredBounds()) {
            failures.add("Inverted pitch bounds: min is greater than max on at least one axis");
        }
        if (!(pitch.lengthMetres() > 0.0) || !(pitch.widthMetres() > 0.0)) {
            failures.add("Pitch length and width must be positive");
        }
        if (!(pitch.lengthMetres() > pitch.widthMetres())) {
            failures.add("Pitch length must be greater than pitch width");
        }
        if (!Double.isFinite(pitch.yawDegrees()) || !Double.isFinite(pitch.surfaceY())) {
            failures.add("Pitch yaw and surface Y must be finite");
        }
        checkFormats(arena, failures);
        checkGoals(arena, failures);
        checkMarkings(arena, failures);
        checkSpawns(arena, failures);
        checkCameras(arena, failures);
        checkWorld(arena, world, failures);
        if (failures.isEmpty()) {
            return ValidationStatus.success();
        }
        return ValidationStatus.failure(failures);
    }

    private static void checkFormats(Arena arena, List<String> failures) {
        double length = arena.pitch().lengthMetres();
        double width = arena.pitch().widthMetres();
        if (arena.rulesPreset() == RulesPreset.OFFICIAL) {
            if (length < ArenaSchema.OFFICIAL_MIN_LENGTH_M || length > ArenaSchema.OFFICIAL_MAX_LENGTH_M) {
                failures.add("Official Rules touchline must be between 90 m and 120 m");
            }
            if (width < ArenaSchema.OFFICIAL_MIN_WIDTH_M || width > ArenaSchema.OFFICIAL_MAX_WIDTH_M) {
                failures.add("Official Rules goal line must be between 45 m and 90 m");
            }
        }
        for (MatchFormat format : arena.formats()) {
            double minLength = minLength(format);
            double minWidth = minWidth(format);
            if (length < minLength || width < minWidth) {
                failures.add("Pitch is smaller than the "
                        + format.id()
                        + " minimum of "
                        + minLength
                        + " m by "
                        + minWidth
                        + " m");
            }
        }
    }

    private static void checkGoals(Arena arena, List<String> failures) {
        LocalFrame frame = new LocalFrame(arena.pitch());
        checkGoal(arena, frame, GoalEnd.NEGATIVE_Z, failures);
        checkGoal(arena, frame, GoalEnd.POSITIVE_Z, failures);
        GoalSpec negative = arena.negativeZGoal();
        GoalSpec positive = arena.positiveZGoal();
        if (mouthsOverlap(frame, negative, GoalEnd.NEGATIVE_Z, positive, GoalEnd.POSITIVE_Z)) {
            failures.add("Goal mouths overlap");
        }
        if (netsIntersect(arena, frame)) {
            failures.add("Goal net volumes intersect each other");
        }
    }

    private static void checkGoal(Arena arena, LocalFrame frame, GoalEnd end, List<String> failures) {
        GoalSpec goal = arena.goal(end);
        String label = end == GoalEnd.NEGATIVE_Z ? "Negative-Z goal" : "Positive-Z goal";
        if (!(goal.widthMetres() > 0.0) || !(goal.heightMetres() > 0.0)) {
            failures.add(label + " width and height must be greater than zero");
        }
        if (!(goal.depthMetres() >= ArenaSchema.MIN_GOAL_DEPTH_M)) {
            failures.add(label + " depth must be at least 1.50 m");
        }
        if (!(goal.postRadiusMetres() > 0.0)) {
            failures.add(label + " post radius must be greater than zero");
        }
        ArenaPoint local = frame.toLocal(goal.centre());
        double lineZ = frame.goalLineZ(end);
        if (Math.abs(local.z() - lineZ) > ArenaSchema.SLACK_M) {
            failures.add(label + " centre is not on its goal line within 0.05 m");
        }
        if (Math.abs(local.x()) > ArenaSchema.SLACK_M) {
            failures.add(label + " centre is not on the goal-line midpoint within 0.05 m");
        }
        // Posts sit on the goal line. An inset centre would place the posts inside the pitch.
        double inset = frame.outwardSign(end) * (lineZ - local.z());
        if (inset > ArenaSchema.SLACK_M) {
            failures.add(label + " posts sit inside the pitch rather than on the goal line");
        }
        double expectedFacing = frame.expectedFacingYaw(end);
        if (angleDelta(goal.facingYawDegrees(), expectedFacing) > ArenaSchema.FACING_SLACK_DEG) {
            failures.add(label + " facing does not point outward from the pitch");
        }
        checkGoalSize(arena, goal, label, failures);
    }

    private static void checkGoalSize(Arena arena, GoalSpec goal, String label, List<String> failures) {
        if (arena.rulesPreset() == RulesPreset.OFFICIAL) {
            if (Math.abs(goal.widthMetres() - ArenaSchema.IFAB_GOAL_WIDTH_M) > ArenaSchema.SLACK_M
                    || Math.abs(goal.heightMetres() - ArenaSchema.IFAB_GOAL_HEIGHT_M) > ArenaSchema.SLACK_M) {
                failures.add(label + " must use the IFAB size 7.32 m by 2.44 m in Official Rules");
            }
            return;
        }
        boolean fullSize = Math.abs(goal.widthMetres() - ArenaSchema.IFAB_GOAL_WIDTH_M) <= ArenaSchema.SLACK_M
                && Math.abs(goal.heightMetres() - ArenaSchema.IFAB_GOAL_HEIGHT_M) <= ArenaSchema.SLACK_M;
        if (fullSize) {
            if (arena.pitch().widthMetres() + ArenaSchema.SLACK_M < ArenaSchema.FULL_GOAL_MIN_PITCH_WIDTH_M) {
                failures.add(label + " cannot keep a full-size goal when the goal line is shorter than 16 m");
            }
            return;
        }
        boolean smallFormat = arena.formats().contains(MatchFormat.ONE_V_ONE)
                || arena.formats().contains(MatchFormat.TWO_V_TWO);
        if (!smallFormat) {
            failures.add(label + " may scale below IFAB size only for 1v1 or 2v2 Arcade arenas");
            return;
        }
        if (goal.widthMetres() + ArenaSchema.SLACK_M < ArenaSchema.MIN_SCALED_GOAL_WIDTH_M
                || goal.heightMetres() + ArenaSchema.SLACK_M < ArenaSchema.MIN_SCALED_GOAL_HEIGHT_M) {
            failures.add(label + " is smaller than the Arcade minimum 3.66 m by 1.22 m");
        }
        if (goal.widthMetres() > ArenaSchema.IFAB_GOAL_WIDTH_M + ArenaSchema.SLACK_M
                || goal.heightMetres() > ArenaSchema.IFAB_GOAL_HEIGHT_M + ArenaSchema.SLACK_M) {
            failures.add(label + " is larger than the IFAB goal");
        }
    }

    private static void checkMarkings(Arena arena, List<String> failures) {
        if (arena.markings().cornerArcs().size() != 4) {
            failures.add("Exactly four corner arcs are required");
        }
        LocalFrame frame = new LocalFrame(arena.pitch());
        ArenaPoint centreLocal = frame.toLocal(arena.markings().centreSpot());
        if (Math.hypot(centreLocal.x(), centreLocal.z()) > ArenaSchema.SLACK_M
                || Math.abs(centreLocal.y()) > ArenaSchema.SLACK_M) {
            failures.add("Centre spot is missing or not at the pitch centre");
        }
        checkPenaltyMark(arena, frame, GoalEnd.NEGATIVE_Z, arena.markings().negativeZPenaltyMark(), failures);
        checkPenaltyMark(arena, frame, GoalEnd.POSITIVE_Z, arena.markings().positiveZPenaltyMark(), failures);
        checkArea(
                arena,
                frame,
                GoalEnd.NEGATIVE_Z,
                arena.markings().negativeZPenaltyArea(),
                scaled(arena, ArenaSchema.PENALTY_AREA_M, true),
                scaled(arena, ArenaSchema.PENALTY_AREA_M, false),
                "Negative-Z penalty area",
                failures);
        checkArea(
                arena,
                frame,
                GoalEnd.POSITIVE_Z,
                arena.markings().positiveZPenaltyArea(),
                scaled(arena, ArenaSchema.PENALTY_AREA_M, true),
                scaled(arena, ArenaSchema.PENALTY_AREA_M, false),
                "Positive-Z penalty area",
                failures);
        checkArea(
                arena,
                frame,
                GoalEnd.NEGATIVE_Z,
                arena.markings().negativeZGoalArea(),
                scaled(arena, ArenaSchema.GOAL_AREA_M, true),
                scaled(arena, ArenaSchema.GOAL_AREA_M, false),
                "Negative-Z goal area",
                failures);
        checkArea(
                arena,
                frame,
                GoalEnd.POSITIVE_Z,
                arena.markings().positiveZGoalArea(),
                scaled(arena, ArenaSchema.GOAL_AREA_M, true),
                scaled(arena, ArenaSchema.GOAL_AREA_M, false),
                "Positive-Z goal area",
                failures);
        checkCorners(arena, frame, failures);
        if (arena.spectatorBounds().inverted()) {
            failures.add("Inverted spectator bounds: min is greater than max on at least one axis");
        }
        if (arena.spawns().waitingRegion() != null && arena.spawns().waitingRegion().inverted()) {
            failures.add("Inverted lobby waiting region: min is greater than max on at least one axis");
        }
    }

    private static void checkPenaltyMark(
            Arena arena, LocalFrame frame, GoalEnd end, ArenaPoint mark, List<String> failures) {
        ArenaPoint local = frame.toLocal(mark);
        double expectedZ = frame.goalLineZ(end) - frame.outwardSign(end) * scaled(arena, ArenaSchema.PENALTY_MARK_M, true);
        String label = end == GoalEnd.NEGATIVE_Z ? "Negative-Z penalty mark" : "Positive-Z penalty mark";
        if (Math.abs(local.x()) > ArenaSchema.SLACK_M || Math.abs(local.z() - expectedZ) > ArenaSchema.SLACK_M) {
            failures.add(label + " is not 11.00 m from the goal-line midpoint toward the field");
        }
    }

    private static void checkArea(
            Arena arena,
            LocalFrame frame,
            GoalEnd end,
            AxisBox box,
            double depth,
            double extraWidth,
            String label,
            List<String> failures) {
        if (box.inverted()) {
            failures.add("Inverted " + label + " bounds: min is greater than max on at least one axis");
            return;
        }
        GoalSpec goal = arena.goal(end);
        double half = goal.halfWidth() + extraWidth;
        double line = frame.goalLineZ(end);
        double inward = line - frame.outwardSign(end) * depth;
        double minZ = Math.min(line, inward);
        double maxZ = Math.max(line, inward);
        ArenaPoint minLocal = frame.toLocal(box.min());
        ArenaPoint maxLocal = frame.toLocal(box.max());
        // World AABB corners are converted independently; yaw can swap which stored corner is local min.
        double storedMinX = Math.min(minLocal.x(), maxLocal.x());
        double storedMaxX = Math.max(minLocal.x(), maxLocal.x());
        double storedMinZ = Math.min(minLocal.z(), maxLocal.z());
        double storedMaxZ = Math.max(minLocal.z(), maxLocal.z());
        if (Math.abs(storedMinX + half) > ArenaSchema.SLACK_M
                || Math.abs(storedMaxX - half) > ArenaSchema.SLACK_M
                || Math.abs(storedMinZ - minZ) > ArenaSchema.SLACK_M
                || Math.abs(storedMaxZ - maxZ) > ArenaSchema.SLACK_M) {
            failures.add(label + " does not match the scaled association-football marking");
        }
    }

    private static void checkCorners(Arena arena, LocalFrame frame, List<String> failures) {
        double hx = arena.pitch().halfWidth();
        double hz = arena.pitch().halfLength();
        List<ArenaPoint> expected = List.of(
                frame.toWorld(new ArenaPoint(-hx, 0.0, -hz)),
                frame.toWorld(new ArenaPoint(hx, 0.0, -hz)),
                frame.toWorld(new ArenaPoint(-hx, 0.0, hz)),
                frame.toWorld(new ArenaPoint(hx, 0.0, hz)));
        for (ArenaPoint corner : expected) {
            boolean found = false;
            for (ArenaPoint stored : arena.markings().cornerArcs()) {
                if (horizontalDistance(corner, stored) <= ArenaSchema.SLACK_M
                        && Math.abs(stored.y() - arena.pitch().surfaceY()) <= ArenaSchema.SLACK_M) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                failures.add("A corner arc is missing or not on a pitch corner");
                return;
            }
        }
    }

    private static void checkSpawns(Arena arena, List<String> failures) {
        if (arena.spawns().spectator().isEmpty()) {
            failures.add("Missing spectator spawn");
        }
        failures.addAll(RoleSpawnRules.failures(arena, true));
        failures.addAll(RoleSpawnRules.failures(arena, false));
        LocalFrame frame = new LocalFrame(arena.pitch());
        checkTeamSpawns(arena, frame, true, failures);
        checkTeamSpawns(arena, frame, false, failures);
        for (ArenaPose spectator : arena.spawns().spectator()) {
            if (!arena.spectatorBounds().contains(spectator.point(), ArenaSchema.SLACK_M)) {
                failures.add("Spectator bounds do not contain every spectator spawn");
                break;
            }
        }
        if (arena.maxSpectators() < 0) {
            failures.add("maxSpectators must be >= 0");
        }
    }

    private static void checkTeamSpawns(Arena arena, LocalFrame frame, boolean teamASide, List<String> failures) {
        String team = teamASide ? "Team A" : "Team B";
        for (ArenaPose pose : allTeamPoses(arena.spawns(), teamASide)) {
            ArenaPoint local = frame.toLocal(pose.point());
            if (Math.abs(local.x()) > arena.pitch().halfWidth() + ArenaSchema.SLACK_M
                    || Math.abs(local.z()) > arena.pitch().halfLength() + ArenaSchema.SLACK_M) {
                failures.add(team + " spawn is outside the pitch");
                return;
            }
            if (insideNet(arena, frame, local, GoalEnd.NEGATIVE_Z) || insideNet(arena, frame, local, GoalEnd.POSITIVE_Z)) {
                failures.add(team + " spawn is inside a goal net");
                return;
            }
        }
    }

    private static void checkCameras(Arena arena, List<String> failures) {
        LocalFrame frame = new LocalFrame(arena.pitch());
        for (ArenaPose camera : arena.celebrationCameras()) {
            if (camera.point().y() + ArenaSchema.SLACK_M < arena.pitch().surfaceY()) {
                failures.add("Celebration camera is below the pitch");
                return;
            }
            ArenaPoint local = frame.toLocal(camera.point());
            if (insideNet(arena, frame, local, GoalEnd.NEGATIVE_Z) || insideNet(arena, frame, local, GoalEnd.POSITIVE_Z)) {
                failures.add("Celebration camera is inside a goal net");
                return;
            }
        }
    }

    private static void checkWorld(Arena arena, ArenaWorldAccess world, List<String> failures) {
        if (world == null) {
            return;
        }
        if (!world.isWorldLoaded(arena.worldName())) {
            failures.add("World '" + arena.worldName() + "' is not loaded");
            return;
        }
        LocalFrame frame = new LocalFrame(arena.pitch());
        double[] xs = {-arena.pitch().halfWidth(), 0.0, arena.pitch().halfWidth()};
        double[] zs = {-arena.pitch().halfLength(), 0.0, arena.pitch().halfLength()};
        for (double x : xs) {
            for (double z : zs) {
                ArenaPoint worldPoint = frame.toWorld(new ArenaPoint(x, 0.0, z));
                double sampled = world.surfacePlaneY(arena.worldName(), worldPoint.x(), worldPoint.z());
                if (!Double.isFinite(sampled)
                        || Math.abs(sampled - arena.pitch().surfaceY()) > ArenaSchema.SURFACE_SLACK_M) {
                    failures.add("Surface Y differs by more than 0.25 m across sampled pitch points");
                    return;
                }
            }
        }
    }

    private static boolean mouthsOverlap(
            LocalFrame frame, GoalSpec first, GoalEnd firstEnd, GoalSpec second, GoalEnd secondEnd) {
        ArenaPoint a = frame.toLocal(first.centre());
        ArenaPoint b = frame.toLocal(second.centre());
        boolean xOverlap = Math.abs(a.x() - b.x()) <= first.halfWidth() + second.halfWidth();
        boolean zOverlap = Math.abs(a.z() - b.z()) <= ArenaSchema.SLACK_M;
        return firstEnd != secondEnd && xOverlap && zOverlap;
    }

    private static boolean netsIntersect(Arena arena, LocalFrame frame) {
        NetBox negative = netBox(arena, frame, GoalEnd.NEGATIVE_Z);
        NetBox positive = netBox(arena, frame, GoalEnd.POSITIVE_Z);
        return negative.intersects(positive);
    }

    private static boolean insideNet(Arena arena, LocalFrame frame, ArenaPoint local, GoalEnd end) {
        return netBox(arena, frame, end).contains(local);
    }

    private static NetBox netBox(Arena arena, LocalFrame frame, GoalEnd end) {
        GoalSpec goal = arena.goal(end);
        ArenaPoint local = frame.toLocal(goal.centre());
        double half = goal.halfWidth() + Math.max(goal.postRadiusMetres(), 0.0);
        double line = frame.goalLineZ(end);
        double back = line + frame.outwardSign(end) * Math.max(goal.depthMetres(), 0.0);
        return new NetBox(
                local.x() - half,
                local.x() + half,
                Math.min(line, back),
                Math.max(line, back),
                0.0,
                Math.max(goal.heightMetres(), 0.0));
    }

    private static List<ArenaPose> allTeamPoses(ArenaSpawns spawns, boolean teamASide) {
        List<ArenaPose> poses = new ArrayList<>(spawns.generic(teamASide).values());
        for (Map.Entry<TacticalRole, Map<Integer, ArenaPose>> entry : spawns.team(teamASide).entrySet()) {
            poses.addAll(entry.getValue().values());
        }
        return poses;
    }

    private static double scaled(Arena arena, double ifabMetres, boolean lengthAxis) {
        if (arena.rulesPreset() == RulesPreset.OFFICIAL) {
            return ifabMetres;
        }
        double scale = lengthAxis
                ? arena.pitch().lengthMetres() / ArenaSchema.REFERENCE_LENGTH_M
                : arena.pitch().widthMetres() / ArenaSchema.REFERENCE_WIDTH_M;
        return ifabMetres * scale;
    }

    private static double minLength(MatchFormat format) {
        return switch (format) {
            case ONE_V_ONE, FREE_PLAY -> 24.0;
            case TWO_V_TWO -> 32.0;
            case THREE_V_THREE -> 40.0;
            case FIVE_V_FIVE -> 50.0;
            case SEVEN_V_SEVEN -> 64.0;
            case ELEVEN_V_ELEVEN -> 90.0;
        };
    }

    private static double minWidth(MatchFormat format) {
        return switch (format) {
            case ONE_V_ONE, FREE_PLAY -> 16.0;
            case TWO_V_TWO -> 20.0;
            case THREE_V_THREE -> 24.0;
            case FIVE_V_FIVE -> 32.0;
            case SEVEN_V_SEVEN -> 40.0;
            case ELEVEN_V_ELEVEN -> 45.0;
        };
    }

    private static double angleDelta(double first, double second) {
        double delta = Math.abs(first - second) % 360.0;
        return delta > 180.0 ? 360.0 - delta : delta;
    }

    private static double horizontalDistance(ArenaPoint first, ArenaPoint second) {
        return Math.hypot(first.x() - second.x(), first.z() - second.z());
    }

    private record NetBox(double minX, double maxX, double minZ, double maxZ, double minY, double maxY) {

        boolean contains(ArenaPoint local) {
            return local.x() >= minX
                    && local.x() <= maxX
                    && local.z() >= minZ
                    && local.z() <= maxZ
                    && local.y() >= minY
                    && local.y() <= maxY + ArenaSchema.SLACK_M;
        }

        boolean intersects(NetBox other) {
            return minX <= other.maxX
                    && maxX >= other.minX
                    && minZ <= other.maxZ
                    && maxZ >= other.minZ
                    && minY <= other.maxY
                    && maxY >= other.minY;
        }
    }
}
