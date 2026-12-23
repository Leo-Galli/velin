package io.github.leogalli.velin.core.arena;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Instant arena reset: entity cleanup and optional snapshot restore.
 *
 * <p>Snapshot restore stays off unless the arena file sets {@code snapshotRestore}
 * to {@code true}. Capture happens when the arena is enabled.
 */
public final class ArenaReset {

    private final ArenaWorldAccess world;
    private final Path snapshotDirectory;

    /**
     * Creates a reset helper.
     *
     * @param world world access
     * @param snapshotDirectory directory that stores {@code <id>.snapshot.gz} files
     */
    public ArenaReset(ArenaWorldAccess world, Path snapshotDirectory) {
        this.world = Objects.requireNonNull(world, "world");
        this.snapshotDirectory = Objects.requireNonNull(snapshotDirectory, "snapshotDirectory");
    }

    /**
     * Snapshot file for {@code arena}.
     *
     * @param arena arena
     * @return snapshot path
     */
    public Path snapshotFile(Arena arena) {
        return snapshotDirectory.resolve(arena.id().value() + ".snapshot.gz");
    }

    /**
     * Captures a snapshot when the arena requests restore.
     *
     * @param arena arena being enabled
     */
    public void captureIfEnabled(Arena arena) {
        if (!arena.snapshotRestore()) {
            return;
        }
        world.captureSnapshot(arena, snapshotFile(arena));
    }

    /**
     * Cleans match entities and restores blocks when snapshot restore is on.
     *
     * @param arena arena
     * @return removed entity count
     */
    public int reset(Arena arena) {
        int removed = world.removeMatchEntities(arena);
        if (arena.snapshotRestore()) {
            Path file = snapshotFile(arena);
            if (Files.isRegularFile(file)) {
                world.restoreSnapshot(arena, file);
            }
        }
        return removed;
    }
}
