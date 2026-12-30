package io.github.leogalli.velin.core.control;

import io.github.leogalli.velin.api.event.TackleType;
import io.github.leogalli.velin.physics.Vec3;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * Per-player control state: charge, shot mode, cooldowns, dive, hold, and stamina.
 */
public final class PlayerControlState {

    private final UUID playerId;
    private final TackleMath.Cooldown tackleCooldown = new TackleMath.Cooldown();
    private ShotMode shotMode = ShotMode.DRIVEN;
    private int chargeStartTick = -1;
    private int bounceTick = -1;
    private int diveStartTick = -1;
    private int diveReadyTick = 0;
    private boolean diveActive;
    private Vec3 diveDirection = Vec3.ZERO;
    private int holdTicksRemaining;
    private boolean holdingBall = false;
    private int magnetSuppressedUntil = -1;
    private double stamina = 1.0;

    /**
     * Creates state for a player.
     *
     * @param playerId player identity
     */
    public PlayerControlState(UUID playerId) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
    }

    /**
     * Owner identity.
     *
     * @return player id
     */
    public UUID playerId() {
        return playerId;
    }

    /**
     * Current shot mode.
     *
     * @return mode
     */
    public ShotMode shotMode() {
        return shotMode;
    }

    /**
     * Cycles the shot mode.
     *
     * @return new mode
     */
    public ShotMode cycleShotMode() {
        shotMode = shotMode.next();
        return shotMode;
    }

    /**
     * Starts charging a kick.
     *
     * @param tick current tick
     */
    public void startCharge(int tick) {
        if (chargeStartTick < 0) {
            chargeStartTick = tick;
        }
    }

    /**
     * Returns whether a charge is active.
     *
     * @return {@code true} while charging
     */
    public boolean charging() {
        return chargeStartTick >= 0;
    }

    /**
     * Charge fraction for the current tick.
     *
     * @param tick current tick
     * @return charge in {@code [0, 1]}
     */
    public double chargeFraction(int tick) {
        if (chargeStartTick < 0) {
            return 0.0;
        }
        return KickMath.chargeFraction((tick - chargeStartTick) * 0.05);
    }

    /**
     * Ends the charge and returns the held time in seconds.
     *
     * @param tick current tick
     * @return held seconds, or empty when not charging
     */
    public OptionalDouble releaseCharge(int tick) {
        if (chargeStartTick < 0) {
            return OptionalDouble.empty();
        }
        double held = Math.max(0.0, (tick - chargeStartTick) * 0.05);
        chargeStartTick = -1;
        return OptionalDouble.of(held);
    }

    /**
     * Cancels an active charge without a kick.
     */
    public void cancelCharge() {
        chargeStartTick = -1;
    }

    /**
     * Records the tick of the last ground bounce.
     *
     * @param tick bounce tick
     */
    public void recordBounce(int tick) {
        bounceTick = tick;
    }

    /**
     * Seconds since the last bounce, or a large value when no bounce is known.
     *
     * @param tick current tick
     * @return seconds since bounce
     */
    public double secondsSinceBounce(int tick) {
        if (bounceTick < 0) {
            return Double.POSITIVE_INFINITY;
        }
        return Math.max(0.0, (tick - bounceTick) * 0.05);
    }

    /**
     * Tackle cooldown and recovery tracker.
     *
     * @return tracker
     */
    public TackleMath.Cooldown tackleCooldown() {
        return tackleCooldown;
    }

    /**
     * Records a tackle attempt, including failed attempts.
     *
     * @param tick current tick
     * @param type tackle type
     */
    public void recordTackle(int tick, TackleType type) {
        tackleCooldown.record(tick, type);
        if (type == TackleType.SLIDING) {
            spendStamina(ControlTuning.STAMINA_SLIDE_COST);
        }
    }

    /**
     * Returns whether the player may kick this tick.
     *
     * @param tick current tick
     * @return {@code false} during sliding recovery
     */
    public boolean canKick(int tick) {
        return !tackleCooldown.inRecovery(tick);
    }

    /**
     * Returns whether a dive is off cooldown.
     *
     * @param tick current tick
     * @return {@code true} when ready
     */
    public boolean canDive(int tick) {
        return !diveActive && tick >= diveReadyTick;
    }

    /**
     * Starts a dive.
     *
     * @param tick current tick
     * @param direction horizontal dive direction
     */
    public void startDive(int tick, Vec3 direction) {
        diveActive = true;
        diveStartTick = tick;
        diveDirection = direction == null ? Vec3.ZERO : direction.horizontal().normalized();
        diveReadyTick = tick + GoalkeeperMath.diveCooldownTicks();
        spendStamina(ControlTuning.STAMINA_DIVE_COST);
    }

    /**
     * Returns whether a dive is active at {@code tick}.
     *
     * @param tick current tick
     * @return {@code true} while diving
     */
    public boolean diving(int tick) {
        if (!diveActive) {
            return false;
        }
        if (tick - diveStartTick > GoalkeeperMath.diveDurationTicks()) {
            diveActive = false;
            return false;
        }
        return true;
    }

    /**
     * Dive direction.
     *
     * @return horizontal unit vector
     */
    public Vec3 diveDirection() {
        return diveDirection;
    }

    /**
     * Starts holding the ball.
     *
     * @param ticks hold limit in ticks
     */
    public void startHold(int ticks) {
        holdTicksRemaining = ticks;
        holdingBall = true;
    }

    /**
     * Returns whether the player holds the ball.
     *
     * @return {@code true} while holding
     */
    public boolean holdingBall() {
        return holdingBall;
    }

    /**
     * Remaining hold ticks.
     *
     * @return ticks remaining
     */
    public int holdTicksRemaining() {
        return holdTicksRemaining;
    }

    /**
     * Advances the hold countdown by one tick.
     *
     * @return remaining ticks; zero means the hold expired
     */
    public int tickHold() {
        if (!holdingBall) {
            return 0;
        }
        if (holdTicksRemaining > 0) {
            holdTicksRemaining--;
        }
        if (holdTicksRemaining <= 0) {
            holdingBall = false;
        }
        return holdTicksRemaining;
    }

    /**
     * Releases the ball from the hands.
     */
    public void releaseHold() {
        holdTicksRemaining = 0;
        holdingBall = false;
    }

    /**
     * Suppresses magnetism for a heavy touch.
     *
     * @param tick current tick
     * @param seconds suppression time
     */
    public void suppressMagnetism(int tick, double seconds) {
        magnetSuppressedUntil = tick + (int) Math.ceil(seconds / 0.05);
    }

    /**
     * Returns whether magnetism is suppressed.
     *
     * @param tick current tick
     * @return {@code true} while suppressed
     */
    public boolean magnetSuppressed(int tick) {
        return tick < magnetSuppressedUntil;
    }

    /**
     * Stamina fraction.
     *
     * @return stamina in {@code [0, 1]}
     */
    public double stamina() {
        return stamina;
    }

    /**
     * Spends stamina.
     *
     * @param amount amount to remove
     */
    public void spendStamina(double amount) {
        stamina = Math.max(0.0, stamina - amount);
    }

    /**
     * Regenerates stamina.
     *
     * @param amount amount to add
     */
    public void regenerateStamina(double amount) {
        stamina = Math.min(1.0, stamina + amount);
    }

    /**
     * Returns whether stamina is below the sprint-magnetism threshold.
     *
     * @return {@code true} when low
     */
    public boolean lowStamina() {
        return stamina < ControlTuning.LOW_STAMINA_FRACTION;
    }

    /**
     * Clears transient action state while keeping the selected shot mode.
     */
    public void resetTransient() {
        chargeStartTick = -1;
        diveActive = false;
        diveDirection = Vec3.ZERO;
        holdingBall = false;
        holdTicksRemaining = 0;
    }

    /**
     * Remaining hold countdown, if holding.
     *
     * @return ticks, or empty when not holding
     */
    public OptionalInt holdCountdown() {
        if (!holdingBall) {
            return OptionalInt.empty();
        }
        return OptionalInt.of(holdTicksRemaining);
    }
}
