package io.github.leogalli.velin.core.arena;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.leogalli.velin.api.arena.ValidationStatus;
import org.junit.jupiter.api.Test;

class ArenaGeometryValidatorTest {

    private final ArenaGeometryValidator validator = new ArenaGeometryValidator();

    @Test
    void acceptsLegalIfabPitch() {
        ValidationStatus status = validator.validate(ArenaFixtures.ifab(), new FakeArenaWorldAccess(true, 64.0));
        assertTrue(status.valid(), status.failures().toString());
    }

    @Test
    void rejectsInvertedBounds() {
        Arena arena = ArenaReader.read(ArenaDocuments.parse(ArenaFixtures.ifabYaml(64.0, 2.00, true), "riverside.yml"));
        ValidationStatus status = validator.validate(arena);
        assertFalse(status.valid());
        assertTrue(status.failures().stream().anyMatch(failure -> failure.contains("Inverted pitch bounds")));
    }

    @Test
    void rejectsShortNetDepth() {
        Arena arena = ArenaReader.read(ArenaDocuments.parse(ArenaFixtures.ifabYaml(64.0, 1.00, false), "riverside.yml"));
        ValidationStatus status = validator.validate(arena);
        assertFalse(status.valid());
        assertTrue(status.failures().stream().anyMatch(failure -> failure.contains("depth must be at least 1.50 m")));
    }

    @Test
    void rejectsOverlappingGoals() {
        String yaml = ArenaFixtures.ifabYaml()
                .replace("centre: {x: 0.0, y: 64.0, z: -52.5}", "centre: {x: 0.0, y: 64.0, z: 52.5}")
                .replace("facingYaw: 180.0", "facingYaw: 0.0");
        Arena arena = ArenaReader.read(ArenaDocuments.parse(yaml, "riverside.yml"));
        ValidationStatus status = validator.validate(arena);
        assertFalse(status.valid());
        assertTrue(status.failures().stream().anyMatch(failure -> failure.contains("overlap")
                || failure.contains("not on its goal line")
                || failure.contains("posts sit inside")));
    }

    @Test
    void rejectsMissingRoleSpawns() {
        String yaml = ArenaFixtures.ifabYaml().replace("formats:\n  - free_play", "formats:\n  - 5v5");
        Arena arena = ArenaReader.read(ArenaDocuments.parse(yaml, "riverside.yml"));
        ValidationStatus status = validator.validate(arena);
        assertFalse(status.valid());
        assertTrue(status.failures().stream().anyMatch(failure -> failure.contains("GOALKEEPER")));
    }

    @Test
    void rejectsUnloadedWorld() {
        ValidationStatus status = validator.validate(ArenaFixtures.ifab(), new FakeArenaWorldAccess(false, 64.0));
        assertFalse(status.valid());
        assertTrue(status.failures().stream().anyMatch(failure -> failure.contains("not loaded")));
    }
}
