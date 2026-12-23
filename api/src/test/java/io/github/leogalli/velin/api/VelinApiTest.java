package io.github.leogalli.velin.api;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.api.arena.ArenaService;
import io.github.leogalli.velin.api.arena.ArenaSnapshot;
import io.github.leogalli.velin.api.arena.ValidationStatus;
import io.github.leogalli.velin.api.ball.BallPhysicsEngine;
import io.github.leogalli.velin.api.ball.BallSnapshot;
import io.github.leogalli.velin.api.ball.PhysicsPreset;
import io.github.leogalli.velin.api.geom.Vector3;
import io.github.leogalli.velin.api.match.MatchService;
import io.github.leogalli.velin.api.match.MatchSnapshot;
import io.github.leogalli.velin.api.stats.EloSnapshot;
import io.github.leogalli.velin.api.stats.LeaderboardMetric;
import io.github.leogalli.velin.api.stats.LeaderboardPage;
import io.github.leogalli.velin.api.stats.PlayerStatsSnapshot;
import io.github.leogalli.velin.api.stats.StatsService;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class VelinApiTest {

    @AfterEach
    void clearApi() {
        VelinApi.unregister();
    }

    @Test
    void getThrowsWhenUnregistered() {
        VelinApi.unregister();
        assertFalse(VelinApi.available());
        assertThrows(IllegalStateException.class, VelinApi::get);
    }

    @Test
    void registerExposesServices() {
        ArenaService arenas = new StubArenaService();
        MatchService matches = new StubMatchService();
        BallPhysicsEngine physics = new StubPhysics();
        StatsService stats = new StubStats();
        VelinApi api = new VelinApi(arenas, matches, physics, stats);
        VelinApi.register(api);
        assertTrue(VelinApi.available());
        assertSame(api, VelinApi.get());
        assertSame(arenas, VelinApi.get().arenas());
        assertSame(matches, VelinApi.get().matches());
        assertSame(physics, VelinApi.get().ballPhysics());
        assertSame(stats, VelinApi.get().stats());
    }

    private static final class StubArenaService implements ArenaService {
        @Override
        public List<ArenaSnapshot> listArenas() {
            return List.of();
        }

        @Override
        public Optional<ArenaSnapshot> arena(ArenaId id) {
            return Optional.empty();
        }

        @Override
        public ValidationStatus validate(ArenaId id) {
            return ValidationStatus.success();
        }

        @Override
        public boolean enable(ArenaId id) {
            return false;
        }

        @Override
        public void disable(ArenaId id) {
        }
    }

    private static final class StubMatchService implements MatchService {
        @Override
        public Optional<MatchSnapshot> matchByArena(ArenaId arenaId) {
            return Optional.empty();
        }

        @Override
        public Optional<MatchSnapshot> matchByPlayer(UUID playerId) {
            return Optional.empty();
        }

        @Override
        public void join(UUID playerId, ArenaId arenaId) {
        }

        @Override
        public void leave(UUID playerId) {
        }

        @Override
        public void spectate(UUID playerId, ArenaId arenaId) {
        }
    }

    private static final class StubPhysics implements BallPhysicsEngine {
        @Override
        public Optional<BallSnapshot> snapshot(ArenaId arenaId) {
            return Optional.empty();
        }

        @Override
        public Optional<PhysicsPreset> preset(ArenaId arenaId) {
            return Optional.empty();
        }

        @Override
        public void applyAdminImpulse(ArenaId arenaId, Vector3 impulseNewtonSeconds) {
        }
    }

    private static final class StubStats implements StatsService {
        @Override
        public Optional<PlayerStatsSnapshot> stats(UUID playerId) {
            return Optional.empty();
        }

        @Override
        public Optional<EloSnapshot> elo(UUID playerId) {
            return Optional.empty();
        }

        @Override
        public LeaderboardPage leaderboard(LeaderboardMetric metric, int pageIndex, int pageSize) {
            return new LeaderboardPage(metric, pageIndex, pageSize, 0, List.of());
        }
    }
}
