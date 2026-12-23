package io.github.leogalli.velin.core.arena;

/**
 * Arena file that failed schema validation and was not loaded.
 *
 * @param fileName file name
 * @param reason precise failure
 */
public record FailedArenaFile(String fileName, String reason) {

    /**
     * Rejects blank values.
     */
    public FailedArenaFile {
        if (fileName == null || fileName.isBlank() || reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Failed arena file fields must not be blank");
        }
    }
}
