package io.github.leogalli.velin.api.arena;

import java.util.List;
import java.util.Objects;

/**
 * Immutable result of an arena geometry validation.
 *
 * @param valid {@code true} when the arena may be enabled
 * @param failures unmodifiable failure messages; empty only when {@code valid} is {@code true}
 */
public record ValidationStatus(boolean valid, List<String> failures) {

    /**
     * Copies the failure list and checks consistency with {@code valid}.
     */
    public ValidationStatus {
        Objects.requireNonNull(failures, "failures");
        failures = List.copyOf(failures);
        if (valid && !failures.isEmpty()) {
            throw new IllegalArgumentException("A valid status cannot contain failures");
        }
        if (!valid && failures.isEmpty()) {
            throw new IllegalArgumentException("An invalid status must contain at least one failure");
        }
    }

    /**
     * Successful validation.
     *
     * @return a valid status
     */
    public static ValidationStatus success() {
        return new ValidationStatus(true, List.of());
    }

    /**
     * Failed validation.
     *
     * @param failures failure messages
     * @return an invalid status
     */
    public static ValidationStatus failure(List<String> failures) {
        return new ValidationStatus(false, failures);
    }
}
