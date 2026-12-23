package io.github.leogalli.velin.plugin;

import io.github.leogalli.velin.core.arena.Arena;
import io.github.leogalli.velin.core.arena.ArenaWorldAccess;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Serves surface samples collected on the owning region so later validation
 * does not read blocks from a foreign Folia region.
 */
final class CachingArenaWorldAccess implements ArenaWorldAccess {

    private final ArenaWorldAccess delegate;
    private final Map<String, Double> samples = new ConcurrentHashMap<>();

    CachingArenaWorldAccess(ArenaWorldAccess delegate) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
    }

    void putSample(String worldName, double x, double z, double surfaceY) {
        samples.put(key(worldName, x, z), surfaceY);
    }

    void clear() {
        samples.clear();
    }

    @Override
    public boolean isWorldLoaded(String worldName) {
        return delegate.isWorldLoaded(worldName);
    }

    @Override
    public double surfacePlaneY(String worldName, double x, double z) {
        Double cached = samples.get(key(worldName, x, z));
        if (cached != null) {
            return cached;
        }
        return delegate.surfacePlaneY(worldName, x, z);
    }

    @Override
    public int removeMatchEntities(Arena arena) {
        return delegate.removeMatchEntities(arena);
    }

    @Override
    public void captureSnapshot(Arena arena, Path file) {
        delegate.captureSnapshot(arena, file);
    }

    @Override
    public void restoreSnapshot(Arena arena, Path file) {
        delegate.restoreSnapshot(arena, file);
    }

    private static String key(String worldName, double x, double z) {
        return worldName + ":" + Math.floor(x) + ":" + Math.floor(z);
    }
}
