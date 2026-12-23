package io.github.leogalli.velin.core.arena;

import io.github.leogalli.velin.api.match.MatchFormat;
import io.github.leogalli.velin.api.match.TacticalRole;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

/**
 * Writes the stored YAML form of an arena. JSON imports convert through this writer.
 */
public final class ArenaWriter {

    private ArenaWriter() {
    }

    /**
     * Writes {@code arena} as schema-version-1 YAML.
     *
     * @param arena arena
     * @param file destination YAML file
     */
    public static void write(Arena arena, Path file) {
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        options.setPrettyFlow(true);
        options.setIndent(2);
        Yaml yaml = new Yaml(options);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, yaml.dump(toMap(arena)), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new ArenaParseException("Cannot write " + file.getFileName(), exception);
        }
    }

    static Map<String, Object> toMap(Arena arena) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("schemaVersion", arena.schemaVersion());
        root.put("id", arena.id().value());
        root.put("displayName", arena.displayName());
        root.put("world", arena.worldName());
        root.put("enabled", arena.enabledRequested());
        List<String> formats = new ArrayList<>();
        for (MatchFormat format : arena.formats()) {
            formats.add(format.id());
        }
        root.put("formats", formats);
        root.put("rulesPreset", arena.rulesPreset().name());
        root.put("physicsPreset", arena.physicsPreset().name());
        root.put("surface", arena.surface().name());
        Map<String, Object> pitch = new LinkedHashMap<>();
        pitch.put("centre", point(arena.pitch().centre()));
        pitch.put("length", arena.pitch().lengthMetres());
        pitch.put("width", arena.pitch().widthMetres());
        pitch.put("yaw", arena.pitch().yawDegrees());
        pitch.put("surfaceY", arena.pitch().surfaceY());
        root.put("pitch", pitch);
        Map<String, Object> goals = new LinkedHashMap<>();
        goals.put("negativeZ", goal(arena.negativeZGoal()));
        goals.put("positiveZ", goal(arena.positiveZGoal()));
        root.put("goals", goals);
        root.put("penaltyAreas", ends(arena.markings().negativeZPenaltyArea(), arena.markings().positiveZPenaltyArea()));
        root.put("goalAreas", ends(arena.markings().negativeZGoalArea(), arena.markings().positiveZGoalArea()));
        root.put("centreSpot", point(arena.markings().centreSpot()));
        Map<String, Object> marks = new LinkedHashMap<>();
        marks.put("negativeZ", point(arena.markings().negativeZPenaltyMark()));
        marks.put("positiveZ", point(arena.markings().positiveZPenaltyMark()));
        root.put("penaltyMarks", marks);
        List<Map<String, Object>> corners = new ArrayList<>();
        for (ArenaPoint corner : arena.markings().cornerArcs()) {
            corners.add(point(corner));
        }
        root.put("cornerArcs", corners);
        Map<String, Object> spawns = new LinkedHashMap<>();
        spawns.put("teamA", team(arena.spawns(), true));
        spawns.put("teamB", team(arena.spawns(), false));
        List<Map<String, Object>> spectators = new ArrayList<>();
        for (ArenaPose pose : arena.spawns().spectator()) {
            spectators.add(pose(pose));
        }
        spawns.put("spectator", spectators);
        root.put("spawns", spawns);
        Map<String, Object> lobby = new LinkedHashMap<>();
        lobby.put("spawn", pose(arena.spawns().lobby()));
        if (arena.spawns().waitingRegion() != null) {
            lobby.put("waitingRegion", box(arena.spawns().waitingRegion()));
        }
        root.put("lobby", lobby);
        List<Map<String, Object>> cameras = new ArrayList<>();
        for (ArenaPose pose : arena.celebrationCameras()) {
            cameras.add(pose(pose));
        }
        root.put("celebrationCameras", cameras);
        root.put("spectatorBounds", box(arena.spectatorBounds()));
        root.put("wallsEnabled", arena.wallsEnabled());
        root.put("snapshotRestore", arena.snapshotRestore());
        root.put("maxSpectators", arena.maxSpectators());
        return root;
    }

    private static Map<String, Object> ends(AxisBox negative, AxisBox positive) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("negativeZ", box(negative));
        map.put("positiveZ", box(positive));
        return map;
    }

    private static Map<String, Object> team(ArenaSpawns spawns, boolean teamA) {
        Map<String, Object> map = new LinkedHashMap<>();
        if (!spawns.generic(teamA).isEmpty()) {
            map.put("GENERIC", slots(spawns.generic(teamA)));
        }
        for (Map.Entry<TacticalRole, Map<Integer, ArenaPose>> entry : spawns.team(teamA).entrySet()) {
            map.put(entry.getKey().name(), slots(entry.getValue()));
        }
        return map;
    }

    private static Map<String, Object> slots(Map<Integer, ArenaPose> slots) {
        Map<String, Object> map = new LinkedHashMap<>();
        slots.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> map.put(Integer.toString(entry.getKey()), pose(entry.getValue())));
        return map;
    }

    private static Map<String, Object> goal(GoalSpec goal) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("centre", point(goal.centre()));
        map.put("facingYaw", goal.facingYawDegrees());
        map.put("width", goal.widthMetres());
        map.put("height", goal.heightMetres());
        map.put("depth", goal.depthMetres());
        map.put("postRadius", goal.postRadiusMetres());
        return map;
    }

    private static Map<String, Object> box(AxisBox box) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("min", point(box.min()));
        map.put("max", point(box.max()));
        return map;
    }

    private static Map<String, Object> point(ArenaPoint point) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("x", point.x());
        map.put("y", point.y());
        map.put("z", point.z());
        return map;
    }

    private static Map<String, Object> pose(ArenaPose pose) {
        Map<String, Object> map = point(pose.point());
        map.put("yaw", pose.yawDegrees());
        map.put("pitch", pose.pitchDegrees());
        return map;
    }
}
