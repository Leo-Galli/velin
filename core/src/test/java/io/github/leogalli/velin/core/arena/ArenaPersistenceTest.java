package io.github.leogalli.velin.core.arena;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.leogalli.velin.api.arena.ArenaId;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ArenaPersistenceTest {

    @TempDir
    Path tempDir;

    @Test
    void schemaVersionOneLoadsFromYamlAndJson() throws Exception {
        Path arenas = tempDir.resolve("arenas");
        Files.createDirectories(arenas);
        Files.writeString(arenas.resolve("riverside.yml"), ArenaFixtures.ifabYaml(), StandardCharsets.UTF_8);
        Arena yaml = ArenaReader.read(ArenaDocuments.load(arenas.resolve("riverside.yml")));
        assertEquals(ArenaId.of("riverside"), yaml.id());
        assertEquals(1, yaml.schemaVersion());

        Path jsonFile = tempDir.resolve("copy.json");
        Files.writeString(jsonFile, toJson(yaml), StandardCharsets.UTF_8);
        Arena json = ArenaReader.read(ArenaDocuments.load(jsonFile));
        assertEquals(yaml.id(), json.id());
        assertEquals(yaml.pitch().lengthMetres(), json.pitch().lengthMetres());
    }

    @Test
    void unknownAndMissingKeysFailClosed() {
        String unknown = ArenaFixtures.ifabYaml() + "extraKey: true\n";
        ArenaParseException unknownError =
                assertThrows(ArenaParseException.class, () -> ArenaReader.read(ArenaDocuments.parse(unknown, "bad.yml")));
        assertTrue(unknownError.getMessage().contains("unknown key"));

        String missing = ArenaFixtures.ifabYaml().replace("displayName: Riverside\n", "");
        ArenaParseException missingError =
                assertThrows(ArenaParseException.class, () -> ArenaReader.read(ArenaDocuments.parse(missing, "bad.yml")));
        assertTrue(missingError.getMessage().contains("missing required key"));
    }

    @Test
    void invalidArenaCannotBeEnabled() throws Exception {
        Path arenas = tempDir.resolve("arenas");
        Files.createDirectories(arenas);
        Files.writeString(
                arenas.resolve("riverside.yml"), ArenaFixtures.ifabYaml(64.0, 1.00, false), StandardCharsets.UTF_8);
        FakeArenaWorldAccess world = new FakeArenaWorldAccess(true, 64.0);
        ArenaRegistry registry = new ArenaRegistry(arenas, world, ArenaOccupancy.IDLE);
        registry.loadAll();
        ArenaServiceImpl service = new ArenaServiceImpl(registry);
        assertFalse(service.enable(ArenaId.of("riverside")));
        assertFalse(registry.find(ArenaId.of("riverside")).orElseThrow().enabled());
        assertFalse(service.validate(ArenaId.of("riverside")).valid());
    }

    @Test
    void resetCleansEntitiesAndHonoursSnapshotFlag() throws Exception {
        Path arenas = tempDir.resolve("arenas");
        Files.createDirectories(arenas);
        Files.writeString(arenas.resolve("riverside.yml"), ArenaFixtures.ifabYaml(), StandardCharsets.UTF_8);
        FakeArenaWorldAccess world = new FakeArenaWorldAccess(true, 64.0);
        ArenaRegistry registry = new ArenaRegistry(arenas, world, ArenaOccupancy.IDLE);
        registry.loadAll();
        registry.validate(ArenaId.of("riverside"));
        assertTrue(registry.enable(ArenaId.of("riverside")));
        registry.disable(ArenaId.of("riverside"));
        assertEquals(1, world.resets().size());
        assertEquals(0, world.captured());
        assertFalse(registry.find(ArenaId.of("riverside")).orElseThrow().enabled());
    }

    private static String toJson(Arena arena) {
        StringBuilder json = new StringBuilder();
        json.append("{\n");
        var map = ArenaWriter.toMap(arena);
        appendMap(json, map, 1);
        json.append("}\n");
        return json.toString();
    }

    @SuppressWarnings("unchecked")
    private static void appendMap(StringBuilder json, java.util.Map<String, Object> map, int indent) {
        int index = 0;
        for (var entry : map.entrySet()) {
            json.append("  ".repeat(indent)).append('"').append(entry.getKey()).append("\": ");
            appendValue(json, entry.getValue(), indent);
            if (++index < map.size()) {
                json.append(',');
            }
            json.append('\n');
        }
    }

    @SuppressWarnings("unchecked")
    private static void appendValue(StringBuilder json, Object value, int indent) {
        if (value instanceof String text) {
            json.append('"').append(text).append('"');
            return;
        }
        if (value instanceof Number || value instanceof Boolean) {
            json.append(value);
            return;
        }
        if (value instanceof java.util.Map<?, ?> nested) {
            json.append("{\n");
            appendMap(json, (java.util.Map<String, Object>) nested, indent + 1);
            json.append("  ".repeat(indent)).append('}');
            return;
        }
        if (value instanceof java.util.List<?> list) {
            json.append("[\n");
            for (int i = 0; i < list.size(); i++) {
                json.append("  ".repeat(indent + 1));
                appendValue(json, list.get(i), indent + 1);
                if (i + 1 < list.size()) {
                    json.append(',');
                }
                json.append('\n');
            }
            json.append("  ".repeat(indent)).append(']');
            return;
        }
        throw new IllegalArgumentException("Unsupported JSON value");
    }
}
