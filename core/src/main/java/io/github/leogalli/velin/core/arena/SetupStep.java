package io.github.leogalli.velin.core.arena;

/**
 * Ordered arena setup wizard steps.
 */
public enum SetupStep {
    /** Confirm arena id and world. */
    IDENTITY,
    /** Place pitch corners A and B. */
    PITCH_CORNERS,
    /** Record playing-surface Y. */
    SURFACE,
    /** Place negative-Z then positive-Z goal centres. */
    GOALS,
    /** Confirm goal width, height, and depth. */
    GOAL_SIZE,
    /** Place or accept the centre spot. */
    CENTRE,
    /** Place or accept penalty marks. */
    PENALTY_MARKS,
    /** Place required team role spawns. */
    ROLE_SPAWNS,
    /** Place lobby and spectator spawns. */
    LOBBY_SPECTATOR,
    /** Place optional celebration cameras. */
    CAMERAS,
    /** Run the geometry validator. */
    VALIDATE,
    /** Save and optionally enable. */
    SAVE
}
