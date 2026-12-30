package io.github.leogalli.velin.core.arena;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.api.arena.RulesPreset;
import io.github.leogalli.velin.api.ball.PhysicsPreset;
import io.github.leogalli.velin.api.ball.SurfaceType;
import io.github.leogalli.velin.api.match.MatchFormat;
import java.util.List;
import java.util.Set;

/**
 * In-memory arena loaded from a versioned YAML or JSON document.
 *
 * @param schemaVersion schema version, currently {@code 1}
 * @param id arena identity
 * @param displayName player-facing name
 * @param worldName Bukkit world name
 * @param enabledRequested enable flag stored on disk
 * @param formats enabled match formats
 * @param rulesPreset rules preset
 * @param physicsPreset physics preset
 * @param surface playing surface
 * @param pitch pitch rectangle
 * @param negativeZGoal first-half Team A goal
 * @param positiveZGoal first-half Team B goal
 * @param markings pitch markings
 * @param spawns spawn poses
 * @param celebrationCameras celebration camera poses
 * @param spectatorBounds spectator clamp volume
 * @param wallsEnabled wall rebound flag
 * @param snapshotRestore optional block snapshot restore, default {@code false}
 * @param maxSpectators spectator slot cap
 */
public record Arena(
        int schemaVersion,
        ArenaId id,
        String displayName,
        String worldName,
        boolean enabledRequested,
        Set<MatchFormat> formats,
        RulesPreset rulesPreset,
        PhysicsPreset physicsPreset,
        SurfaceType surface,
        PitchSpec pitch,
        GoalSpec negativeZGoal,
        GoalSpec positiveZGoal,
        ArenaMarkings markings,
        ArenaSpawns spawns,
        List<ArenaPose> celebrationCameras,
        AxisBox spectatorBounds,
        boolean wallsEnabled,
        boolean snapshotRestore,
        int maxSpectators) {

    /**
     * Copies collections and rejects nulls or blank names.
     */
    public Arena {
        if (id == null
                || displayName == null
                || worldName == null
                || formats == null
                || rulesPreset == null
                || physicsPreset == null
                || surface == null
                || pitch == null
                || negativeZGoal == null
                || positiveZGoal == null
                || markings == null
                || spawns == null
                || celebrationCameras == null
                || spectatorBounds == null) {
            throw new IllegalArgumentException("Arena fields must not be null");
        }
        if (displayName.isBlank() || worldName.isBlank()) {
            throw new IllegalArgumentException("displayName and worldName must not be blank");
        }
        formats = Set.copyOf(formats);
        celebrationCameras = List.copyOf(celebrationCameras);
    }

    /**
     * Goal at the given end.
     *
     * @param end goal end
     * @return stored goal
     */
    public GoalSpec goal(GoalEnd end) {
        return end == GoalEnd.NEGATIVE_Z ? negativeZGoal : positiveZGoal;
    }

    /**
     * Copy with a new enable flag written to disk.
     *
     * @param enabledRequested enable flag
     * @return copy
     */
    public Arena withEnabledRequested(boolean enabledRequested) {
        return new Arena(
                schemaVersion,
                id,
                displayName,
                worldName,
                enabledRequested,
                formats,
                rulesPreset,
                physicsPreset,
                surface,
                pitch,
                negativeZGoal,
                positiveZGoal,
                markings,
                spawns,
                celebrationCameras,
                spectatorBounds,
                wallsEnabled,
                snapshotRestore,
                maxSpectators);
    }
}
