package io.github.leogalli.velin.core.match;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.api.arena.RulesPreset;
import io.github.leogalli.velin.api.match.MatchFormat;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable arena facts needed by matchmaking.
 *
 * @param arenaId arena identity
 * @param enabled {@code true} when the arena is enabled
 * @param valid {@code true} when geometry validation passed
 * @param formats supported formats
 * @param rulesPreset rules preset
 * @param maxSpectators spectator slot cap
 */
public record MatchArenaView(
        ArenaId arenaId,
        boolean enabled,
        boolean valid,
        Set<MatchFormat> formats,
        RulesPreset rulesPreset,
        int maxSpectators) {

    /**
     * Copies formats and rejects nulls.
     */
    public MatchArenaView {
        Objects.requireNonNull(arenaId, "arenaId");
        Objects.requireNonNull(formats, "formats");
        Objects.requireNonNull(rulesPreset, "rulesPreset");
        formats = Set.copyOf(formats);
    }

    /**
     * Reports whether the arena can host a format.
     *
     * @param format format
     * @return {@code true} when enabled, valid, and format-supported
     */
    public boolean usableFor(MatchFormat format) {
        return enabled && valid && formats.contains(Objects.requireNonNull(format, "format"));
    }
}
