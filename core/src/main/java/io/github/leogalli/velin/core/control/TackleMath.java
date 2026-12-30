package io.github.leogalli.velin.core.control;

import io.github.leogalli.velin.api.event.TackleType;
import io.github.leogalli.velin.physics.Vec3;

/**
 * Tackle ranges, cooldowns, recovery, knock speed, and foul geometry.
 */
public final class TackleMath {

    private TackleMath() {
    }

    /**
     * Tackle range in metres.
     *
     * @param type standing or sliding
     * @return range in metres
     */
    public static double range(TackleType type) {
        return type == TackleType.SLIDING
                ? ControlTuning.SLIDING_TACKLE_RANGE_M
                : ControlTuning.STANDING_TACKLE_RANGE_M;
    }

    /**
     * Cooldown in ticks.
     *
     * @param type standing or sliding
     * @return cooldown in ticks
     */
    public static int cooldownTicks(TackleType type) {
        double seconds = type == TackleType.SLIDING
                ? ControlTuning.SLIDING_TACKLE_COOLDOWN_SECONDS
                : ControlTuning.STANDING_TACKLE_COOLDOWN_SECONDS;
        return (int) Math.round(seconds / 0.05);
    }

    /**
     * Recovery window in ticks during which a sliding tackler cannot kick.
     *
     * @param type standing or sliding
     * @return recovery ticks
     */
    public static int recoveryTicks(TackleType type) {
        return type == TackleType.SLIDING
                ? (int) Math.round(ControlTuning.SLIDING_RECOVERY_SECONDS / 0.05)
                : 0;
    }

    /**
     * Knock speed applied to a won ball, in m/s.
     *
     * @param type standing or sliding
     * @return knock speed
     */
    public static double knockSpeed(TackleType type) {
        return type == TackleType.SLIDING
                ? ControlTuning.SLIDING_TACKLE_KNOCK
                : ControlTuning.STANDING_TACKLE_KNOCK;
    }

    /**
     * Knock velocity along the tackler's horizontal look.
     *
     * @param type standing or sliding
     * @param look tackler look vector
     * @return velocity in m/s
     */
    public static Vec3 knockVelocity(TackleType type, Vec3 look) {
        Vec3 horizontal = look == null ? Vec3.ZERO : look.horizontal().normalized();
        if (horizontal.lengthSquared() < 0.5) {
            horizontal = new Vec3(0.0, 0.0, 1.0);
        }
        return horizontal.scale(knockSpeed(type));
    }

    /**
     * Returns whether a standing tackle can win the ball: the tackler is closer
     * to the ball than the dribbler and faces the ball.
     *
     * @param tacklerFeet tackler foot position
     * @param look tackler look vector
     * @param ballCentre ball centre
     * @param dribblerFeet dribbler foot position, or {@code null} when uncontested
     * @return {@code true} when the tackle can take the ball
     */
    public static boolean standingEligible(Vec3 tacklerFeet, Vec3 look, Vec3 ballCentre, Vec3 dribblerFeet) {
        double tacklerDistance = tacklerFeet.subtract(ballCentre).length();
        if (tacklerDistance > ControlTuning.STANDING_TACKLE_RANGE_M) {
            return false;
        }
        if (dribblerFeet != null && dribblerFeet.subtract(ballCentre).length() < tacklerDistance) {
            return false;
        }
        return KickMath.angleDegrees(look, ballCentre.subtract(tacklerFeet)) <= ControlTuning.TACKLE_FACING_DEGREES;
    }

    /**
     * Returns whether a sliding tackle can reach the ball.
     *
     * @param tacklerFeet tackler foot position
     * @param ballCentre ball centre
     * @return {@code true} when within sliding range
     */
    public static boolean slidingEligible(Vec3 tacklerFeet, Vec3 ballCentre) {
        return tacklerFeet.subtract(ballCentre).length() <= ControlTuning.SLIDING_TACKLE_RANGE_M;
    }

    /**
     * Official Rules foul test: a challenge from behind with closing angle greater
     * than {@code 120} degrees is a foul.
     *
     * @param closingAngleDegrees angle between tackler approach and opponent facing
     * @return {@code true} when the challenge is from behind
     */
    public static boolean foulFromBehind(double closingAngleDegrees) {
        return closingAngleDegrees > ControlTuning.FOUL_FROM_BEHIND_DEGREES;
    }

    /**
     * Official Rules foul test: contacting the opponent capsule before the ball is a foul.
     *
     * @param opponentContactedFirst {@code true} when the opponent capsule was touched before the ball
     * @return {@code true} when it is a foul
     */
    public static boolean foulContact(boolean opponentContactedFirst) {
        return opponentContactedFirst;
    }

    /**
     * Per-player tackle cooldown and recovery window.
     */
    public static final class Cooldown {

        private int lastTackleTick = Integer.MIN_VALUE / 4;
        private int recoveryUntilTick = Integer.MIN_VALUE / 4;

        /**
         * Returns whether a tackle is off cooldown.
         *
         * @param tick current tick
         * @return {@code true} when a tackle may start
         */
        public boolean ready(int tick) {
            return tick - lastTackleTick >= (int) Math.round(ControlTuning.STANDING_TACKLE_COOLDOWN_SECONDS / 0.05);
        }

        /**
         * Returns whether a tackle of {@code type} is off cooldown.
         *
         * @param tick current tick
         * @param type standing or sliding
         * @return {@code true} when ready
         */
        public boolean ready(int tick, TackleType type) {
            return tick - lastTackleTick >= cooldownTicks(type);
        }

        /**
         * Records a tackle attempt, even a failed one.
         *
         * @param tick current tick
         * @param type standing or sliding
         */
        public void record(int tick, TackleType type) {
            lastTackleTick = tick;
            int recovery = recoveryTicks(type);
            if (recovery > 0) {
                recoveryUntilTick = tick + recovery;
            }
        }

        /**
         * Returns whether the player is in the sliding recovery window.
         *
         * @param tick current tick
         * @return {@code true} while recovering
         */
        public boolean inRecovery(int tick) {
            return tick < recoveryUntilTick;
        }

        /**
         * Last tackle tick.
         *
         * @return tick
         */
        public int lastTackleTick() {
            return lastTackleTick;
        }
    }
}
