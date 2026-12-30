package io.github.leogalli.velin.core.rules;

/**
 * Association football restart kinds.
 */
public enum RestartType {
    /** Kickoff from the centre spot. */
    KICKOFF,
    /** Throw-in from the touchline where the ball left play. */
    THROW_IN,
    /** Goal kick from inside the defending goal area. */
    GOAL_KICK,
    /** Corner kick from the nearest corner arc. */
    CORNER_KICK,
    /** Direct free kick from the foul spot. */
    DIRECT_FREE_KICK,
    /** Indirect free kick for a non-direct technical offence. */
    INDIRECT_FREE_KICK,
    /** Penalty kick from the penalty mark. */
    PENALTY_KICK
}
