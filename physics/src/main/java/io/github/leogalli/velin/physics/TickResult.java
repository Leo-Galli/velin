package io.github.leogalli.velin.physics;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Contacts and play outcome from one server tick.
 *
 * @param collisions contacts resolved during the tick, in encounter order
 * @param outcome play result, {@link PlayOutcome#IN_PLAY} when nothing crossed
 * @param scoringEnd goal that was scored, empty unless {@code outcome} is {@link PlayOutcome#GOAL}
 */
public record TickResult(List<CollisionEvent> collisions, PlayOutcome outcome, Optional<GoalEnd> scoringEnd) {

    /**
     * Validates and copies the result.
     */
    public TickResult {
        collisions = List.copyOf(Objects.requireNonNull(collisions, "collisions"));
        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(scoringEnd, "scoringEnd");
        if (outcome == PlayOutcome.GOAL && scoringEnd.isEmpty()) {
            throw new IllegalArgumentException("A goal result requires a scoring end");
        }
        if (outcome != PlayOutcome.GOAL && scoringEnd.isPresent()) {
            throw new IllegalArgumentException("Only a goal result may name a scoring end");
        }
    }

    /**
     * In-play result with the given contacts.
     *
     * @param collisions contacts
     * @return result
     */
    public static TickResult inPlay(List<CollisionEvent> collisions) {
        return new TickResult(collisions, PlayOutcome.IN_PLAY, Optional.empty());
    }
}
