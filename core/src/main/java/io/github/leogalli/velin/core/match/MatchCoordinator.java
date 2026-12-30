package io.github.leogalli.velin.core.match;

import io.github.leogalli.velin.api.arena.ArenaId;
import io.github.leogalli.velin.api.match.MatchEndReason;
import io.github.leogalli.velin.api.match.MatchFormat;
import io.github.leogalli.velin.api.match.MatchId;
import io.github.leogalli.velin.api.match.MatchPhase;
import io.github.leogalli.velin.api.match.MatchSnapshot;
import io.github.leogalli.velin.api.match.RosterSlot;
import io.github.leogalli.velin.api.match.TacticalRole;
import io.github.leogalli.velin.api.match.TeamSide;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Coordinates matchmaking queues, parties, arena matches, spectators, and
 * reconnect reserves.
 *
 * <p>All public mutating methods are synchronized. Each arena owns at most one
 * {@link ArenaMatch}; two arenas never share roster, score, spectator, or
 * lifecycle state. Lifecycle callbacks run through {@link MatchEventSink}.
 */
public final class MatchCoordinator {

    /** Reconnect reserve window in seconds. */
    public static final int RECONNECT_WINDOW_SECONDS = 45;

    /** Reconnect reserve window in ticks. */
    public static final int RECONNECT_WINDOW_TICKS = RECONNECT_WINDOW_SECONDS * 20;

    /** Countdown duration in ticks before kickoff is requested. */
    public static final int COUNTDOWN_TICKS = 40;

    /** Kickoff lock duration in ticks before play begins. */
    public static final int KICKOFF_LOCK_TICKS = 2;

    private static final int RETRY_COUNTDOWN_TICKS = 20;

    private final MatchArenaSource arenaSource;
    private final MatchEventSink eventSink;
    private final InMemoryRatings ratings;
    private final PartyManager parties;
    private final Map<MatchFormat, LinkedHashSet<UUID>> queues = new EnumMap<>(MatchFormat.class);
    private final Map<UUID, MatchFormat> queuedFormats = new HashMap<>();
    private final Map<UUID, TacticalRole> preferredRoles = new HashMap<>();
    private final Map<ArenaId, ArenaMatch> matches = new LinkedHashMap<>();
    private final Map<UUID, ArenaId> playerArena = new HashMap<>();
    private final Map<UUID, ReconnectReserve> reserves = new LinkedHashMap<>();
    private long tickCounter;

    /**
     * Reconnect reserve for a disconnected live-match participant.
     *
     * @param playerId player id
     * @param matchId match id
     * @param arenaId arena id
     * @param side team side
     * @param role tactical role
     * @param expiresAtTick coordinator tick when the reserve expires
     */
    public record ReconnectReserve(
            UUID playerId, MatchId matchId, ArenaId arenaId, TeamSide side, TacticalRole role, long expiresAtTick) {

        /**
         * Rejects null fields.
         */
        public ReconnectReserve {
            Objects.requireNonNull(playerId, "playerId");
            Objects.requireNonNull(matchId, "matchId");
            Objects.requireNonNull(arenaId, "arenaId");
            Objects.requireNonNull(side, "side");
            Objects.requireNonNull(role, "role");
        }
    }

    /**
     * Creates a coordinator with a no-op event sink and default rating store.
     *
     * @param arenaSource arena source
     */
    public MatchCoordinator(MatchArenaSource arenaSource) {
        this(arenaSource, MatchEventSink.noop(), new InMemoryRatings(), new PartyManager());
    }

    /**
     * Creates a coordinator with an event sink and default rating store.
     *
     * @param arenaSource arena source
     * @param eventSink lifecycle sink
     */
    public MatchCoordinator(MatchArenaSource arenaSource, MatchEventSink eventSink) {
        this(arenaSource, eventSink, new InMemoryRatings(), new PartyManager());
    }

    /**
     * Creates a coordinator.
     *
     * @param arenaSource arena source
     * @param eventSink lifecycle sink
     * @param ratings rating store
     * @param parties party manager
     */
    public MatchCoordinator(
            MatchArenaSource arenaSource, MatchEventSink eventSink, InMemoryRatings ratings, PartyManager parties) {
        this.arenaSource = Objects.requireNonNull(arenaSource, "arenaSource");
        this.eventSink = Objects.requireNonNull(eventSink, "eventSink");
        this.ratings = Objects.requireNonNull(ratings, "ratings");
        this.parties = Objects.requireNonNull(parties, "parties");
        for (MatchFormat format : MatchFormat.values()) {
            queues.put(format, new LinkedHashSet<>());
        }
    }

    /**
     * Arena source used for lookup.
     *
     * @return arena source
     */
    public MatchArenaSource arenaSource() {
        return arenaSource;
    }

    /**
     * Rating store.
     *
     * @return ratings
     */
    public InMemoryRatings ratings() {
        return ratings;
    }

    /**
     * Party manager.
     *
     * @return parties
     */
    public PartyManager parties() {
        return parties;
    }

    /**
     * Stores a preferred role for future queue joins.
     *
     * @param playerId player id
     * @param role preferred role, or {@code null} to clear
     */
    public synchronized void setPreferredRole(UUID playerId, TacticalRole role) {
        Objects.requireNonNull(playerId, "playerId");
        if (role == null) {
            preferredRoles.remove(playerId);
        } else {
            preferredRoles.put(playerId, role);
        }
    }

    /**
     * Quick-joins the smallest format supported by an enabled arena.
     *
     * @param playerId player id
     * @return result
     */
    public synchronized MatchActionResult quickJoin(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        if (reserves.containsKey(playerId)) {
            return reconnect(playerId);
        }
        for (MatchFormat format : MatchFormat.values()) {
            for (MatchArenaView view : arenaSource.arenas()) {
                if (view.usableFor(format)) {
                    return joinQueue(playerId, format);
                }
            }
        }
        return MatchActionResult.rejected("No enabled arena is available.");
    }

    /**
     * Adds a player, or their whole party when they lead one, to a format queue.
     *
     * @param playerId player id
     * @param format format
     * @return result
     */
    public synchronized MatchActionResult joinQueue(UUID playerId, MatchFormat format) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(format, "format");
        if (reserves.containsKey(playerId)) {
            return reconnect(playerId);
        }
        if (queuedFormats.containsKey(playerId)) {
            return MatchActionResult.rejected("You are already in a queue.");
        }
        if (playerArena.containsKey(playerId)) {
            return MatchActionResult.rejected("You are already in a match or spectating. Use /velin leave first.");
        }
        List<UUID> group = new ArrayList<>();
        Optional<PartyManager.PartyView> party = parties.partyOf(playerId);
        if (party.isPresent()) {
            if (!party.get().leader().equals(playerId)) {
                return MatchActionResult.rejected("Only the party leader can queue the party.");
            }
            group.addAll(party.get().members());
            if (format != MatchFormat.FREE_PLAY && group.size() > format.playersPerTeam()) {
                return MatchActionResult.rejected("Your party is too large for format " + format.id() + ".");
            }
            for (UUID member : group) {
                if (queuedFormats.containsKey(member) || playerArena.containsKey(member) || reserves.containsKey(member)) {
                    return MatchActionResult.rejected("A party member is already queued, playing, or spectating.");
                }
            }
        } else {
            group.add(playerId);
        }
        for (UUID member : group) {
            queues.get(format).add(member);
            queuedFormats.put(member, format);
        }
        tryStartQueued(format);
        if (playerArena.containsKey(playerId)) {
            ArenaId arenaId = playerArena.get(playerId);
            ArenaMatch match = matches.get(arenaId);
            String phase = match == null ? "starting" : match.phase().name().toLowerCase(java.util.Locale.ROOT);
            return MatchActionResult.accepted("Match formed for " + format.id() + " on arena " + arenaId.value()
                    + " (" + phase + ").");
        }
        return MatchActionResult.accepted("Queued for " + format.id() + " (" + queues.get(format).size() + "/"
                + neededPlayers(format) + ").");
    }

    /**
     * Joins a specific arena waiting room.
     *
     * @param playerId player id
     * @param arenaId arena id
     * @return result
     */
    public synchronized MatchActionResult join(UUID playerId, ArenaId arenaId) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(arenaId, "arenaId");
        if (reserves.containsKey(playerId)) {
            return reconnect(playerId);
        }
        if (queuedFormats.containsKey(playerId)) {
            return MatchActionResult.rejected("You are already in a queue. Use /velin queue leave first.");
        }
        if (playerArena.containsKey(playerId)) {
            return MatchActionResult.rejected("You are already in a match or spectating. Use /velin leave first.");
        }
        MatchArenaView view = arenaSource.find(arenaId).orElse(null);
        if (view == null || !view.enabled() || !view.valid()) {
            return MatchActionResult.rejected("Arena '" + arenaId.value() + "' is not available.");
        }
        ArenaMatch existing = matches.get(arenaId);
        if (existing != null) {
            if (!existing.isWaitingRoom()) {
                return MatchActionResult.rejected("A match is already running on arena " + arenaId.value()
                        + ". Use /velin spectate " + arenaId.value() + ".");
            }
            if (existing.participantIds().size() >= capacity(existing.format())) {
                return MatchActionResult.rejected("Arena " + arenaId.value() + " is full for format "
                        + existing.format().id() + ".");
            }
            if (existing.phase() == MatchPhase.COUNTDOWN) {
                existing.transition(MatchPhase.WAITING);
                existing.setCountdownTicksRemaining(0);
            }
            TeamSide side = existing.activeCount(TeamSide.TEAM_A) <= existing.activeCount(TeamSide.TEAM_B)
                    ? TeamSide.TEAM_A
                    : TeamSide.TEAM_B;
            TacticalRole role = preferredRoles.getOrDefault(playerId, TacticalRole.FORWARD);
            existing.addParticipant(side, new RosterSlot(playerId, role));
            playerArena.put(playerId, arenaId);
            if (existing.participantIds().size() >= capacity(existing.format())) {
                existing.setCountdownTicksRemaining(COUNTDOWN_TICKS);
                existing.transition(MatchPhase.COUNTDOWN);
            }
            return MatchActionResult.accepted("Joined the match on arena " + arenaId.value() + ".");
        }
        MatchFormat format = defaultFormat(view);
        if (format == null) {
            return MatchActionResult.rejected("Arena '" + arenaId.value() + "' has no enabled format.");
        }
        ArenaMatch match = new ArenaMatch(
                MatchId.of(UUID.randomUUID()), arenaId, format, view.rulesPreset(), view.maxSpectators());
        match.transition(MatchPhase.WAITING);
        match.addParticipant(TeamSide.TEAM_A, new RosterSlot(playerId, preferredRoles.getOrDefault(playerId, TacticalRole.FORWARD)));
        matches.put(arenaId, match);
        playerArena.put(playerId, arenaId);
        if (capacity(format) <= 1) {
            match.setCountdownTicksRemaining(COUNTDOWN_TICKS);
            match.transition(MatchPhase.COUNTDOWN);
        }
        return MatchActionResult.accepted("Joined arena " + arenaId.value() + " waiting room for " + format.id() + ".");
    }

    /**
     * Leaves a queue, party queue, spectator slot, waiting room, or live match.
     *
     * @param playerId player id
     * @return result
     */
    public synchronized MatchActionResult leave(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        if (queuedFormats.containsKey(playerId)) {
            removeFromQueue(playerId);
            return MatchActionResult.accepted("Left the queue.");
        }
        if (reserves.containsKey(playerId)) {
            reserves.remove(playerId);
            return MatchActionResult.accepted("Left while waiting to reconnect.");
        }
        ArenaId arenaId = playerArena.get(playerId);
        if (arenaId == null) {
            return MatchActionResult.rejected("You are not in a queue, match, or spectating.");
        }
        ArenaMatch match = matches.get(arenaId);
        if (match == null) {
            playerArena.remove(playerId);
            return MatchActionResult.accepted("Left.");
        }
        if (match.removeSpectator(playerId)) {
            playerArena.remove(playerId);
            return MatchActionResult.accepted("Stopped spectating arena " + arenaId.value() + ".");
        }
        RosterSlot removed = match.removeParticipant(playerId);
        playerArena.remove(playerId);
        if (removed == null) {
            return MatchActionResult.accepted("Left.");
        }
        if (match.isWaitingRoom()) {
            handleWaitingRosterChange(match);
            return MatchActionResult.accepted("Left the match on arena " + arenaId.value() + ".");
        }
        if (match.isLive()) {
            checkAbandonmentAfterRemoval(match);
            if (!matches.containsKey(arenaId)) {
                return MatchActionResult.accepted("Left the match. The match was abandoned.");
            }
            return MatchActionResult.accepted("Left the match on arena " + arenaId.value() + ".");
        }
        return MatchActionResult.accepted("Left the match.");
    }

    /**
     * Adds a player as a spectator to an arena with an active match.
     *
     * @param playerId player id
     * @param arenaId arena id
     * @return result
     */
    public synchronized MatchActionResult spectate(UUID playerId, ArenaId arenaId) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(arenaId, "arenaId");
        if (queuedFormats.containsKey(playerId)) {
            return MatchActionResult.rejected("Leave the queue first with /velin queue leave.");
        }
        if (playerArena.containsKey(playerId) || reserves.containsKey(playerId)) {
            return MatchActionResult.rejected("You are already in a match or spectating. Use /velin leave first.");
        }
        MatchArenaView view = arenaSource.find(arenaId).orElse(null);
        if (view == null || !view.enabled() || !view.valid()) {
            return MatchActionResult.rejected("Arena '" + arenaId.value() + "' is not available.");
        }
        ArenaMatch match = matches.get(arenaId);
        if (match == null || match.phase() == MatchPhase.IDLE || match.phase() == MatchPhase.DISABLED) {
            return MatchActionResult.rejected("No match is running on arena " + arenaId.value() + ".");
        }
        if (match.spectatorsFull()) {
            return MatchActionResult.rejected("Spectator area is full on arena " + arenaId.value() + ".");
        }
        if (!match.addSpectator(playerId)) {
            return MatchActionResult.rejected("Cannot spectate arena " + arenaId.value() + ".");
        }
        playerArena.put(playerId, arenaId);
        return MatchActionResult.accepted("Spectating arena " + arenaId.value() + ".");
    }

    /**
     * Handles a disconnect without abandoning a live match immediately.
     *
     * <p>A live participant gets a {@value #RECONNECT_WINDOW_SECONDS}-second
     * reserve window. Waiting-room and queue entries are removed immediately.
     *
     * @param playerId player id
     */
    public synchronized void disconnect(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        if (queuedFormats.containsKey(playerId)) {
            removeFromQueue(playerId);
            return;
        }
        if (reserves.containsKey(playerId)) {
            return;
        }
        ArenaId arenaId = playerArena.get(playerId);
        if (arenaId == null) {
            parties.removePlayer(playerId);
            return;
        }
        ArenaMatch match = matches.get(arenaId);
        if (match == null) {
            playerArena.remove(playerId);
            parties.removePlayer(playerId);
            return;
        }
        if (match.removeSpectator(playerId)) {
            playerArena.remove(playerId);
            parties.removePlayer(playerId);
            return;
        }
        if (!match.isLive()) {
            playerArena.remove(playerId);
            match.removeParticipant(playerId);
            handleWaitingRosterChange(match);
            parties.removePlayer(playerId);
            return;
        }
        Optional<TeamSide> side = match.teamOf(playerId);
        RosterSlot removed = match.removeParticipant(playerId);
        playerArena.remove(playerId);
        parties.removePlayer(playerId);
        if (removed == null) {
            return;
        }
        reserves.put(
                playerId,
                new ReconnectReserve(
                        playerId,
                        match.matchId(),
                        arenaId,
                        side.orElse(TeamSide.TEAM_A),
                        removed.role(),
                        tickCounter + RECONNECT_WINDOW_TICKS));
    }

    /**
     * Restores a disconnected participant while their reserve is active.
     *
     * @param playerId player id
     * @return result
     */
    public synchronized MatchActionResult reconnect(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        ReconnectReserve reserve = reserves.get(playerId);
        if (reserve == null) {
            return MatchActionResult.rejected("You have no active reconnect window.");
        }
        if (tickCounter >= reserve.expiresAtTick()) {
            reserves.remove(playerId);
            ArenaMatch expired = matches.get(reserve.arenaId());
            if (expired != null && expired.matchId().equals(reserve.matchId())) {
                checkAbandonmentAfterRemoval(expired);
            }
            return MatchActionResult.rejected("Your reconnect window expired.");
        }
        ArenaMatch match = matches.get(reserve.arenaId());
        if (match == null || !match.matchId().equals(reserve.matchId()) || !match.isLive()) {
            reserves.remove(playerId);
            return MatchActionResult.rejected("The match is no longer running.");
        }
        reserves.remove(playerId);
        if (match.slotOf(playerId).isEmpty()) {
            match.addParticipant(reserve.side(), new RosterSlot(playerId, reserve.role()));
        }
        playerArena.put(playerId, reserve.arenaId());
        return MatchActionResult.accepted(
                "Reconnected to the match on arena " + reserve.arenaId().value() + ".");
    }

    /**
     * Advances countdowns, kickoff locks, and reconnect expiry. Call once per
     * server tick.
     */
    public synchronized void tick() {
        tickCounter++;
        for (ArenaMatch match : List.copyOf(matches.values())) {
            if (match.phase() == MatchPhase.COUNTDOWN) {
                int remaining = match.countdownTicksRemaining() - 1;
                match.setCountdownTicksRemaining(remaining);
                if (remaining <= 0) {
                    MatchSnapshot snapshot = match.snapshot();
                    boolean allowed = eventSink.onMatchStart(match, snapshot);
                    if (allowed && match.phase() == MatchPhase.COUNTDOWN) {
                        match.transition(MatchPhase.KICKOFF);
                        match.setKickoffTicksRemaining(KICKOFF_LOCK_TICKS);
                    } else {
                        match.setCountdownTicksRemaining(RETRY_COUNTDOWN_TICKS);
                    }
                }
            } else if (match.phase() == MatchPhase.KICKOFF) {
                int remaining = match.kickoffTicksRemaining() - 1;
                match.setKickoffTicksRemaining(remaining);
                if (remaining <= 0) {
                    match.transition(MatchPhase.IN_PLAY);
                }
            }
        }
        Iterator<Map.Entry<UUID, ReconnectReserve>> iterator = reserves.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, ReconnectReserve> entry = iterator.next();
            ReconnectReserve reserve = entry.getValue();
            if (tickCounter < reserve.expiresAtTick()) {
                continue;
            }
            iterator.remove();
            ArenaMatch match = matches.get(reserve.arenaId());
            if (match != null && match.matchId().equals(reserve.matchId())) {
                checkAbandonmentAfterRemoval(match);
            }
        }
    }

    /**
     * Ends the active match on one arena.
     *
     * @param arenaId arena id
     * @param reason end reason
     * @return result
     */
    public synchronized MatchActionResult endMatch(ArenaId arenaId, MatchEndReason reason) {
        Objects.requireNonNull(arenaId, "arenaId");
        Objects.requireNonNull(reason, "reason");
        ArenaMatch match = matches.get(arenaId);
        if (match == null) {
            return MatchActionResult.rejected("No match is active on arena " + arenaId.value() + ".");
        }
        endInternal(match, reason);
        return MatchActionResult.accepted("Ended match on arena " + arenaId.value() + ".");
    }

    /**
     * Ends every match, clears queues, parties, spectators, and reserves.
     *
     * @param reason end reason used for every active match
     */
    public synchronized void shutdown(MatchEndReason reason) {
        Objects.requireNonNull(reason, "reason");
        for (ArenaMatch match : List.copyOf(matches.values())) {
            endInternal(match, reason);
        }
        for (LinkedHashSet<UUID> queue : queues.values()) {
            queue.clear();
        }
        queuedFormats.clear();
        preferredRoles.clear();
        playerArena.clear();
        reserves.clear();
        parties.clear();
    }

    /**
     * Snapshot for the active match on an arena.
     *
     * @param arenaId arena id
     * @return snapshot, or empty
     */
    public synchronized Optional<MatchSnapshot> matchByArena(ArenaId arenaId) {
        ArenaMatch match = matches.get(Objects.requireNonNull(arenaId, "arenaId"));
        return match == null ? Optional.empty() : Optional.of(match.snapshot());
    }

    /**
     * Snapshot for the match containing a player or spectator.
     *
     * @param playerId player id
     * @return snapshot, or empty
     */
    public synchronized Optional<MatchSnapshot> matchByPlayer(UUID playerId) {
        ArenaId arenaId = playerArena.get(Objects.requireNonNull(playerId, "playerId"));
        if (arenaId == null) {
            return Optional.empty();
        }
        ArenaMatch match = matches.get(arenaId);
        return match == null ? Optional.empty() : Optional.of(match.snapshot());
    }

    /**
     * Active match on an arena.
     *
     * @param arenaId arena id
     * @return match, or empty
     */
    public synchronized Optional<ArenaMatch> activeMatch(ArenaId arenaId) {
        return Optional.ofNullable(matches.get(Objects.requireNonNull(arenaId, "arenaId")));
    }

    /**
     * All active match snapshots.
     *
     * @return snapshots
     */
    public synchronized List<MatchSnapshot> matches() {
        List<MatchSnapshot> snapshots = new ArrayList<>();
        for (ArenaMatch match : matches.values()) {
            snapshots.add(match.snapshot());
        }
        return List.copyOf(snapshots);
    }

    /**
     * Queued players for one format in queue order.
     *
     * @param format format
     * @return player ids
     */
    public synchronized List<UUID> queuedPlayers(MatchFormat format) {
        return List.copyOf(queues.get(Objects.requireNonNull(format, "format")));
    }

    /**
     * Queue size for one format.
     *
     * @param format format
     * @return queued player count
     */
    public synchronized int queuedCount(MatchFormat format) {
        return queues.get(Objects.requireNonNull(format, "format")).size();
    }

    /**
     * Reports whether a player has an active reconnect reserve.
     *
     * @param playerId player id
     * @return {@code true} when reserved
     */
    public synchronized boolean isReserved(UUID playerId) {
        return reserves.containsKey(Objects.requireNonNull(playerId, "playerId"));
    }

    /**
     * Remaining reconnect reserve ticks.
     *
     * @param playerId player id
     * @return remaining ticks, or {@code 0}
     */
    public synchronized long reserveTicksRemaining(UUID playerId) {
        ReconnectReserve reserve = reserves.get(Objects.requireNonNull(playerId, "playerId"));
        return reserve == null ? 0L : Math.max(0L, reserve.expiresAtTick() - tickCounter);
    }

    /**
     * Queue sizes for status output.
     *
     * @return queue line per format
     */
    public synchronized List<String> queueLines() {
        List<String> lines = new ArrayList<>();
        for (MatchFormat format : MatchFormat.values()) {
            lines.add(format.id() + ": " + queues.get(format).size() + "/" + neededPlayers(format));
        }
        return List.copyOf(lines);
    }

    /**
     * Creates the public API service backed by this coordinator.
     *
     * @return match service
     */
    public io.github.leogalli.velin.api.match.MatchService service() {
        return new MatchServiceImpl(this);
    }

    private void tryStartQueued(MatchFormat format) {
        while (true) {
            List<UUID> selected = selectQueued(format);
            if (selected == null) {
                return;
            }
            MatchArenaView arena = findAvailableArena(format);
            if (arena == null) {
                return;
            }
            startMatch(format, arena, selected);
        }
    }

    private List<UUID> selectQueued(MatchFormat format) {
        LinkedHashSet<UUID> queue = queues.get(format);
        int needed = neededPlayers(format);
        if (queue.size() < needed) {
            return null;
        }
        List<UUID> queued = new ArrayList<>(queue);
        List<UUID> selected = new ArrayList<>();
        for (UUID playerId : queued) {
            if (selected.contains(playerId)) {
                continue;
            }
            List<UUID> group = new ArrayList<>();
            UUID partyId = parties.partyIdOf(playerId);
            if (partyId != null) {
                for (UUID member : parties.members(partyId)) {
                    if (queues.get(format).contains(member) && !selected.contains(member)) {
                        group.add(member);
                    }
                }
                if (group.isEmpty()) {
                    group.add(playerId);
                }
            } else {
                group.add(playerId);
            }
            if (format != MatchFormat.FREE_PLAY && group.size() > needed - selected.size()) {
                continue;
            }
            selected.addAll(group);
            if (selected.size() >= needed) {
                break;
            }
        }
        if (format == MatchFormat.FREE_PLAY) {
            return selected.isEmpty() ? null : selected;
        }
        return selected.size() == needed ? selected : null;
    }

    private void startMatch(MatchFormat format, MatchArenaView arena, List<UUID> selected) {
        List<TeamBalancer.Entry> entries = new ArrayList<>();
        for (UUID playerId : selected) {
            entries.add(new TeamBalancer.Entry(
                    playerId, ratings.ratingOf(playerId), preferredRoles.get(playerId), parties.partyIdOf(playerId)));
        }
        TeamBalancer.Assignment assignment = TeamBalancer.balance(entries, format, arena.rulesPreset());
        ArenaMatch match = new ArenaMatch(
                MatchId.of(UUID.randomUUID()), arena.arenaId(), format, arena.rulesPreset(), arena.maxSpectators());
        match.transition(MatchPhase.WAITING);
        for (RosterSlot slot : assignment.teamA()) {
            match.addParticipant(TeamSide.TEAM_A, slot);
        }
        for (RosterSlot slot : assignment.teamB()) {
            match.addParticipant(TeamSide.TEAM_B, slot);
        }
        for (UUID playerId : selected) {
            queues.get(format).remove(playerId);
            queuedFormats.remove(playerId);
            playerArena.put(playerId, arena.arenaId());
        }
        matches.put(arena.arenaId(), match);
        match.setCountdownTicksRemaining(COUNTDOWN_TICKS);
        match.transition(MatchPhase.COUNTDOWN);
    }

    private void removeFromQueue(UUID playerId) {
        MatchFormat format = queuedFormats.get(playerId);
        if (format == null) {
            return;
        }
        List<UUID> removed = new ArrayList<>();
        removed.add(playerId);
        if (parties.isLeader(playerId)) {
            Optional<PartyManager.PartyView> party = parties.partyOf(playerId);
            if (party.isPresent()) {
                removed.addAll(party.get().members());
            }
        }
        for (UUID member : removed) {
            MatchFormat memberFormat = queuedFormats.get(member);
            if (memberFormat != null) {
                queues.get(memberFormat).remove(member);
                queuedFormats.remove(member);
            }
        }
    }

    private void handleWaitingRosterChange(ArenaMatch match) {
        if (match.participantIds().isEmpty()) {
            endInternal(match, MatchEndReason.ABANDONED);
            return;
        }
        if (match.phase() == MatchPhase.COUNTDOWN && match.participantIds().size() < capacity(match.format())) {
            match.transition(MatchPhase.WAITING);
            match.setCountdownTicksRemaining(0);
        }
    }

    private void checkAbandonmentAfterRemoval(ArenaMatch match) {
        if (!match.isLive()) {
            return;
        }
        boolean belowMinimum;
        if (match.format() == MatchFormat.FREE_PLAY) {
            belowMinimum = match.participantIds().isEmpty();
        } else {
            belowMinimum = match.activeCount(TeamSide.TEAM_A) < match.format().playersPerTeam()
                    || match.activeCount(TeamSide.TEAM_B) < match.format().playersPerTeam();
        }
        if (belowMinimum) {
            endInternal(match, MatchEndReason.ABANDONED);
        }
    }

    private void endInternal(ArenaMatch match, MatchEndReason reason) {
        MatchSnapshot snapshot = match.snapshot();
        List<UUID> attached = match.attachedPlayerIds();
        eventSink.onMatchEnd(match, snapshot, reason);
        match.transition(MatchPhase.IDLE);
        matches.remove(match.arenaId(), match);
        for (UUID playerId : attached) {
            playerArena.remove(playerId, match.arenaId());
        }
        reserves.values().removeIf(reserve -> reserve.matchId().equals(match.matchId()));
    }

    private MatchArenaView findAvailableArena(MatchFormat format) {
        for (MatchArenaView view : arenaSource.arenas()) {
            if (view.usableFor(format) && !matches.containsKey(view.arenaId())) {
                return view;
            }
        }
        return null;
    }

    private static MatchFormat defaultFormat(MatchArenaView view) {
        for (MatchFormat format : MatchFormat.values()) {
            if (view.formats().contains(format)) {
                return format;
            }
        }
        return null;
    }

    private static int neededPlayers(MatchFormat format) {
        return format == MatchFormat.FREE_PLAY ? 1 : format.playersPerTeam() * 2;
    }

    private static int capacity(MatchFormat format) {
        return format == MatchFormat.FREE_PLAY ? 1 : format.playersPerTeam() * 2;
    }
}
