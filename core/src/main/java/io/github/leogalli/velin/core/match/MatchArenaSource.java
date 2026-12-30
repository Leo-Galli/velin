package io.github.leogalli.velin.core.match;

import io.github.leogalli.velin.api.arena.ArenaId;
import java.util.List;
import java.util.Optional;

/**
 * Source of enabled arena views for matchmaking.
 */
public interface MatchArenaSource {

    /**
     * Lists every loaded arena view.
     *
     * @return arena views
     */
    List<MatchArenaView> arenas();

    /**
     * Finds one arena view by identity.
     *
     * @param arenaId arena identity
     * @return the view, or empty
     */
    default Optional<MatchArenaView> find(ArenaId arenaId) {
        for (MatchArenaView view : arenas()) {
            if (view.arenaId().equals(arenaId)) {
                return Optional.of(view);
            }
        }
        return Optional.empty();
    }
}
