package io.github.leogalli.velin.core.arena;

import io.github.leogalli.velin.api.arena.ValidationStatus;

/**
 * Runtime arena record with enable and validation state.
 *
 * @param arena stored geometry
 * @param enabled whether the arena currently accepts players
 * @param validation last validation result
 */
public record LoadedArena(Arena arena, boolean enabled, ValidationStatus validation) {

    /**
     * Rejects nulls.
     */
    public LoadedArena {
        if (arena == null || validation == null) {
            throw new IllegalArgumentException("Loaded arena fields must not be null");
        }
    }

    /**
     * Copy with a new enable flag.
     *
     * @param enabledFlag enable flag
     * @return copy
     */
    public LoadedArena withEnabled(boolean enabledFlag) {
        return new LoadedArena(arena, enabledFlag, validation);
    }

    /**
     * Copy with a new validation result. A failed result forces disable.
     *
     * @param status validation result
     * @return copy
     */
    public LoadedArena withValidation(ValidationStatus status) {
        boolean stillEnabled = enabled && status.valid();
        return new LoadedArena(arena, stillEnabled, status);
    }
}
