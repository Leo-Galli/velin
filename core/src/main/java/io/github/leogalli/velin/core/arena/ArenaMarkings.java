package io.github.leogalli.velin.core.arena;

import java.util.List;

/**
 * Stored pitch markings used by validation and later restart placement.
 *
 * @param negativeZPenaltyArea penalty area at the negative-Z goal
 * @param positiveZPenaltyArea penalty area at the positive-Z goal
 * @param negativeZGoalArea goal area at the negative-Z goal
 * @param positiveZGoalArea goal area at the positive-Z goal
 * @param centreSpot centre spot
 * @param negativeZPenaltyMark penalty mark in front of the negative-Z goal
 * @param positiveZPenaltyMark penalty mark in front of the positive-Z goal
 * @param cornerArcs four corner-arc centres
 */
public record ArenaMarkings(
        AxisBox negativeZPenaltyArea,
        AxisBox positiveZPenaltyArea,
        AxisBox negativeZGoalArea,
        AxisBox positiveZGoalArea,
        ArenaPoint centreSpot,
        ArenaPoint negativeZPenaltyMark,
        ArenaPoint positiveZPenaltyMark,
        List<ArenaPoint> cornerArcs) {

    /**
     * Copies the corner list and rejects nulls.
     */
    public ArenaMarkings {
        if (negativeZPenaltyArea == null
                || positiveZPenaltyArea == null
                || negativeZGoalArea == null
                || positiveZGoalArea == null
                || centreSpot == null
                || negativeZPenaltyMark == null
                || positiveZPenaltyMark == null
                || cornerArcs == null) {
            throw new IllegalArgumentException("Arena markings must not contain nulls");
        }
        cornerArcs = List.copyOf(cornerArcs);
    }
}
