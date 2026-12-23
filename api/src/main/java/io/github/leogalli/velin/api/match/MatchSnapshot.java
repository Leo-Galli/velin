package io.github.leogalli.velin.api.match;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.api.ball.BallSnapshot;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Immutable public snapshot of a match.
 *
 * @param matchId match identity
 * @param arenaId arena identity
 * @param format match format
 * @param phase lifecycle phase
 * @param score current score
 * @param clockSeconds remaining or elapsed clock seconds as published by the match
 * @param period clock period
 * @param teamA Team A roster
 * @param teamB Team B roster
 * @param ball last published ball snapshot, if a ball exists
 * @param playerStats per-player match statistics
 */
public record MatchSnapshot(
        MatchId matchId,
        ArenaId arenaId,
        MatchFormat format,
        MatchPhase phase,
        Score score,
        int clockSeconds,
        MatchPeriod period,
        TeamRoster teamA,
        TeamRoster teamB,
        Optional<BallSnapshot> ball,
        List<PlayerMatchStatsSnapshot> playerStats) {

    /**
     * Copies collections and checks roster sides.
     */
    public MatchSnapshot {
        Objects.requireNonNull(matchId, "matchId");
        Objects.requireNonNull(arenaId, "arenaId");
        Objects.requireNonNull(format, "format");
        Objects.requireNonNull(phase, "phase");
        Objects.requireNonNull(score, "score");
        if (clockSeconds < 0) {
            throw new IllegalArgumentException("clockSeconds must not be negative");
        }
        Objects.requireNonNull(period, "period");
        Objects.requireNonNull(teamA, "teamA");
        Objects.requireNonNull(teamB, "teamB");
        if (teamA.side() != TeamSide.TEAM_A) {
            throw new IllegalArgumentException("teamA roster must use TEAM_A");
        }
        if (teamB.side() != TeamSide.TEAM_B) {
            throw new IllegalArgumentException("teamB roster must use TEAM_B");
        }
        Objects.requireNonNull(ball, "ball");
        Objects.requireNonNull(playerStats, "playerStats");
        playerStats = List.copyOf(playerStats);
    }
}
