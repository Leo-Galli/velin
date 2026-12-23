package io.github.leogalli.velin.api.arena;

import java.util.List;
import java.util.Optional;

/**
 * Public arena lookup, validation, enable, and disable operations.
 *
 * <p>Read methods return immutable snapshots. Mutating methods that change world
 * or match state must run on the arena region thread, or the implementation
 * schedules the work onto that thread.
 */
public interface ArenaService {

    /**
     * Lists every loaded arena as an immutable snapshot.
     *
     * @return unmodifiable list of arenas
     */
    List<ArenaSnapshot> listArenas();

    /**
     * Looks up one arena by identity.
     *
     * @param id arena identity
     * @return the snapshot, or empty if the arena is not loaded
     */
    Optional<ArenaSnapshot> arena(ArenaId id);

    /**
     * Runs the geometry validator for a loaded arena.
     *
     * @param id arena identity
     * @return the validation result
     */
    ValidationStatus validate(ArenaId id);

    /**
     * Enables an arena if validation succeeds.
     *
     * <p>Must be called on the arena region thread, or the implementation
     * schedules the call onto that thread. An arena that fails validation stays
     * disabled.
     *
     * @param id arena identity
     * @return {@code true} if the arena is enabled after the call
     */
    boolean enable(ArenaId id);

    /**
     * Disables an arena and ends any live match after cleanup.
     *
     * <p>Must be called on the arena region thread, or the implementation
     * schedules the call onto that thread.
     *
     * @param id arena identity
     */
    void disable(ArenaId id);
}
