package io.github.leogalli.velin.api.arena;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Immutable arena identity.
 *
 * @param value arena id matching {@code [a-z0-9_]{3,32}}
 */
public record ArenaId(String value) {

    private static final Pattern PATTERN = Pattern.compile("[a-z0-9_]{3,32}");

    /**
     * Validates the arena id.
     */
    public ArenaId {
        Objects.requireNonNull(value, "value");
        if (!PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("Arena id must match [a-z0-9_]{3,32}: " + value);
        }
    }

    /**
     * Creates an arena id from a raw string.
     *
     * @param value the raw id
     * @return the validated id
     */
    public static ArenaId of(String value) {
        return new ArenaId(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
