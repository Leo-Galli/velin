package io.github.leogalli.velin.core.rules;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Tracks foul counts, yellow cards, and send-offs for one match.
 *
 * <p>A reckless tackle or a repeated foul receives a yellow card. A second
 * yellow becomes a red card. Serious foul play is a straight red card.
 */
public final class DisciplineBook {

    /** Foul count at which an ordinary repeated foul becomes a bookable offence. */
    public static final int REPEATED_FOUL_THRESHOLD = 2;

    private final Map<UUID, Integer> foulCounts = new HashMap<>();
    private final Map<UUID, Integer> yellowCards = new HashMap<>();
    private final Set<UUID> sentOff = new HashSet<>();

    /**
     * Creates an empty discipline book.
     */
    public DisciplineBook() {
    }

    /**
     * Records a foul and returns the card decision.
     *
     * @param playerId fouling player
     * @param reckless reckless tackle flag
     * @param seriousFoulPlay serious foul play flag
     * @param cardsEnabled {@code false} when cards are disabled
     * @return card decision
     */
    public CardDecision recordFoul(UUID playerId, boolean reckless, boolean seriousFoulPlay, boolean cardsEnabled) {
        Objects.requireNonNull(playerId, "playerId");
        if (!cardsEnabled || sentOff.contains(playerId)) {
            return CardDecision.NONE;
        }
        if (seriousFoulPlay) {
            sentOff.add(playerId);
            return CardDecision.RED;
        }
        int fouls = foulCounts.merge(playerId, 1, Integer::sum);
        boolean repeated = fouls >= REPEATED_FOUL_THRESHOLD;
        if (!reckless && !repeated) {
            return CardDecision.NONE;
        }
        int yellows = yellowCards.merge(playerId, 1, Integer::sum);
        if (yellows >= 2) {
            sentOff.add(playerId);
            return CardDecision.RED;
        }
        return CardDecision.YELLOW;
    }

    /**
     * Fouls recorded for a player.
     *
     * @param playerId player id
     * @return foul count
     */
    public int foulCount(UUID playerId) {
        return foulCounts.getOrDefault(Objects.requireNonNull(playerId, "playerId"), 0);
    }

    /**
     * Yellow cards shown to a player.
     *
     * @param playerId player id
     * @return yellow card count
     */
    public int yellowCount(UUID playerId) {
        return yellowCards.getOrDefault(Objects.requireNonNull(playerId, "playerId"), 0);
    }

    /**
     * Reports whether a player has been sent off.
     *
     * @param playerId player id
     * @return {@code true} when sent off
     */
    public boolean isSentOff(UUID playerId) {
        return sentOff.contains(Objects.requireNonNull(playerId, "playerId"));
    }

    /**
     * Sent-off players in this match.
     *
     * @return immutable set of player ids
     */
    public Set<UUID> sentOffPlayers() {
        return Collections.unmodifiableSet(Set.copyOf(sentOff));
    }
}
