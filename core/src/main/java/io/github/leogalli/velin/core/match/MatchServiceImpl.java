package io.github.leogalli.velin.core.match;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.api.match.MatchService;
import io.github.leogalli.velin.api.match.MatchSnapshot;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Public {@link MatchService} backed by {@link MatchCoordinator}.
 */
public final class MatchServiceImpl implements MatchService {

    private final MatchCoordinator coordinator;

    /**
     * Creates the service.
     *
     * @param coordinator match coordinator
     */
    public MatchServiceImpl(MatchCoordinator coordinator) {
        this.coordinator = Objects.requireNonNull(coordinator, "coordinator");
    }

    @Override
    public Optional<MatchSnapshot> matchByArena(ArenaId arenaId) {
        return coordinator.matchByArena(arenaId);
    }

    @Override
    public Optional<MatchSnapshot> matchByPlayer(UUID playerId) {
        return coordinator.matchByPlayer(playerId);
    }

    @Override
    public void join(UUID playerId, ArenaId arenaId) {
        coordinator.join(playerId, arenaId);
    }

    @Override
    public void leave(UUID playerId) {
        coordinator.leave(playerId);
    }

    @Override
    public void spectate(UUID playerId, ArenaId arenaId) {
        coordinator.spectate(playerId, arenaId);
    }

    /**
     * Underlying coordinator.
     *
     * @return coordinator
     */
    public MatchCoordinator coordinator() {
        return coordinator;
    }
}
