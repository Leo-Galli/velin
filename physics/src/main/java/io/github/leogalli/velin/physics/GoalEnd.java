package io.github.leogalli.velin.physics;

/**
 * Which goal a collision or crossing refers to, in the arena local frame.
 */
public enum GoalEnd {
    /** Goal at local negative Z. Team A defends this end in the first half. */
    NEGATIVE_Z,
    /** Goal at local positive Z. Team B defends this end in the first half. */
    POSITIVE_Z
}
