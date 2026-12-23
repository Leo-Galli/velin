package io.github.leogalli.velin.core.arena;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * In-memory world used by arena unit tests.
 */
final class FakeArenaWorldAccess implements ArenaWorldAccess {

    private final boolean loaded;
    private final double surfaceY;
    private final List<String> resets = new ArrayList<>();
    private int captured;
    private int restored;

    FakeArenaWorldAccess(boolean loaded, double surfaceY) {
        this.loaded = loaded;
        this.surfaceY = surfaceY;
    }

    List<String> resets() {
        return List.copyOf(resets);
    }

    int captured() {
        return captured;
    }

    int restored() {
        return restored;
    }

    @Override
    public boolean isWorldLoaded(String worldName) {
        return loaded && "world".equals(worldName);
    }

    @Override
    public double surfacePlaneY(String worldName, double x, double z) {
        return loaded ? surfaceY : Double.NaN;
    }

    @Override
    public int removeMatchEntities(Arena arena) {
        resets.add(arena.id().value());
        return 1;
    }

    @Override
    public void captureSnapshot(Arena arena, Path file) {
        captured++;
    }

    @Override
    public void restoreSnapshot(Arena arena, Path file) {
        restored++;
    }
}
