package io.github.leogalli.velin.api;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.api.arena.ArenaSnapshot;
import io.github.leogalli.velin.api.arena.GoalVolume;
import io.github.leogalli.velin.api.arena.PitchBounds;
import io.github.leogalli.velin.api.arena.RulesPreset;
import io.github.leogalli.velin.api.arena.ValidationStatus;
import io.github.leogalli.velin.api.ball.BallSnapshot;
import io.github.leogalli.velin.api.ball.PhysicsPreset;
import io.github.leogalli.velin.api.ball.SurfaceType;
import io.github.leogalli.velin.api.geom.Vector3;
import io.github.leogalli.velin.api.match.MatchFormat;
import io.github.leogalli.velin.api.match.MatchId;
import io.github.leogalli.velin.api.match.MatchPeriod;
import io.github.leogalli.velin.api.match.MatchPhase;
import io.github.leogalli.velin.api.match.MatchSnapshot;
import io.github.leogalli.velin.api.match.PlayerMatchStatsSnapshot;
import io.github.leogalli.velin.api.match.RosterSlot;
import io.github.leogalli.velin.api.match.Score;
import io.github.leogalli.velin.api.match.TacticalRole;
import io.github.leogalli.velin.api.match.TeamRoster;
import io.github.leogalli.velin.api.match.TeamSide;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

final class Fixtures {

    static final UUID PLAYER_A = UUID.fromString("11111111-1111-1111-1111-111111111111");
    static final UUID PLAYER_B = UUID.fromString("22222222-2222-2222-2222-222222222222");

    private Fixtures() {
    }

    static ArenaId arenaId() {
        return ArenaId.of("riverside");
    }

    static BallSnapshot ball() {
        return BallSnapshot.of(
                new Vector3(0.0, 0.11, 0.0),
                Vector3.ZERO,
                Vector3.ZERO,
                SurfaceType.GRASS,
                true);
    }

    static GoalVolume goal(double z, double facingYaw) {
        return new GoalVolume(new Vector3(0.0, 64.0, z), facingYaw, 7.32, 2.44, 2.00, 0.06);
    }

    static ArenaSnapshot arena(Set<MatchFormat> formats) {
        return new ArenaSnapshot(
                arenaId(),
                "Riverside",
                "world",
                true,
                formats,
                RulesPreset.OFFICIAL,
                PhysicsPreset.REALISTIC,
                SurfaceType.GRASS,
                new PitchBounds(new Vector3(0.0, 64.0, 0.0), 105.0, 68.0, 0.0, 64.0),
                goal(-52.5, 180.0),
                goal(52.5, 0.0),
                ValidationStatus.success());
    }

    static ArenaSnapshot arena() {
        return arena(EnumSet.of(MatchFormat.FIVE_V_FIVE));
    }

    static MatchSnapshot match(List<PlayerMatchStatsSnapshot> stats) {
        return new MatchSnapshot(
                MatchId.of(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa")),
                arenaId(),
                MatchFormat.FIVE_V_FIVE,
                MatchPhase.IN_PLAY,
                new Score(1, 0),
                240,
                MatchPeriod.FIRST_HALF,
                new TeamRoster(TeamSide.TEAM_A, List.of(new RosterSlot(PLAYER_A, TacticalRole.FORWARD))),
                new TeamRoster(TeamSide.TEAM_B, List.of(new RosterSlot(PLAYER_B, TacticalRole.GOALKEEPER))),
                Optional.of(ball()),
                stats);
    }

    static MatchSnapshot match() {
        return match(new ArrayList<>(List.of(
                new PlayerMatchStatsSnapshot(PLAYER_A, TeamSide.TEAM_A, TacticalRole.FORWARD, 1, 0, 0, 4))));
    }
}
