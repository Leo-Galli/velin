package io.github.leogalli.velin.api.arena;

import io.github.leogalli.velin.api.ball.PhysicsPreset;
import io.github.leogalli.velin.api.ball.SurfaceType;
import io.github.leogalli.velin.api.match.MatchFormat;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable public snapshot of an arena.
 *
 * @param id arena identity
 * @param displayName player-facing name
 * @param worldName Bukkit world name
 * @param enabled whether the arena currently accepts players
 * @param formats enabled match formats
 * @param rulesPreset active rules preset
 * @param physicsPreset active physics preset
 * @param surface playing surface
 * @param pitch pitch bounds
 * @param negativeZGoal goal defended by Team A in the first half
 * @param positiveZGoal goal defended by Team B in the first half
 * @param validation last validation result
 */
public record ArenaSnapshot(
        ArenaId id,
        String displayName,
        String worldName,
        boolean enabled,
        Set<MatchFormat> formats,
        RulesPreset rulesPreset,
        PhysicsPreset physicsPreset,
        SurfaceType surface,
        PitchBounds pitch,
        GoalVolume negativeZGoal,
        GoalVolume positiveZGoal,
        ValidationStatus validation) {

    /**
     * Copies collections and rejects blank names.
     */
    public ArenaSnapshot {
        Objects.requireNonNull(id, "id");
        displayName = requireText(displayName, "displayName");
        worldName = requireText(worldName, "worldName");
        Objects.requireNonNull(formats, "formats");
        formats = Set.copyOf(formats);
        if (formats.isEmpty()) {
            throw new IllegalArgumentException("formats must not be empty");
        }
        Objects.requireNonNull(rulesPreset, "rulesPreset");
        Objects.requireNonNull(physicsPreset, "physicsPreset");
        Objects.requireNonNull(surface, "surface");
        Objects.requireNonNull(pitch, "pitch");
        Objects.requireNonNull(negativeZGoal, "negativeZGoal");
        Objects.requireNonNull(positiveZGoal, "positiveZGoal");
        Objects.requireNonNull(validation, "validation");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }

    /**
     * Goal volumes as an unmodifiable list in negative-Z then positive-Z order.
     *
     * @return the two goal volumes
     */
    public List<GoalVolume> goals() {
        return List.of(negativeZGoal, positiveZGoal);
    }
}
