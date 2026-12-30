package io.github.leogalli.velin.core.rules;

import java.util.Objects;
import java.util.Optional;

/**
 * Rules-level camping decision.
 *
 * @param status camping status for the update
 * @param indirectFreeKick indirect free kick plan when Official Rules award one
 */
public record CampingDecision(CampingStatus status, Optional<RestartPlan> indirectFreeKick) {

    /**
     * Validates fields.
     */
    public CampingDecision {
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(indirectFreeKick, "indirectFreeKick");
    }
}
