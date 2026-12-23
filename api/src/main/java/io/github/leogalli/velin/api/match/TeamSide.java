package io.github.leogalli.velin.api.match;

/**
 * Side in a two-team association football match.
 *
 * <p>Team A defends the negative-Z goal in the first half. Halftime swaps ends.
 */
public enum TeamSide {
    /** First-half negative-Z defending side. */
    TEAM_A,
    /** First-half positive-Z defending side. */
    TEAM_B
}
