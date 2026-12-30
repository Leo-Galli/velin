package io.github.leogalli.velin.core.match;

import io.github.leogalli.velin.api.match.MatchPhase;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Match phase state machine with documented legal transitions.
 *
 * <p>Transitions:
 * <ul>
 *   <li>{@code DISABLED -> IDLE}</li>
 *   <li>{@code IDLE -> WAITING}</li>
 *   <li>{@code WAITING -> COUNTDOWN, IDLE}</li>
 *   <li>{@code COUNTDOWN -> KICKOFF, WAITING, IDLE}</li>
 *   <li>{@code KICKOFF -> IN_PLAY, IDLE}</li>
 *   <li>{@code IN_PLAY -> RESTART, GOAL_PAUSE, HALFTIME, FULLTIME, IDLE}</li>
 *   <li>{@code RESTART -> IN_PLAY, IDLE}</li>
 *   <li>{@code GOAL_PAUSE -> KICKOFF, IDLE}</li>
 *   <li>{@code HALFTIME -> KICKOFF, IDLE}</li>
 *   <li>{@code FULLTIME -> EXTRA_TIME, GOLDEN_GOAL, SHOOTOUT, POST_MATCH, IDLE}</li>
 *   <li>{@code EXTRA_TIME -> FULLTIME_ET, GOAL_PAUSE, IDLE}</li>
 *   <li>{@code FULLTIME_ET -> IDLE}</li>
 *   <li>{@code GOLDEN_GOAL -> POST_MATCH, IDLE}</li>
 *   <li>{@code SHOOTOUT -> POST_MATCH, IDLE}</li>
 *   <li>{@code POST_MATCH -> WAITING, IDLE}</li>
 * </ul>
 *
 * <p>Every live state can move to {@code IDLE} for forced cleanup when an admin
 * stops a match or the plugin disables. All other transitions are illegal.
 */
public final class MatchLifecycle {

    private static final Map<MatchPhase, Set<MatchPhase>> ALLOWED = buildAllowed();

    private MatchPhase phase;

    /**
     * Creates a lifecycle starting in the given phase.
     *
     * @param initial initial phase
     */
    public MatchLifecycle(MatchPhase initial) {
        this.phase = Objects.requireNonNull(initial, "initial");
    }

    /**
     * Current phase.
     *
     * @return current phase
     */
    public MatchPhase phase() {
        return phase;
    }

    /**
     * Reports whether a transition is legal from the current phase.
     *
     * @param target target phase
     * @return {@code true} when legal
     */
    public boolean canTransition(MatchPhase target) {
        Objects.requireNonNull(target, "target");
        return ALLOWED.getOrDefault(phase, Set.of()).contains(target);
    }

    /**
     * Moves to a target phase when legal.
     *
     * @param target target phase
     * @return {@code true} when the transition happened
     */
    public boolean transition(MatchPhase target) {
        if (!canTransition(target)) {
            return false;
        }
        phase = target;
        return true;
    }

    /**
     * Legal targets from one phase.
     *
     * @param from source phase
     * @return immutable set of legal targets
     */
    public static Set<MatchPhase> allowedTargets(MatchPhase from) {
        return ALLOWED.getOrDefault(Objects.requireNonNull(from, "from"), Set.of());
    }

    private static Map<MatchPhase, Set<MatchPhase>> buildAllowed() {
        EnumMap<MatchPhase, Set<MatchPhase>> map = new EnumMap<>(MatchPhase.class);
        map.put(MatchPhase.DISABLED, EnumSet.of(MatchPhase.IDLE));
        map.put(MatchPhase.IDLE, EnumSet.of(MatchPhase.WAITING));
        map.put(MatchPhase.WAITING, EnumSet.of(MatchPhase.COUNTDOWN, MatchPhase.IDLE));
        map.put(MatchPhase.COUNTDOWN, EnumSet.of(MatchPhase.KICKOFF, MatchPhase.WAITING, MatchPhase.IDLE));
        map.put(MatchPhase.KICKOFF, EnumSet.of(MatchPhase.IN_PLAY, MatchPhase.IDLE));
        map.put(
                MatchPhase.IN_PLAY,
                EnumSet.of(
                        MatchPhase.RESTART,
                        MatchPhase.GOAL_PAUSE,
                        MatchPhase.HALFTIME,
                        MatchPhase.FULLTIME,
                        MatchPhase.IDLE));
        map.put(MatchPhase.RESTART, EnumSet.of(MatchPhase.IN_PLAY, MatchPhase.IDLE));
        map.put(MatchPhase.GOAL_PAUSE, EnumSet.of(MatchPhase.KICKOFF, MatchPhase.IDLE));
        map.put(MatchPhase.HALFTIME, EnumSet.of(MatchPhase.KICKOFF, MatchPhase.IDLE));
        map.put(
                MatchPhase.FULLTIME,
                EnumSet.of(MatchPhase.EXTRA_TIME, MatchPhase.GOLDEN_GOAL, MatchPhase.SHOOTOUT, MatchPhase.POST_MATCH, MatchPhase.IDLE));
        map.put(MatchPhase.EXTRA_TIME, EnumSet.of(MatchPhase.FULLTIME_ET, MatchPhase.GOAL_PAUSE, MatchPhase.IDLE));
                map.put(MatchPhase.FULLTIME_ET, EnumSet.of(MatchPhase.IDLE));
        map.put(MatchPhase.GOLDEN_GOAL, EnumSet.of(MatchPhase.POST_MATCH, MatchPhase.IDLE));
        map.put(MatchPhase.SHOOTOUT, EnumSet.of(MatchPhase.POST_MATCH, MatchPhase.IDLE));
        map.put(MatchPhase.POST_MATCH, EnumSet.of(MatchPhase.WAITING, MatchPhase.IDLE));
        EnumMap<MatchPhase, Set<MatchPhase>> frozen = new EnumMap<>(MatchPhase.class);
        for (Map.Entry<MatchPhase, Set<MatchPhase>> entry : map.entrySet()) {
            frozen.put(entry.getKey(), Collections.unmodifiableSet(entry.getValue()));
        }
        return Collections.unmodifiableMap(frozen);
    }
}
