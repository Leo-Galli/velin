package io.github.leogalli.velin.core.arena;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.api.arena.RulesPreset;
import io.github.leogalli.velin.api.ball.PhysicsPreset;
import io.github.leogalli.velin.api.ball.SurfaceType;
import io.github.leogalli.velin.api.match.MatchFormat;
import io.github.leogalli.velin.api.match.TacticalRole;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Strict schema-version-1 reader. Unknown keys and missing required keys fail the load.
 */
public final class ArenaReader {

    private static final Set<String> ROOT_REQUIRED = Set.of(
            "schemaVersion",
            "id",
            "displayName",
            "world",
            "enabled",
            "formats",
            "rulesPreset",
            "physicsPreset",
            "surface",
            "pitch",
            "goals",
            "penaltyAreas",
            "goalAreas",
            "centreSpot",
            "penaltyMarks",
            "cornerArcs",
            "spawns",
            "lobby",
            "celebrationCameras",
            "spectatorBounds",
            "wallsEnabled",
            "maxSpectators");
    private static final Set<String> ROOT_OPTIONAL = Set.of("snapshotRestore");
    private static final Set<String> POINT_KEYS = Set.of("x", "y", "z");
    private static final Set<String> POSE_REQUIRED = Set.of("x", "y", "z");
    private static final Set<String> POSE_OPTIONAL = Set.of("yaw", "pitch");
    private static final Set<String> BOX_KEYS = Set.of("min", "max");
    private static final Set<String> GOAL_KEYS =
            Set.of("centre", "facingYaw", "width", "height", "depth", "postRadius");
    private static final Set<String> END_KEYS = Set.of("negativeZ", "positiveZ");
    private static final Set<String> SPAWN_REQUIRED = Set.of("teamA", "teamB", "spectator");
    private static final Set<String> LOBBY_REQUIRED = Set.of("spawn");
    private static final Set<String> LOBBY_OPTIONAL = Set.of("waitingRegion");

    private ArenaReader() {
    }

    /**
     * Parses a document tree into an arena.
     *
     * @param document root mapping
     * @return arena
     */
    public static Arena read(Object document) {
        StrictMap root = StrictMap.root(document);
        root.requireExactKeys(ROOT_REQUIRED, ROOT_OPTIONAL);
        int schemaVersion = root.integer("schemaVersion");
        if (schemaVersion != ArenaSchema.VERSION) {
            throw new ArenaParseException("Unsupported schemaVersion " + schemaVersion);
        }
        ArenaId id;
        try {
            id = ArenaId.of(root.string("id"));
        } catch (IllegalArgumentException exception) {
            throw new ArenaParseException(exception.getMessage(), exception);
        }
        return new Arena(
                schemaVersion,
                id,
                root.string("displayName"),
                root.string("world"),
                root.bool("enabled"),
                formats(root.list("formats")),
                root.enumerate("rulesPreset", RulesPreset.class),
                root.enumerate("physicsPreset", PhysicsPreset.class),
                root.enumerate("surface", SurfaceType.class),
                pitch(root.child("pitch")),
                goal(goals(root), "negativeZ"),
                goal(goals(root), "positiveZ"),
                markings(root),
                spawns(root),
                cameras(root.list("celebrationCameras")),
                box(root.child("spectatorBounds")),
                root.bool("wallsEnabled"),
                root.boolOrDefault("snapshotRestore", false),
                root.integer("maxSpectators"));
    }

    private static Set<MatchFormat> formats(List<Object> raw) {
        if (raw.isEmpty()) {
            throw new ArenaParseException("formats must not be empty");
        }
        EnumSet<MatchFormat> formats = EnumSet.noneOf(MatchFormat.class);
        for (Object entry : raw) {
            if (!(entry instanceof String text)) {
                throw new ArenaParseException("formats entries must be strings");
            }
            formats.add(parseFormat(text));
        }
        return formats;
    }

    private static MatchFormat parseFormat(String raw) {
        String normalized = StrictMap.normalizeFormat(raw);
        for (MatchFormat format : MatchFormat.values()) {
            if (format.id().equals(normalized) || format.name().equalsIgnoreCase(raw)) {
                return format;
            }
        }
        throw new ArenaParseException("Unknown format '" + raw + "'");
    }

    private static PitchSpec pitch(StrictMap pitch) {
        boolean centreForm = pitch.has("centre") || pitch.has("length") || pitch.has("width") || pitch.has("yaw");
        boolean cornerForm = pitch.has("cornerA") || pitch.has("cornerB");
        boolean boundsForm = pitch.has("min") || pitch.has("max");
        int forms = (centreForm ? 1 : 0) + (cornerForm ? 1 : 0) + (boundsForm ? 1 : 0);
        if (forms != 1) {
            throw new ArenaParseException(
                    "pitch must use exactly one of centre/length/width/yaw, cornerA/cornerB, or min/max");
        }
        if (!pitch.has("surfaceY")) {
            throw new ArenaParseException("pitch is missing required key 'surfaceY'");
        }
        double surfaceY = pitch.decimal("surfaceY");
        if (centreForm) {
            pitch.requireExactKeys(Set.of("centre", "length", "width", "yaw", "surfaceY"), Set.of());
            return new PitchSpec(
                    point(pitch.child("centre")),
                    pitch.decimal("length"),
                    pitch.decimal("width"),
                    pitch.decimal("yaw"),
                    surfaceY,
                    false);
        }
        if (cornerForm) {
            pitch.requireExactKeys(Set.of("cornerA", "cornerB", "surfaceY"), Set.of("yaw"));
            ArenaPoint a = point(pitch.child("cornerA"));
            ArenaPoint b = point(pitch.child("cornerB"));
            double yaw = pitch.has("yaw") ? pitch.decimal("yaw") : 0.0;
            return pitchFromCorners(a, b, yaw, surfaceY, false);
        }
        pitch.requireExactKeys(Set.of("min", "max", "surfaceY"), Set.of("yaw"));
        ArenaPoint min = point(pitch.child("min"));
        ArenaPoint max = point(pitch.child("max"));
        boolean inverted = min.x() > max.x() || min.y() > max.y() || min.z() > max.z();
        double yaw = pitch.has("yaw") ? pitch.decimal("yaw") : 0.0;
        return pitchFromCorners(min, max, yaw, surfaceY, inverted);
    }

    private static PitchSpec pitchFromCorners(
            ArenaPoint a, ArenaPoint b, double yaw, double surfaceY, boolean inverted) {
        double minX = Math.min(a.x(), b.x());
        double maxX = Math.max(a.x(), b.x());
        double minZ = Math.min(a.z(), b.z());
        double maxZ = Math.max(a.z(), b.z());
        double width = maxX - minX;
        double length = maxZ - minZ;
        ArenaPoint centre = new ArenaPoint((minX + maxX) * 0.5, surfaceY, (minZ + maxZ) * 0.5);
        return new PitchSpec(centre, length, width, yaw, surfaceY, inverted);
    }

    private static StrictMap goals(StrictMap root) {
        StrictMap goals = root.child("goals");
        goals.requireExactKeys(END_KEYS, Set.of());
        return goals;
    }

    private static GoalSpec goal(StrictMap goals, String end) {
        StrictMap goal = goals.child(end);
        goal.requireExactKeys(GOAL_KEYS, Set.of());
        return new GoalSpec(
                point(goal.child("centre")),
                goal.decimal("facingYaw"),
                goal.decimal("width"),
                goal.decimal("height"),
                goal.decimal("depth"),
                goal.decimal("postRadius"));
    }

    private static ArenaMarkings markings(StrictMap root) {
        StrictMap penalty = root.child("penaltyAreas");
        penalty.requireExactKeys(END_KEYS, Set.of());
        StrictMap goalAreas = root.child("goalAreas");
        goalAreas.requireExactKeys(END_KEYS, Set.of());
        StrictMap marks = root.child("penaltyMarks");
        marks.requireExactKeys(END_KEYS, Set.of());
        List<ArenaPoint> corners = new ArrayList<>();
        for (Object entry : root.list("cornerArcs")) {
            corners.add(point(StrictMap.section("cornerArcs[]", entry)));
        }
        return new ArenaMarkings(
                box(penalty.child("negativeZ")),
                box(penalty.child("positiveZ")),
                box(goalAreas.child("negativeZ")),
                box(goalAreas.child("positiveZ")),
                point(root.child("centreSpot")),
                point(marks.child("negativeZ")),
                point(marks.child("positiveZ")),
                corners);
    }

    private static ArenaSpawns spawns(StrictMap root) {
        StrictMap spawns = root.child("spawns");
        spawns.requireExactKeys(SPAWN_REQUIRED, Set.of());
        StrictMap lobby = root.child("lobby");
        lobby.requireExactKeys(LOBBY_REQUIRED, LOBBY_OPTIONAL);
        TeamSlots teamA = teamSlots(spawns.child("teamA"), "spawns.teamA");
        TeamSlots teamB = teamSlots(spawns.child("teamB"), "spawns.teamB");
        List<ArenaPose> spectators = new ArrayList<>();
        for (Object entry : spawns.list("spectator")) {
            spectators.add(pose(StrictMap.section("spawns.spectator[]", entry)));
        }
        AxisBox waiting = lobby.has("waitingRegion") ? box(lobby.child("waitingRegion")) : null;
        return new ArenaSpawns(
                teamA.roles,
                teamB.roles,
                teamA.generic,
                teamB.generic,
                spectators,
                pose(lobby.child("spawn")),
                waiting);
    }

    private static TeamSlots teamSlots(StrictMap team, String path) {
        Map<TacticalRole, Map<Integer, ArenaPose>> roles = new EnumMap<>(TacticalRole.class);
        Map<Integer, ArenaPose> generic = new LinkedHashMap<>();
        for (String key : team.keys()) {
            if ("GENERIC".equals(key) || "OUTFIELD".equals(key)) {
                generic.putAll(slots(team.child(key), path + "." + key));
                continue;
            }
            TacticalRole role;
            try {
                role = TacticalRole.valueOf(key);
            } catch (IllegalArgumentException exception) {
                throw new ArenaParseException(path + " has unknown role '" + key + "'", exception);
            }
            roles.put(role, slots(team.child(key), path + "." + key));
        }
        return new TeamSlots(roles, generic);
    }

    private static Map<Integer, ArenaPose> slots(StrictMap slots, String path) {
        Map<Integer, ArenaPose> parsed = new LinkedHashMap<>();
        for (String key : slots.keys()) {
            int slot = StrictMap.parseSlot(key, path);
            parsed.put(slot, pose(slots.child(key)));
        }
        return parsed;
    }

    private static List<ArenaPose> cameras(List<Object> raw) {
        List<ArenaPose> cameras = new ArrayList<>();
        for (Object entry : raw) {
            cameras.add(pose(StrictMap.section("celebrationCameras[]", entry)));
        }
        return cameras;
    }

    private static AxisBox box(StrictMap box) {
        box.requireExactKeys(BOX_KEYS, Set.of());
        return new AxisBox(point(box.child("min")), point(box.child("max")));
    }

    private static ArenaPoint point(StrictMap point) {
        point.requireExactKeys(POINT_KEYS, Set.of());
        return new ArenaPoint(point.decimal("x"), point.decimal("y"), point.decimal("z"));
    }

    private static ArenaPose pose(StrictMap pose) {
        pose.requireExactKeys(POSE_REQUIRED, POSE_OPTIONAL);
        double yaw = pose.has("yaw") ? pose.decimal("yaw") : 0.0;
        double pitch = pose.has("pitch") ? pose.decimal("pitch") : 0.0;
        return new ArenaPose(new ArenaPoint(pose.decimal("x"), pose.decimal("y"), pose.decimal("z")), yaw, pitch);
    }

    private record TeamSlots(Map<TacticalRole, Map<Integer, ArenaPose>> roles, Map<Integer, ArenaPose> generic) {
    }
}
