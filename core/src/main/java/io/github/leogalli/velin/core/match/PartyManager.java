package io.github.leogalli.velin.core.match;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * In-memory party groups for party queueing.
 *
 * <p>A party has one leader and at most {@value #MAX_PARTY_SIZE} members.
 * Party identity stays stable when the leader leaves and another member is
 * promoted.
 */
public final class PartyManager {

    /** Maximum party size, matching the largest team size. */
    public static final int MAX_PARTY_SIZE = 11;

    private final Map<UUID, Party> parties = new LinkedHashMap<>();
    private final Map<UUID, UUID> partyByPlayer = new LinkedHashMap<>();

    /**
     * Immutable party view.
     *
     * @param partyId party identity
     * @param leader current leader
     * @param members all members including the leader
     */
    public record PartyView(UUID partyId, UUID leader, List<UUID> members) {

        /**
         * Copies members and rejects nulls.
         */
        public PartyView {
            Objects.requireNonNull(partyId, "partyId");
            Objects.requireNonNull(leader, "leader");
            members = List.copyOf(members);
        }
    }

    /**
     * Creates a party with the actor as leader.
     *
     * @param actor player creating the party
     * @return empty on success, or a rejection message
     */
    public Optional<String> create(UUID actor) {
        Objects.requireNonNull(actor, "actor");
        if (partyByPlayer.containsKey(actor)) {
            return Optional.of("You are already in a party.");
        }
        Party party = new Party(UUID.randomUUID(), actor);
        parties.put(party.id, party);
        partyByPlayer.put(actor, party.id);
        return Optional.empty();
    }

    /**
     * Adds a player to the actor's party.
     *
     * @param actor party leader or member inviting
     * @param target player to add
     * @return empty on success, or a rejection message
     */
    public Optional<String> join(UUID actor, UUID target) {
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(target, "target");
        if (actor.equals(target)) {
            return Optional.of("You cannot join your own party.");
        }
        Party party = partyOfInternal(actor);
        if (party == null) {
            return Optional.of("Create a party first with /velin party create.");
        }
        if (!party.leader.equals(actor)) {
            return Optional.of("Only the party leader can add players.");
        }
        if (partyByPlayer.containsKey(target)) {
            return Optional.of("That player is already in a party.");
        }
        if (party.members.size() >= MAX_PARTY_SIZE) {
            return Optional.of("The party is full.");
        }
        party.members.add(target);
        partyByPlayer.put(target, party.id);
        return Optional.empty();
    }

    /**
     * Removes a player from their party. The first remaining member becomes
     * leader; an empty party is deleted.
     *
     * @param playerId player leaving
     * @return empty on success, or a rejection message
     */
    public Optional<String> leave(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        Party party = partyOfInternal(playerId);
        if (party == null) {
            return Optional.of("You are not in a party.");
        }
        party.members.remove(playerId);
        partyByPlayer.remove(playerId);
        if (party.members.isEmpty()) {
            parties.remove(party.id);
        } else if (party.leader.equals(playerId)) {
            party.leader = party.members.iterator().next();
        }
        return Optional.empty();
    }

    /**
     * Disbands the actor's party when the actor is the leader.
     *
     * @param actor party leader
     * @return empty on success, or a rejection message
     */
    public Optional<String> disband(UUID actor) {
        Objects.requireNonNull(actor, "actor");
        Party party = partyOfInternal(actor);
        if (party == null) {
            return Optional.of("You are not in a party.");
        }
        if (!party.leader.equals(actor)) {
            return Optional.of("Only the party leader can disband the party.");
        }
        for (UUID member : party.members) {
            partyByPlayer.remove(member);
        }
        parties.remove(party.id);
        return Optional.empty();
    }

    /**
     * Looks up a player's party.
     *
     * @param playerId player id
     * @return party view, or empty
     */
    public Optional<PartyView> partyOf(UUID playerId) {
        Party party = partyOfInternal(playerId);
        return party == null ? Optional.empty() : Optional.of(new PartyView(party.id, party.leader, new ArrayList<>(party.members)));
    }

    /**
     * Party identity for a player.
     *
     * @param playerId player id
     * @return party id, or {@code null}
     */
    public UUID partyIdOf(UUID playerId) {
        Party party = partyOfInternal(playerId);
        return party == null ? null : party.id;
    }

    /**
     * Reports whether a player leads a party.
     *
     * @param playerId player id
     * @return {@code true} when leader
     */
    public boolean isLeader(UUID playerId) {
        Party party = partyOfInternal(playerId);
        return party != null && party.leader.equals(playerId);
    }

    /**
     * Members of a party.
     *
     * @param partyId party id
     * @return members, or empty when unknown
     */
    public List<UUID> members(UUID partyId) {
        Party party = parties.get(Objects.requireNonNull(partyId, "partyId"));
        return party == null ? List.of() : List.copyOf(party.members);
    }

    /**
     * Removes a player from every party and deletes an emptied party.
     *
     * @param playerId player id
     */
    public void removePlayer(UUID playerId) {
        leave(playerId);
    }

    /**
     * Clears all parties.
     */
    public void clear() {
        parties.clear();
        partyByPlayer.clear();
    }

    private Party partyOfInternal(UUID playerId) {
        UUID partyId = partyByPlayer.get(playerId);
        return partyId == null ? null : parties.get(partyId);
    }

    private static final class Party {

        private final UUID id;
        private UUID leader;
        private final LinkedHashSet<UUID> members = new LinkedHashSet<>();

        private Party(UUID id, UUID leader) {
            this.id = id;
            this.leader = leader;
            this.members.add(leader);
        }
    }
}
