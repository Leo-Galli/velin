package io.github.leogalli.velin.physics;

import java.util.Objects;
import java.util.Optional;

/**
 * One contact resolved during a tick.
 *
 * <p>Posts and crossbar do not change last touch. Callers that track last touch
 * should ignore those kinds.
 *
 * @param kind contact type
 * @param goalEnd goal involved, empty for ground and wall contacts
 */
public record CollisionEvent(CollisionKind kind, Optional<GoalEnd> goalEnd) {

    /**
     * Validates the contact payload.
     */
    public CollisionEvent {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(goalEnd, "goalEnd");
    }

    /**
     * Ground contact.
     *
     * @return event
     */
    public static CollisionEvent ground() {
        return new CollisionEvent(CollisionKind.GROUND, Optional.empty());
    }

    /**
     * Wall contact.
     *
     * @return event
     */
    public static CollisionEvent wall() {
        return new CollisionEvent(CollisionKind.WALL, Optional.empty());
    }

    /**
     * Goal-frame or net contact.
     *
     * @param kind contact type
     * @param goalEnd goal
     * @return event
     */
    public static CollisionEvent atGoal(CollisionKind kind, GoalEnd goalEnd) {
        return new CollisionEvent(kind, Optional.of(goalEnd));
    }
}
