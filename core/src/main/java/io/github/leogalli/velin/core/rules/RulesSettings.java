package io.github.leogalli.velin.core.rules;

import io.github.leogalli.velin.api.arena.RulesPreset;
import java.util.Objects;

/**
 * Rule tuning derived from an arena preset and optional arena overrides.
 *
 * @param preset active rules preset
 * @param halfSeconds regulation half length in seconds
 * @param halftimeSwap {@code true} when teams swap ends at halftime
 * @param stoppageCapSeconds maximum added stoppage time per half
 * @param extraTimeEnabled {@code true} when extra time is played after a draw
 * @param extraTimeHalfSeconds extra-time half length in seconds
 * @param goldenGoalEnabled {@code true} when the next extra-time goal wins
 * @param shootoutEnabled {@code true} when a tied match goes to a shootout
 * @param foulsEnabled {@code true} when fouls are awarded
 * @param cardsEnabled {@code true} when yellow and red cards are shown
 * @param quickRestartDelayTicks delay before the ball is handed to the restart taker
 * @param opponentPushDistanceMetres minimum opponent distance at a restart
 * @param arcadeAutoStart {@code true} when Arcade starts play without a kickoff touch
 */
public record RulesSettings(
        RulesPreset preset,
        int halfSeconds,
        boolean halftimeSwap,
        int stoppageCapSeconds,
        boolean extraTimeEnabled,
        int extraTimeHalfSeconds,
        boolean goldenGoalEnabled,
        boolean shootoutEnabled,
        boolean foulsEnabled,
        boolean cardsEnabled,
        int quickRestartDelayTicks,
        double opponentPushDistanceMetres,
        boolean arcadeAutoStart) {

    /** Arcade regulation half length in seconds. */
    public static final int ARCADE_HALF_SECONDS = 300;

    /** Official Rules regulation half length in seconds. */
    public static final int OFFICIAL_HALF_SECONDS = 480;

    /** Default stoppage-time cap per half in seconds. */
    public static final int DEFAULT_STOPPAGE_CAP_SECONDS = 60;

    /** Default extra-time half length in seconds. */
    public static final int DEFAULT_EXTRA_TIME_HALF_SECONDS = 120;

    /** Arcade quick restart delay in ticks. */
    public static final int ARCADE_QUICK_RESTART_DELAY_TICKS = 40;

    /** Arcade opponent distance at a restart in metres. */
    public static final double ARCADE_PUSH_DISTANCE_METRES = 3.0;

    /** Official Rules opponent distance at a restart in metres. */
    public static final double OFFICIAL_PUSH_DISTANCE_METRES = 9.15;

    /**
     * Validates numeric bounds.
     */
    public RulesSettings {
        Objects.requireNonNull(preset, "preset");
        if (halfSeconds <= 0) {
            throw new IllegalArgumentException("halfSeconds must be positive");
        }
        if (stoppageCapSeconds < 0) {
            throw new IllegalArgumentException("stoppageCapSeconds must not be negative");
        }
        if (extraTimeHalfSeconds <= 0) {
            throw new IllegalArgumentException("extraTimeHalfSeconds must be positive");
        }
        if (quickRestartDelayTicks < 0) {
            throw new IllegalArgumentException("quickRestartDelayTicks must not be negative");
        }
        if (!Double.isFinite(opponentPushDistanceMetres) || opponentPushDistanceMetres < 0.0) {
            throw new IllegalArgumentException("opponentPushDistanceMetres must be finite and not negative");
        }
    }

    /**
     * Default Arcade settings: fast continuous play with reduced restart distance.
     *
     * @return arcade settings
     */
    public static RulesSettings arcade() {
        return new RulesSettings(
                RulesPreset.ARCADE,
                ARCADE_HALF_SECONDS,
                true,
                DEFAULT_STOPPAGE_CAP_SECONDS,
                false,
                DEFAULT_EXTRA_TIME_HALF_SECONDS,
                false,
                false,
                false,
                false,
                ARCADE_QUICK_RESTART_DELAY_TICKS,
                ARCADE_PUSH_DISTANCE_METRES,
                true);
    }

    /**
     * Default Official Rules settings: IFAB restart distances, fouls, and cards.
     *
     * @return official settings
     */
    public static RulesSettings official() {
        return new RulesSettings(
                RulesPreset.OFFICIAL,
                OFFICIAL_HALF_SECONDS,
                true,
                DEFAULT_STOPPAGE_CAP_SECONDS,
                false,
                DEFAULT_EXTRA_TIME_HALF_SECONDS,
                false,
                true,
                true,
                true,
                0,
                OFFICIAL_PUSH_DISTANCE_METRES,
                false);
    }

    /**
     * Default settings for a preset.
     *
     * @param preset rules preset
     * @return settings
     */
    public static RulesSettings forPreset(RulesPreset preset) {
        return Objects.requireNonNull(preset, "preset") == RulesPreset.OFFICIAL ? official() : arcade();
    }

    /**
     * Copy with extra time enabled or disabled.
     *
     * @param enabled extra time flag
     * @return copy
     */
    public RulesSettings withExtraTime(boolean enabled) {
        return new RulesSettings(
                preset,
                halfSeconds,
                halftimeSwap,
                stoppageCapSeconds,
                enabled,
                extraTimeHalfSeconds,
                goldenGoalEnabled,
                shootoutEnabled,
                foulsEnabled,
                cardsEnabled,
                quickRestartDelayTicks,
                opponentPushDistanceMetres,
                arcadeAutoStart);
    }

    /**
     * Copy with golden goal enabled or disabled.
     *
     * @param enabled golden goal flag
     * @return copy
     */
    public RulesSettings withGoldenGoal(boolean enabled) {
        return new RulesSettings(
                preset,
                halfSeconds,
                halftimeSwap,
                stoppageCapSeconds,
                extraTimeEnabled,
                extraTimeHalfSeconds,
                enabled,
                shootoutEnabled,
                foulsEnabled,
                cardsEnabled,
                quickRestartDelayTicks,
                opponentPushDistanceMetres,
                arcadeAutoStart);
    }

    /**
     * Copy with shootout enabled or disabled.
     *
     * @param enabled shootout flag
     * @return copy
     */
    public RulesSettings withShootout(boolean enabled) {
        return new RulesSettings(
                preset,
                halfSeconds,
                halftimeSwap,
                stoppageCapSeconds,
                extraTimeEnabled,
                extraTimeHalfSeconds,
                goldenGoalEnabled,
                enabled,
                foulsEnabled,
                cardsEnabled,
                quickRestartDelayTicks,
                opponentPushDistanceMetres,
                arcadeAutoStart);
    }

    /**
     * Copy with fouls enabled or disabled.
     *
     * @param enabled fouls flag
     * @return copy
     */
    public RulesSettings withFouls(boolean enabled) {
        return new RulesSettings(
                preset,
                halfSeconds,
                halftimeSwap,
                stoppageCapSeconds,
                extraTimeEnabled,
                extraTimeHalfSeconds,
                goldenGoalEnabled,
                shootoutEnabled,
                enabled,
                cardsEnabled,
                quickRestartDelayTicks,
                opponentPushDistanceMetres,
                arcadeAutoStart);
    }

    /**
     * Copy with cards enabled or disabled.
     *
     * @param enabled cards flag
     * @return copy
     */
    public RulesSettings withCards(boolean enabled) {
        return new RulesSettings(
                preset,
                halfSeconds,
                halftimeSwap,
                stoppageCapSeconds,
                extraTimeEnabled,
                extraTimeHalfSeconds,
                goldenGoalEnabled,
                shootoutEnabled,
                foulsEnabled,
                enabled,
                quickRestartDelayTicks,
                opponentPushDistanceMetres,
                arcadeAutoStart);
    }

    /**
     * Copy with a different half length.
     *
     * @param seconds half length in seconds
     * @return copy
     */
    public RulesSettings withHalfSeconds(int seconds) {
        return new RulesSettings(
                preset,
                seconds,
                halftimeSwap,
                stoppageCapSeconds,
                extraTimeEnabled,
                extraTimeHalfSeconds,
                goldenGoalEnabled,
                shootoutEnabled,
                foulsEnabled,
                cardsEnabled,
                quickRestartDelayTicks,
                opponentPushDistanceMetres,
                arcadeAutoStart);
    }

    /**
     * Copy with a different stoppage cap.
     *
     * @param seconds cap in seconds
     * @return copy
     */
    public RulesSettings withStoppageCapSeconds(int seconds) {
        return new RulesSettings(
                preset,
                halfSeconds,
                halftimeSwap,
                seconds,
                extraTimeEnabled,
                extraTimeHalfSeconds,
                goldenGoalEnabled,
                shootoutEnabled,
                foulsEnabled,
                cardsEnabled,
                quickRestartDelayTicks,
                opponentPushDistanceMetres,
                arcadeAutoStart);
    }
}
