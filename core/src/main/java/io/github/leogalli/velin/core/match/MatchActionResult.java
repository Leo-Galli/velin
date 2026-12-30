package io.github.leogalli.velin.core.match;

import java.util.Objects;

/**
 * Player-facing result of a match, queue, or spectator request.
 *
 * @param accepted {@code true} when the request succeeded
 * @param message short English status message
 */
public record MatchActionResult(boolean accepted, String message) {

    /**
     * Rejects a null message.
     */
    public MatchActionResult {
        Objects.requireNonNull(message, "message");
    }

    /**
     * Accepted result.
     *
     * @param message status message
     * @return accepted result
     */
    public static MatchActionResult accepted(String message) {
        return new MatchActionResult(true, message);
    }

    /**
     * Rejected result.
     *
     * @param message status message
     * @return rejected result
     */
    public static MatchActionResult rejected(String message) {
        return new MatchActionResult(false, message);
    }
}
