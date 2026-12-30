package io.github.leogalli.velin.core.arena;

import io.github.leogalli.velin.api.arena.ArenaId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Exclusive setup locks. Only one editor session may mutate a given arena.
 */
public final class ArenaSetupBoard {

    private final Map<String, ArenaSetupSession> byArena = new ConcurrentHashMap<>();
    private final Map<UUID, ArenaSetupSession> byPlayer = new ConcurrentHashMap<>();

    /**
     * Creates an empty board.
     */
    public ArenaSetupBoard() {
    }

    /**
     * Starts a session when the arena and player are free.
     *
     * @param session session
     * @return empty on success, otherwise a refusal message
     */
    public synchronized Optional<String> start(ArenaSetupSession session) {
        Objects.requireNonNull(session, "session");
        String arenaId = session.draft().id().value();
        ArenaSetupSession existingArena = byArena.get(arenaId);
        if (existingArena != null) {
            return Optional.of("Arena " + arenaId + " is already being edited.");
        }
        ArenaSetupSession existingPlayer = byPlayer.get(session.playerId());
        if (existingPlayer != null) {
            return Optional.of("You already have a setup session for " + existingPlayer.draft().id().value() + ".");
        }
        byArena.put(arenaId, session);
        byPlayer.put(session.playerId(), session);
        return Optional.empty();
    }

    /**
     * Session owned by a player.
     *
     * @param playerId player
     * @return session
     */
    public Optional<ArenaSetupSession> byPlayer(UUID playerId) {
        return Optional.ofNullable(byPlayer.get(playerId));
    }

    /**
     * Session editing an arena.
     *
     * @param arenaId arena
     * @return session
     */
    public Optional<ArenaSetupSession> byArena(ArenaId arenaId) {
        return Optional.ofNullable(byArena.get(arenaId.value()));
    }

    /**
     * Ends a player's session.
     *
     * @param playerId player
     * @return ended session
     */
    public synchronized Optional<ArenaSetupSession> end(UUID playerId) {
        ArenaSetupSession session = byPlayer.remove(playerId);
        if (session == null) {
            return Optional.empty();
        }
        byArena.remove(session.draft().id().value(), session);
        return Optional.of(session);
    }

    /**
     * Ends every session.
     *
     * @return ended sessions
     */
    public synchronized List<ArenaSetupSession> endAll() {
        List<ArenaSetupSession> sessions = List.copyOf(byPlayer.values());
        byPlayer.clear();
        byArena.clear();
        return sessions;
    }

    /**
     * Active session summaries.
     *
     * @return lines
     */
    public synchronized List<String> statusLines() {
        if (byPlayer.isEmpty()) {
            return List.of("No setup sessions. Arena setup requires a player.");
        }
        List<String> lines = new ArrayList<>();
        lines.add("Active setup sessions: " + byPlayer.size());
        for (ArenaSetupSession session : byPlayer.values()) {
            lines.add("- "
                    + session.draft().id().value()
                    + " player="
                    + session.playerId()
                    + " step="
                    + session.step().name());
        }
        return lines;
    }
}
