package io.github.leogalli.velin.core.arena;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.api.arena.ArenaService;
import io.github.leogalli.velin.api.arena.ArenaSnapshot;
import io.github.leogalli.velin.api.arena.ValidationStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Public {@link ArenaService} backed by {@link ArenaRegistry}.
 */
public final class ArenaServiceImpl implements ArenaService {

    private final ArenaRegistry registry;

    /**
     * Creates the service.
     *
     * @param registry arena registry
     */
    public ArenaServiceImpl(ArenaRegistry registry) {
        this.registry = Objects.requireNonNull(registry, "registry");
    }

    @Override
    public List<ArenaSnapshot> listArenas() {
        List<ArenaSnapshot> snapshots = new ArrayList<>();
        for (LoadedArena loaded : registry.loaded()) {
            registry.snapshot(loaded).ifPresent(snapshots::add);
        }
        return List.copyOf(snapshots);
    }

    @Override
    public Optional<ArenaSnapshot> arena(ArenaId id) {
        return registry.find(id).flatMap(registry::snapshot);
    }

    @Override
    public ValidationStatus validate(ArenaId id) {
        return registry.validate(id)
                .orElseGet(() -> ValidationStatus.failure(List.of("Arena '" + id.value() + "' is not loaded")));
    }

    @Override
    public boolean enable(ArenaId id) {
        return registry.enable(id);
    }

    @Override
    public void disable(ArenaId id) {
        registry.disable(id);
    }

    /**
     * Underlying registry used by admin commands.
     *
     * @return registry
     */
    public ArenaRegistry registry() {
        return registry;
    }
}
