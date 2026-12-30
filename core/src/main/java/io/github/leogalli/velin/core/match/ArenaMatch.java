package io.github.leogalli.velin.core.match;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.api.arena.RulesPreset;
import io.github.leogalli.velin.api.match.MatchFormat;
import io.github.leogalli.velin.api.match.MatchId;
import io.github.leogalli.velin.api.match.MatchPeriod;
import io.github.leogalli.velin.api.match.MatchPhase;
import io.github.leogalli.velin.api.match.MatchSnapshot;
import io.github.leogalli.velin.api.match.RosterSlot;
import io.github.leogalli.velin.api.match.Score;
import io.github.leogalli.velin.api.match.TeamRoster;
import io.github.leogalli.velin.api.match.TeamSide;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Isolated state for one match on one arena.
 *
 * <p>Every match owns its own roster, score, clock, spectators, and
 * {@link MatchLifecycle}. Two matches never share mutable state.
 */
public final class ArenaMatch {

    private final MatchId matchId;
    private final ArenaId arenaId;
    private final MatchFormat format;
    private final RulesPreset rulesPreset;
    private final int maxSpectators;
    private final MatchLifecycle lifecycle;
    private final List<RosterSlot> teamA = new ArrayList<>();
    private final List<RosterSlot> teamB = new ArrayList<>();
    private final Set<UUID> spectators = new LinkedHashSet<>();
    private int countdownTicksRemaining;
    private int kickoffTicksRemaining;
    private int clockSeconds;
    private MatchPeriod period = MatchPeriod.NONE;
    private Score score = Score.ZERO;

    /**
     * Creates an idle match on an arena.
     *
     * @param matchId match identity
     * @param arenaId arena identity
     * @param format match format
     * @param rulesPreset rules preset
     * @param maxSpectators spectator slot cap
     */
    public ArenaMatch(
            MatchId matchId, ArenaId arenaId, MatchFormat format, RulesPreset rulesPreset, int maxSpectators) {
        this.matchId = Objects.requireNonNull(matchId, "matchId");
        this.arenaId = Objects.requireNonNull(arenaId, "arenaId");
        this.format = Objects.requireNonNull(format, "format");
        this.rulesPreset = Objects.requireNonNull(rulesPreset, "rulesPreset");
        this.maxSpectators = Math.max(0, maxSpectators);
        this.lifecycle = new MatchLifecycle(MatchPhase.IDLE);
    }

    /**
     * Match identity.
     *
     * @return match id
     */
    public MatchId matchId() {
        return matchId;
    }

    /**
     * Arena identity.
     *
     * @return arena id
     */
    public ArenaId arenaId() {
        return arenaId;
    }

    /**
     * Match format.
     *
     * @return format
     */
    public MatchFormat format() {
        return format;
    }

    /**
     * Rules preset copied from the arena.
     *
     * @return rules preset
     */
    public RulesPreset rulesPreset() {
        return rulesPreset;
    }

    /**
     * Spectator slot cap.
     *
     * @return maximum spectators
     */
    public int maxSpectators() {
        return maxSpectators;
    }

    /**
     * Current phase.
     *
     * @return phase
     */
    public MatchPhase phase() {
        return lifecycle.phase();
    }

    /**
     * State machine.
     *
     * @return lifecycle
     */
    public MatchLifecycle lifecycle() {
        return lifecycle;
    }

    boolean transition(MatchPhase target) {
        return lifecycle.transition(target);
    }

    /**
     * Team roster for a side.
     *
     * @param side team side
     * @return unmodifiable roster slots
     */
    public List<RosterSlot> roster(TeamSide side) {
        return List.copyOf(slots(side));
    }

    /**
     * Participant UUIDs in roster order.
     *
     * @return participant ids
     */
    public List<UUID> participantIds() {
        List<UUID> ids = new ArrayList<>(teamA.size() + teamB.size());
        for (RosterSlot slot : teamA) {
            ids.add(slot.playerId());
        }
        for (RosterSlot slot : teamB) {
            ids.add(slot.playerId());
        }
        return List.copyOf(ids);
    }

    /**
     * Finds a participant's team.
     *
     * @param playerId player id
     * @return team side, or empty
     */
    public Optional<TeamSide> teamOf(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        for (RosterSlot slot : teamA) {
            if (slot.playerId().equals(playerId)) {
                return Optional.of(TeamSide.TEAM_A);
            }
        }
        for (RosterSlot slot : teamB) {
            if (slot.playerId().equals(playerId)) {
                return Optional.of(TeamSide.TEAM_B);
            }
        }
        return Optional.empty();
    }

    /**
     * Finds a participant's roster slot.
     *
     * @param playerId player id
     * @return roster slot, or empty
     */
    public Optional<RosterSlot> slotOf(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        for (RosterSlot slot : teamA) {
            if (slot.playerId().equals(playerId)) {
                return Optional.of(slot);
            }
        }
        for (RosterSlot slot : teamB) {
            if (slot.playerId().equals(playerId)) {
                return Optional.of(slot);
            }
        }
        return Optional.empty();
    }

    /**
     * Active player count on one side.
     *
     * @param side team side
     * @return player count
     */
    public int activeCount(TeamSide side) {
        return slots(side).size();
    }

    /**
     * Reports whether play has started and not yet ended.
     *
     * @return {@code true} for live phases
     */
    public boolean isLive() {
        return switch (phase()) {
            case KICKOFF, IN_PLAY, RESTART, GOAL_PAUSE, HALFTIME, FULLTIME, EXTRA_TIME, FULLTIME_ET, GOLDEN_GOAL,
                    SHOOTOUT -> true;
            default -> false;
        };
    }

    /**
     * Reports whether the match is gathering players or counting down.
     *
     * @return {@code true} for waiting-room phases
     */
    public boolean isWaitingRoom() {
        return phase() == MatchPhase.WAITING || phase() == MatchPhase.COUNTDOWN;
    }

    /**
     * Adds a participant when not already present.
     *
     * @param side team side
     * @param slot roster slot
     */
    public void addParticipant(TeamSide side, RosterSlot slot) {
        Objects.requireNonNull(side, "side");
        Objects.requireNonNull(slot, "slot");
        if (slotOf(slot.playerId()).isPresent()) {
            throw new IllegalArgumentException("Player is already in the match roster");
        }
        slots(side).add(slot);
    }

    /**
     * Removes a participant from either team.
     *
     * @param playerId player id
     * @return removed slot, or {@code null}
     */
    public RosterSlot removeParticipant(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        for (int index = 0; index < teamA.size(); index++) {
            if (teamA.get(index).playerId().equals(playerId)) {
                return teamA.remove(index);
            }
        }
        for (int index = 0; index < teamB.size(); index++) {
            if (teamB.get(index).playerId().equals(playerId)) {
                return teamB.remove(index);
            }
        }
        return null;
    }

    /**
     * Spectator ids.
     *
     * @return snapshot of spectators
     */
    public Set<UUID> spectators() {
        return Set.copyOf(spectators);
    }

    /**
     * Adds a spectator when capacity allows.
     *
     * @param playerId player id
     * @return {@code true} when added
     */
    public boolean addSpectator(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        if (spectators.contains(playerId) || spectatorsFull()) {
            return false;
        }
        return spectators.add(playerId);
    }

    /**
     * Removes a spectator.
     *
     * @param playerId player id
     * @return {@code true} when removed
     */
    public boolean removeSpectator(UUID playerId) {
        return spectators.remove(Objects.requireNonNull(playerId, "playerId"));
    }

    /**
     * Spectator count.
     *
     * @return current spectators
     */
    public int spectatorCount() {
        return spectators.size();
    }

    /**
     * Reports whether the spectator cap is reached.
     *
     * @return {@code true} when full
     */
    public boolean spectatorsFull() {
        return spectators.size() >= maxSpectators;
    }

    /**
     * Remaining countdown ticks.
     *
     * @return countdown ticks
     */
    public int countdownTicksRemaining() {
        return countdownTicksRemaining;
    }

    void setCountdownTicksRemaining(int ticks) {
        this.countdownTicksRemaining = Math.max(0, ticks);
    }

    /**
     * Remaining kickoff lock ticks.
     *
     * @return kickoff ticks
     */
    public int kickoffTicksRemaining() {
        return kickoffTicksRemaining;
    }

    void setKickoffTicksRemaining(int ticks) {
        this.kickoffTicksRemaining = Math.max(0, ticks);
    }

    /**
     * Clock seconds.
     *
     * @return clock seconds
     */
    public int clockSeconds() {
        return clockSeconds;
    }

    void setClockSeconds(int seconds) {
        this.clockSeconds = Math.max(0, seconds);
    }

    /**
     * Clock period.
     *
     * @return period
     */
    public MatchPeriod period() {
        return period;
    }

    void setPeriod(MatchPeriod period) {
        this.period = Objects.requireNonNull(period, "period");
    }

    /**
     * Current score.
     *
     * @return score
     */
    public Score score() {
        return score;
    }

    void setScore(Score score) {
        this.score = Objects.requireNonNull(score, "score");
    }

    /**
     * Builds an immutable snapshot for API consumers.
     *
     * @return match snapshot
     */
    public MatchSnapshot snapshot() {
        return new MatchSnapshot(
                matchId,
                arenaId,
                format,
                phase(),
                score,
                clockSeconds,
                period,
                new TeamRoster(TeamSide.TEAM_A, teamA),
                new TeamRoster(TeamSide.TEAM_B, teamB),
                Optional.empty(),
                List.of());
    }

    /**
     * All players and spectators currently attached to the match.
     *
     * @return attached player ids
     */
    public List<UUID> attachedPlayerIds() {
        List<UUID> ids = new ArrayList<>(participantIds());
        ids.addAll(spectators);
        return List.copyOf(ids);
    }

    private List<RosterSlot> slots(TeamSide side) {
        return side == TeamSide.TEAM_A ? teamA : teamB;
    }
}
