package io.github.leogalli.velin.core.rules;

import io.github.leogalli.velin.api.match.MatchPeriod;
import java.util.Locale;
import java.util.Objects;

/**
 * Match clock with regulation halves, stoppage accumulation, extra time, and
 * tie-break periods.
 */
public final class MatchClock {

    private final RulesSettings settings;
    private MatchPeriod period = MatchPeriod.FIRST_HALF;
    private int elapsedSeconds;
    private int stoppageSeconds;

    /**
     * Creates a clock starting in the first half.
     *
     * @param settings rules settings
     */
    public MatchClock(RulesSettings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    /**
     * Current period.
     *
     * @return period
     */
    public MatchPeriod period() {
        return period;
    }

    /**
     * Elapsed seconds in the current period excluding stoppage.
     *
     * @return elapsed seconds
     */
    public int elapsedSeconds() {
        return elapsedSeconds;
    }

    /**
     * Accumulated stoppage seconds for the current half.
     *
     * @return stoppage seconds
     */
    public int stoppageSeconds() {
        return stoppageSeconds;
    }

    /**
     * Configured length of the current period in seconds.
     *
     * @return period length, or {@code 0} for non-timed periods
     */
    public int periodLengthSeconds() {
        return switch (period) {
            case FIRST_HALF, SECOND_HALF -> settings.halfSeconds();
            case EXTRA_TIME_FIRST, EXTRA_TIME_SECOND, GOLDEN_GOAL -> settings.extraTimeHalfSeconds();
            case NONE, SHOOTOUT -> 0;
        };
    }

    /**
     * Advances the clock by one second of live play.
     */
    public void tickInPlay() {
        if (periodLengthSeconds() > 0) {
            elapsedSeconds++;
        }
    }

    /**
     * Records one second of restart or celebration delay as stoppage time,
     * capped by the arena configuration.
     */
    public void addStoppageDelay() {
        if (periodLengthSeconds() <= 0) {
            return;
        }
        if (stoppageSeconds < settings.stoppageCapSeconds()) {
            stoppageSeconds++;
        }
    }

    /**
     * Reports whether the current timed period has expired including stoppage.
     *
     * @return {@code true} when expired
     */
    public boolean isPeriodExpired() {
        int length = periodLengthSeconds();
        return length > 0 && elapsedSeconds >= length + stoppageSeconds;
    }

    /**
     * Starts the second half with a fresh clock and stoppage tally.
     */
    public void startSecondHalf() {
        reset(MatchPeriod.SECOND_HALF);
    }

    /**
     * Starts the first extra-time period.
     */
    public void startExtraTime() {
        reset(MatchPeriod.EXTRA_TIME_FIRST);
    }

    /**
     * Starts the second extra-time period.
     */
    public void startExtraTimeSecondHalf() {
        reset(MatchPeriod.EXTRA_TIME_SECOND);
    }

    /**
     * Starts the golden-goal period.
     */
    public void startGoldenGoal() {
        reset(MatchPeriod.GOLDEN_GOAL);
    }

    /**
     * Starts the penalty shootout.
     */
    public void startShootout() {
        reset(MatchPeriod.SHOOTOUT);
    }

    /**
     * Period label used by the HUD.
     *
     * @return short period label
     */
    public String label() {
        return switch (period) {
            case FIRST_HALF -> "1H";
            case SECOND_HALF -> "2H";
            case EXTRA_TIME_FIRST -> "ET1";
            case EXTRA_TIME_SECOND -> "ET2";
            case GOLDEN_GOAL -> "GOLDEN";
            case SHOOTOUT -> " pens";
            case NONE -> "";
        };
    }

    /**
     * Clock text in {@code MM:SS} format.
     *
     * @return formatted clock
     */
    public String display() {
        int minutes = elapsedSeconds / 60;
        int seconds = elapsedSeconds % 60;
        return String.format(Locale.ROOT, "%02d:%02d", minutes, seconds);
    }

    private void reset(MatchPeriod next) {
        this.period = next;
        this.elapsedSeconds = 0;
        this.stoppageSeconds = 0;
    }
}
