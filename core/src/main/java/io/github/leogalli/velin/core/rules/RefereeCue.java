package io.github.leogalli.velin.core.rules;

/**
 * Referee whistle and signal cues mapped to vanilla sounds until the resource
 * pack provides the synthesized whistle set.
 */
public enum RefereeCue {
    /** Kickoff signal. */
    KICKOFF("kickoff"),
    /** Throw-in, goal kick, corner, or free kick restart. */
    RESTART("restart"),
    /** Legal goal. */
    GOAL("goal"),
    /** Full-time signal. */
    FULL_TIME("full time"),
    /** Foul whistle. */
    FOUL("foul"),
    /** Halftime signal. */
    HALFTIME("halftime"),
    /** Extra-time signal. */
    EXTRA_TIME("extra time"),
    /** Penalty shootout signal. */
    SHOOTOUT("shootout");

    private final String label;

    RefereeCue(String label) {
        this.label = label;
    }

    /**
     * Human-readable cue label.
     *
     * @return label
     */
    public String label() {
        return label;
    }
}
