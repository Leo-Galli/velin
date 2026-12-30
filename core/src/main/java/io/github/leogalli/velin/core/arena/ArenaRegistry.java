package io.github.leogalli.velin.core.arena;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.api.arena.ArenaSnapshot;
import io.github.leogalli.velin.api.arena.GoalVolume;
import io.github.leogalli.velin.api.arena.PitchBounds;
import io.github.leogalli.velin.api.arena.ValidationStatus;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads, validates, enables, and resets arenas from the plugin data folder.
 *
 * <p>Invalid files fail closed: they are recorded as failures and never enabled.
 * Reload refuses to replace an arena that currently has a live match.
 */
public final class ArenaRegistry {

    private final Path arenasDirectory;
    private final ArenaWorldAccess world;
    private final ArenaOccupancy occupancy;
    private final ArenaGeometryValidator validator = new ArenaGeometryValidator();
    private final ArenaReset reset;
    private final Map<String, LoadedArena> loaded = new ConcurrentHashMap<>();
    private final List<FailedArenaFile> failed = new ArrayList<>();

    /**
     * Creates a registry.
     *
     * @param arenasDirectory {@code arenas/} folder
     * @param world world access
     * @param occupancy live-match probe
     */
    public ArenaRegistry(Path arenasDirectory, ArenaWorldAccess world, ArenaOccupancy occupancy) {
        this.arenasDirectory = Objects.requireNonNull(arenasDirectory, "arenasDirectory");
        this.world = Objects.requireNonNull(world, "world");
        this.occupancy = Objects.requireNonNull(occupancy, "occupancy");
        this.reset = new ArenaReset(world, arenasDirectory);
    }

    /**
     * Creates the arenas directory and loads every supported file.
     *
     * @return load summary
     */
    public synchronized LoadReport loadAll() {
        try {
            Files.createDirectories(arenasDirectory);
        } catch (IOException exception) {
            throw new ArenaParseException("Cannot create arenas directory", exception);
        }
        return reload();
    }

    /**
     * Reloads arenas from disk. Occupied arenas keep their live instance.
     *
     * @return load summary
     */
    public synchronized LoadReport reload() {
        IndexedFiles indexed = indexFiles();
        Map<String, Path> files = indexed.selected();
        List<FailedArenaFile> nextFailed = new ArrayList<>(indexed.failed());
        Map<String, LoadedArena> nextLoaded = new LinkedHashMap<>();
        List<String> refused = new ArrayList<>();
        for (Map.Entry<String, LoadedArena> current : loaded.entrySet()) {
            if (occupancy.hasLiveMatch(current.getValue().arena().id())) {
                nextLoaded.put(current.getKey(), current.getValue());
                refused.add(current.getKey());
            }
        }
        for (Map.Entry<String, Path> entry : files.entrySet()) {
            String stem = entry.getKey();
            if (refused.contains(stem)) {
                continue;
            }
            Path file = entry.getValue();
            try {
                Arena arena = ArenaReader.read(ArenaDocuments.load(file));
                if (!arena.id().value().equals(stem)) {
                    throw new ArenaParseException(
                            file.getFileName() + " id '" + arena.id().value() + "' does not match the file name");
                }
                if (ArenaDocuments.json(file)) {
                    ArenaWriter.write(arena, arenasDirectory.resolve(stem + ".yml"));
                }
                // File IO stays off the region thread. Geometry is checked now;
                // live surface sampling and enable happen later on the arena region.
                ValidationStatus status = validator.validate(arena, null);
                nextLoaded.put(stem, new LoadedArena(arena, false, status));
            } catch (ArenaParseException | IllegalArgumentException exception) {
                nextFailed.add(new FailedArenaFile(file.getFileName().toString(), exception.getMessage()));
            }
        }
        for (LoadedArena previous : loaded.values()) {
            if (!nextLoaded.containsKey(previous.arena().id().value())
                    && !occupancy.hasLiveMatch(previous.arena().id())) {
                reset.reset(previous.arena());
            }
        }
        loaded.clear();
        loaded.putAll(nextLoaded);
        failed.clear();
        failed.addAll(nextFailed);
        return new LoadReport(List.copyOf(loaded.values()), List.copyOf(failed), List.copyOf(refused));
    }

    /**
     * Loaded arenas in insertion order is not guaranteed; callers should sort by id.
     *
     * @return loaded arenas
     */
    public List<LoadedArena> loaded() {
        return loaded.values().stream()
                .sorted((left, right) -> left.arena().id().value().compareTo(right.arena().id().value()))
                .toList();
    }

    /**
     * Files that failed schema validation on the last load.
     *
     * @return failed files
     */
    public synchronized List<FailedArenaFile> failed() {
        return List.copyOf(failed);
    }

    /**
     * Arenas directory used by setup save.
     *
     * @return directory
     */
    public Path arenasDirectory() {
        return arenasDirectory;
    }

    /**
     * Replaces a loaded arena after a setup save. The arena stays disabled until
     * {@link #enable(ArenaId)} succeeds.
     *
     * @param arena stored arena
     */
    public synchronized void replace(Arena arena) {
        LoadedArena current = loaded.get(arena.id().value());
        if (current != null && current.enabled()) {
            reset.reset(current.arena());
        }
        ValidationStatus status = validator.validate(arena, world);
        loaded.put(arena.id().value(), new LoadedArena(arena, false, status));
    }

    /**
     * Looks up a loaded arena.
     *
     * @param id arena identity
     * @return loaded arena
     */
    public Optional<LoadedArena> find(ArenaId id) {
        return Optional.ofNullable(loaded.get(id.value()));
    }

    /**
     * Re-runs the validator and stores the result. Failure disables the arena.
     *
     * @param id arena identity
     * @return validation status, or empty if the arena is not loaded
     */
    public Optional<ValidationStatus> validate(ArenaId id) {
        LoadedArena current = loaded.get(id.value());
        if (current == null) {
            return Optional.empty();
        }
        ValidationStatus status = validator.validate(current.arena(), world);
        loaded.put(id.value(), current.withValidation(status));
        return Optional.of(status);
    }

    /**
     * Enables an arena only when validation succeeds.
     *
     * @param id arena identity
     * @return {@code true} if the arena is enabled after the call
     */
    public boolean enable(ArenaId id) {
        LoadedArena current = loaded.get(id.value());
        if (current == null) {
            return false;
        }
        ValidationStatus status = validator.validate(current.arena(), world);
        if (!status.valid()) {
            loaded.put(id.value(), new LoadedArena(current.arena(), false, status));
            return false;
        }
        reset.captureIfEnabled(current.arena());
        loaded.put(id.value(), new LoadedArena(current.arena(), true, status));
        return true;
    }

    /**
     * Disables an arena after reset.
     *
     * @param id arena identity
     */
    public void disable(ArenaId id) {
        LoadedArena current = loaded.get(id.value());
        if (current == null) {
            return;
        }
        reset.reset(current.arena());
        loaded.put(id.value(), current.withEnabled(false));
    }

    /**
     * Resets every loaded arena. Used on plugin disable.
     */
    public void resetAll() {
        for (LoadedArena arena : loaded.values()) {
            reset.reset(arena.arena());
        }
    }

    /**
     * Builds a public snapshot when the stored geometry can form API DTOs.
     *
     * @param loadedArena loaded arena
     * @return snapshot
     */
    public Optional<ArenaSnapshot> snapshot(LoadedArena loadedArena) {
        Arena arena = loadedArena.arena();
        try {
            PitchBounds pitch = new PitchBounds(
                    arena.pitch().centre().toVector(),
                    arena.pitch().lengthMetres(),
                    arena.pitch().widthMetres(),
                    arena.pitch().yawDegrees(),
                    arena.pitch().surfaceY());
            return Optional.of(new ArenaSnapshot(
                    arena.id(),
                    arena.displayName(),
                    arena.worldName(),
                    loadedArena.enabled(),
                    arena.formats(),
                    arena.rulesPreset(),
                    arena.physicsPreset(),
                    arena.surface(),
                    pitch,
                    goalVolume(arena.negativeZGoal()),
                    goalVolume(arena.positiveZGoal()),
                    loadedArena.validation()));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private IndexedFiles indexFiles() {
        Map<String, Path> yaml = new LinkedHashMap<>();
        Map<String, Path> json = new LinkedHashMap<>();
        List<FailedArenaFile> failedFiles = new ArrayList<>();
        if (!Files.isDirectory(arenasDirectory)) {
            return new IndexedFiles(Map.of(), List.of());
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(arenasDirectory)) {
            for (Path file : stream) {
                if (!Files.isRegularFile(file) || !ArenaDocuments.supported(file)) {
                    continue;
                }
                String stem = stem(file);
                if (ArenaDocuments.json(file)) {
                    if (json.containsKey(stem)) {
                        failedFiles.add(new FailedArenaFile(
                                file.getFileName().toString(), "Duplicate JSON arena file for id '" + stem + "'"));
                    } else {
                        json.put(stem, file);
                    }
                    continue;
                }
                if (yaml.containsKey(stem)) {
                    failedFiles.add(new FailedArenaFile(
                            file.getFileName().toString(), "Duplicate YAML arena file for id '" + stem + "'"));
                } else {
                    yaml.put(stem, file);
                }
            }
        } catch (IOException exception) {
            throw new ArenaParseException("Cannot list arenas directory", exception);
        }
        Map<String, Path> selected = new LinkedHashMap<>(yaml);
        for (Map.Entry<String, Path> entry : json.entrySet()) {
            if (selected.containsKey(entry.getKey())) {
                failedFiles.add(new FailedArenaFile(
                        entry.getValue().getFileName().toString(),
                        "JSON import ignored because YAML already exists for id '" + entry.getKey() + "'"));
                continue;
            }
            selected.put(entry.getKey(), entry.getValue());
        }
        return new IndexedFiles(selected, failedFiles);
    }

    private record IndexedFiles(Map<String, Path> selected, List<FailedArenaFile> failed) {
    }

    private static String stem(Path file) {
        String name = file.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return (dot < 0 ? name : name.substring(0, dot)).toLowerCase(Locale.ROOT);
    }

    private static GoalVolume goalVolume(GoalSpec goal) {
        return new GoalVolume(
                goal.centre().toVector(),
                goal.facingYawDegrees(),
                goal.widthMetres(),
                goal.heightMetres(),
                goal.depthMetres(),
                goal.postRadiusMetres());
    }

    /**
     * Result of a load or reload.
     *
     * @param loaded loaded arenas
     * @param failed files that failed closed
     * @param refusedOccupied arena ids that kept a live match instance
     */
    public record LoadReport(List<LoadedArena> loaded, List<FailedArenaFile> failed, List<String> refusedOccupied) {
    }
}
