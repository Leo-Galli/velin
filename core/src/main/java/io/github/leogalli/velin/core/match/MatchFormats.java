package io.github.leogalli.velin.core.match;

import io.github.leogalli.velin.api.match.MatchFormat;
import java.util.Locale;

/**
 * Parses player-facing format identifiers.
 */
public final class MatchFormats {

    private MatchFormats() {
    }

    /**
     * Parses a format id or enum name case-insensitively.
     *
     * @param raw raw text
     * @return format, or {@code null} when unknown
     */
    public static MatchFormat parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT).replace('-', '_');
        for (MatchFormat format : MatchFormat.values()) {
            if (format.id().equalsIgnoreCase(normalized) || format.name().toLowerCase(Locale.ROOT).equals(normalized)) {
                return format;
            }
        }
        return null;
    }

    /**
     * Lists format ids for messages and tab completion.
     *
     * @return comma-separated ids
     */
    public static String listIds() {
        StringBuilder builder = new StringBuilder();
        for (MatchFormat format : MatchFormat.values()) {
            if (builder.length() > 0) {
                builder.append(", ");
            }
            builder.append(format.id());
        }
        return builder.toString();
    }
}
