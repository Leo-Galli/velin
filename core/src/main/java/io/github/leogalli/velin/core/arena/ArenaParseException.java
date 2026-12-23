package io.github.leogalli.velin.core.arena;

/**
 * Fail-closed arena document error. The file cannot be loaded or enabled.
 */
public final class ArenaParseException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates a parse failure.
     *
     * @param message precise failure text
     */
    public ArenaParseException(String message) {
        super(message);
    }

    /**
     * Creates a parse failure with a cause.
     *
     * @param message precise failure text
     * @param cause underlying error
     */
    public ArenaParseException(String message, Throwable cause) {
        super(message, cause);
    }
}
