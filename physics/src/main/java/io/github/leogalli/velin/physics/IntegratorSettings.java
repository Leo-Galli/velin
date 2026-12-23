package io.github.leogalli.velin.physics;

/**
 * Tunable integrator constants for one simulation.
 *
 * @param subSteps sub-steps per 50 ms tick, from 4 to 8 inclusive
 * @param gravity downward gravity magnitude
 * @param airDensity air density in kg/m^3
 * @param dragCoefficient quadratic drag coefficient
 * @param airSpinDecay air spin-decay rate in s^-1
 * @param maxLinearSpeed linear speed cap in m/s
 * @param maxAngularSpeed angular speed cap in rad/s
 * @param groundEnabled {@code true} when the pitch plane collides with the ball
 */
public record IntegratorSettings(
        int subSteps,
        double gravity,
        double airDensity,
        double dragCoefficient,
        double airSpinDecay,
        double maxLinearSpeed,
        double maxAngularSpeed,
        boolean groundEnabled) {

    /**
     * Validates the sub-step range and finite positive physical constants.
     */
    public IntegratorSettings {
        if (subSteps < PhysicsConstants.MIN_SUB_STEPS || subSteps > PhysicsConstants.MAX_SUB_STEPS) {
            throw new IllegalArgumentException("subSteps must be between 4 and 8");
        }
        requirePositive(gravity, "gravity");
        requirePositive(airDensity, "airDensity");
        if (!Double.isFinite(dragCoefficient) || dragCoefficient < 0.0) {
            throw new IllegalArgumentException("dragCoefficient must be finite and non-negative");
        }
        if (!Double.isFinite(airSpinDecay) || airSpinDecay < 0.0) {
            throw new IllegalArgumentException("airSpinDecay must be finite and non-negative");
        }
        requirePositive(maxLinearSpeed, "maxLinearSpeed");
        requirePositive(maxAngularSpeed, "maxAngularSpeed");
    }

    /**
     * Realistic default: six sub-steps, standard drag, gravity, and ground contact.
     *
     * @return default settings
     */
    public static IntegratorSettings realistic() {
        return new IntegratorSettings(
                PhysicsConstants.DEFAULT_SUB_STEPS,
                PhysicsConstants.GRAVITY,
                PhysicsConstants.AIR_DENSITY,
                PhysicsConstants.DRAG_COEFFICIENT,
                PhysicsConstants.AIR_SPIN_DECAY,
                PhysicsConstants.MAX_LINEAR_SPEED,
                PhysicsConstants.MAX_ANGULAR_SPEED,
                true);
    }

    /**
     * Vacuum free-flight settings used to isolate gravity from drag and ground.
     *
     * @param subSteps sub-step count
     * @return settings with zero drag, zero spin decay, and no ground
     */
    public static IntegratorSettings vacuum(int subSteps) {
        return new IntegratorSettings(
                subSteps,
                PhysicsConstants.GRAVITY,
                PhysicsConstants.AIR_DENSITY,
                0.0,
                0.0,
                PhysicsConstants.MAX_LINEAR_SPEED,
                PhysicsConstants.MAX_ANGULAR_SPEED,
                false);
    }

    /**
     * Duration of one sub-step in seconds.
     *
     * @return {@code 0.05 / subSteps}
     */
    public double subStepSeconds() {
        return PhysicsConstants.TICK_SECONDS / subSteps;
    }

    private static void requirePositive(double value, String name) {
        if (!Double.isFinite(value) || value <= 0.0) {
            throw new IllegalArgumentException(name + " must be positive and finite");
        }
    }
}
