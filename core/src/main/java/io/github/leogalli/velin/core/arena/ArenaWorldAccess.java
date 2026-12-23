package io.github.leogalli.velin.core.arena;

import java.nio.file.Path;

/**
 * World queries and mutations used by arena validation, snapshot restore, and reset.
 *
 * <p>Implementations must run block and entity work on the owning region thread.
 */
public interface ArenaWorldAccess {

    /**
     * Returns whether the named world is loaded.
     *
     * @param worldName Bukkit world name
     * @return {@code true} when the world can be sampled
     */
    boolean isWorldLoaded(String worldName);

    /**
     * Playing-surface plane Y at the given column. The plane is the top face of
     * the highest motion-blocking block.
     *
     * @param worldName Bukkit world name
     * @param x world X
     * @param z world Z
     * @return surface plane Y, or {@link Double#NaN} when the column cannot be sampled
     */
    double surfacePlaneY(String worldName, double x, double z);

    /**
     * Removes ball displays, interaction helpers, dropped football items, and
     * temporary restart markers that belong to {@code arena}.
     *
     * @param arena arena being reset
     * @return number of removed entities
     */
    int removeMatchEntities(Arena arena);

    /**
     * Captures a compressed block palette of the arena region.
     *
     * @param arena arena being enabled
     * @param file destination snapshot file
     */
    void captureSnapshot(Arena arena, Path file);

    /**
     * Restores a previously captured block palette.
     *
     * @param arena arena being reset
     * @param file snapshot file
     */
    void restoreSnapshot(Arena arena, Path file);
}
