package io.github.leogalli.velin.plugin;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.api.arena.ValidationStatus;
import io.github.leogalli.velin.core.arena.Arena;
import io.github.leogalli.velin.core.arena.ArenaOccupancy;
import io.github.leogalli.velin.core.arena.ArenaParseException;
import io.github.leogalli.velin.core.arena.ArenaRegistry;
import io.github.leogalli.velin.core.arena.ArenaServiceImpl;
import io.github.leogalli.velin.core.arena.ArenaWriter;
import io.github.leogalli.velin.core.arena.FailedArenaFile;
import io.github.leogalli.velin.core.arena.LoadedArena;
import io.github.leogalli.velin.core.platform.PlatformScheduler;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.logging.Logger;
import org.bukkit.Location;

/**
 * Loads arenas from disk, samples the live surface on region threads, and
 * exposes admin list, validate, and reload operations.
 */
public final class ArenaRuntime {

    private final PlatformScheduler scheduler;
    private final BukkitArenaWorldAccess bukkitWorld;
    private final CachingArenaWorldAccess world;
    private final ArenaRegistry registry;
    private final ArenaServiceImpl service;
    private final Logger logger;
    private volatile boolean ready;

    /**
     * Creates the runtime.
     *
     * @param dataFolder plugin data folder
     * @param scheduler platform scheduler
     * @param logger plugin logger
     */
    public ArenaRuntime(Path dataFolder, PlatformScheduler scheduler, Logger logger) {
        this(dataFolder, scheduler, logger, ArenaOccupancy.IDLE);
    }

    /**
     * Creates the runtime with a live-match occupancy probe.
     *
     * @param dataFolder plugin data folder
     * @param scheduler platform scheduler
     * @param logger plugin logger
     * @param occupancy live-match probe
     */
    public ArenaRuntime(Path dataFolder, PlatformScheduler scheduler, Logger logger, ArenaOccupancy occupancy) {
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.bukkitWorld = new BukkitArenaWorldAccess();
        this.world = new CachingArenaWorldAccess(bukkitWorld);
        this.registry = new ArenaRegistry(
                dataFolder.resolve("arenas"), world, Objects.requireNonNull(occupancy, "occupancy"));
        this.service = new ArenaServiceImpl(registry);
    }

    /**
     * Public arena service.
     *
     * @return service
     */
    public ArenaServiceImpl service() {
        return service;
    }

    /**
     * Registry used by commands.
     *
     * @return registry
     */
    public ArenaRegistry registry() {
        return registry;
    }

    /**
     * Returns whether the last load and world validation finished.
     *
     * @return ready flag
     */
    public boolean ready() {
        return ready;
    }

    /**
     * Loads arenas asynchronously, then validates surfaces on region threads.
     *
     * @param afterComplete callback on the global region
     */
    public void load(Runnable afterComplete) {
        ready = false;
        scheduler.runAsync(() -> {
            ArenaRegistry.LoadReport report = registry.loadAll();
            scheduler.runGlobal(() -> afterParse(report, afterComplete));
        });
    }

    /**
     * Reloads arenas from disk. Occupied arenas are left untouched.
     *
     * @param afterComplete callback with a human-readable summary
     */
    public void reload(Consumer<String> afterComplete) {
        ready = false;
        scheduler.runAsync(() -> {
            ArenaRegistry.LoadReport report = registry.reload();
            scheduler.runGlobal(() -> afterParse(report, () -> afterComplete.accept(summary(report))));
        });
    }

    /**
     * Validates one arena after sampling its pitch columns.
     *
     * @param arenaId arena id text
     * @param afterComplete callback with the validation lines
     */
    public void validate(String arenaId, Consumer<List<String>> afterComplete) {
        ArenaId id;
        try {
            id = ArenaId.of(arenaId);
        } catch (IllegalArgumentException exception) {
            afterComplete.accept(List.of(exception.getMessage()));
            return;
        }
        LoadedArena loaded = registry.find(id).orElse(null);
        if (loaded == null) {
            afterComplete.accept(List.of("Arena '" + arenaId + "' is not loaded"));
            return;
        }
        sampleThen(loaded.arena(), () -> {
            ValidationStatus status = registry.validate(id).orElseThrow();
            afterComplete.accept(formatValidation(arenaId, status));
        });
    }

    /**
     * Samples the live surface, writes YAML, and enables only after validation.
     *
     * @param arena draft converted to a stored arena, always written disabled first
     * @param enableRequested whether the admin asked to enable
     * @param afterComplete callback with result lines
     */
    public void saveSetup(Arena arena, boolean enableRequested, Consumer<List<String>> afterComplete) {
        Objects.requireNonNull(arena, "arena");
        sampleThen(arena, () -> {
            registry.replace(arena.withEnabledRequested(false));
            ValidationStatus sampled = registry.validate(arena.id()).orElseThrow();
            boolean enable = enableRequested && sampled.valid();
            Arena stored = arena.withEnabledRequested(enable);
            scheduler.runAsync(() -> {
                try {
                    ArenaWriter.write(stored, registry.arenasDirectory().resolve(stored.id().value() + ".yml"));
                    scheduler.runGlobal(() -> {
                        registry.replace(stored);
                        List<String> lines = new ArrayList<>();
                        if (enable) {
                            boolean enabled = registry.enable(stored.id());
                            lines.add(enabled
                                    ? "Saved and enabled arena " + stored.id().value() + "."
                                    : "Saved arena " + stored.id().value() + " but enable failed.");
                        } else {
                            lines.add("Saved arena " + stored.id().value() + " as disabled.");
                            if (enableRequested && !sampled.valid()) {
                                lines.add("Enable refused because validation failed:");
                                lines.addAll(formatValidation(stored.id().value(), sampled));
                            } else if (!sampled.valid()) {
                                lines.addAll(formatValidation(stored.id().value(), sampled));
                            }
                        }
                        afterComplete.accept(lines);
                    });
                } catch (ArenaParseException exception) {
                    scheduler.runGlobal(() -> afterComplete.accept(List.of("Cannot save arena: " + exception.getMessage())));
                }
            });
        });
    }

    /**
     * Lists loaded arenas and failed files.
     *
     * @return lines
     */
    public List<String> listLines() {
        List<String> lines = new ArrayList<>();
        List<LoadedArena> loaded = registry.loaded();
        lines.add("Loaded arenas: " + loaded.size());
        for (LoadedArena arena : loaded) {
            lines.add("- "
                    + arena.arena().id().value()
                    + " enabled="
                    + arena.enabled()
                    + " valid="
                    + arena.validation().valid());
        }
        List<FailedArenaFile> failed = registry.failed();
        if (!failed.isEmpty()) {
            lines.add("Failed arena files:");
            for (FailedArenaFile file : failed) {
                lines.add("- " + file.fileName() + ": " + file.reason());
            }
        }
        return lines;
    }

    /**
     * Resets every loaded arena.
     */
    public void shutdown() {
        registry.resetAll();
        world.clear();
        ready = false;
    }

    private void afterParse(ArenaRegistry.LoadReport report, Runnable afterComplete) {
        world.clear();
        logReport(report);
        List<LoadedArena> loaded = registry.loaded();
        if (loaded.isEmpty()) {
            ready = true;
            logger.info("Arena world validation complete, loaded=0");
            afterComplete.run();
            return;
        }
        AtomicInteger remaining = new AtomicInteger(loaded.size());
        for (LoadedArena arena : loaded) {
            sampleThen(arena.arena(), () -> {
                ValidationStatus status = registry.validate(arena.arena().id()).orElseThrow();
                if (arena.arena().enabledRequested() && status.valid()) {
                    registry.enable(arena.arena().id());
                }
                if (!status.valid()) {
                    logger.warning("Arena " + arena.arena().id().value() + " failed validation and stays disabled");
                    for (String failure : status.failures()) {
                        logger.warning("  " + failure);
                    }
                }
                if (remaining.decrementAndGet() == 0) {
                    ready = true;
                    logger.info("Arena world validation complete, loaded=" + registry.loaded().size());
                    afterComplete.run();
                }
            });
        }
    }

    private void sampleThen(Arena arena, Runnable next) {
        List<Location> samples = bukkitWorld.sampleLocations(arena);
        if (samples.isEmpty()) {
            scheduler.runGlobal(next);
            return;
        }
        AtomicInteger remaining = new AtomicInteger(samples.size());
        for (Location sample : samples) {
            scheduler.runAt(sample, () -> {
                double surface = bukkitWorld.surfacePlaneY(
                        arena.worldName(), sample.getX(), sample.getZ());
                world.putSample(arena.worldName(), sample.getX(), sample.getZ(), surface);
                if (remaining.decrementAndGet() == 0) {
                    Location centre = bukkitWorld.centreLocation(arena);
                    if (centre == null) {
                        scheduler.runGlobal(next);
                    } else {
                        scheduler.runAt(centre, next);
                    }
                }
            });
        }
    }

    private void logReport(ArenaRegistry.LoadReport report) {
        logger.info("Loaded " + report.loaded().size() + " arena(s) from disk");
        for (FailedArenaFile failed : report.failed()) {
            logger.warning("Failed arena file " + failed.fileName() + ": " + failed.reason());
        }
        for (String refused : report.refusedOccupied()) {
            logger.warning("Reload refused to replace arena " + refused + " because a match is live");
        }
    }

    private static List<String> formatValidation(String arenaId, ValidationStatus status) {
        if (status.valid()) {
            return List.of("Arena " + arenaId + " is valid.");
        }
        List<String> lines = new ArrayList<>();
        lines.add("Arena " + arenaId + " failed validation:");
        for (String failure : status.failures()) {
            lines.add("- " + failure);
        }
        return lines;
    }

    private static String summary(ArenaRegistry.LoadReport report) {
        return "Reloaded "
                + report.loaded().size()
                + " arena(s), failed files="
                + report.failed().size()
                + ", refused occupied="
                + report.refusedOccupied().size();
    }
}
