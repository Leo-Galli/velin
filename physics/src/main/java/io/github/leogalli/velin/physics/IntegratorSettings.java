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
 * @param magnusScale Magnus scale {@code Cm}
 * @param wallRestitution wall bounce restitution
 * @param netVelocityRetention per-sub-step velocity retention inside the net
 */
public record IntegratorSettings(
        int subSteps,
        double gravity,
        double airDensity,
        double dragCoefficient,
        double airSpinDecay,
        double maxLinearSpeed,
        double maxAngularSpeed,
        boolean groundEnabled,
        double magnusScale,
        double wallRestitution,
        double netVelocityRetention) {

    /**
     * Validates the sub-step range and finite physical constants.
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
        if (!Double.isFinite(magnusScale) || magnusScale < 0.0) {
            throw new IllegalArgumentException("magnusScale must be finite and non-negative");
        }
        if (!Double.isFinite(wallRestitution) || wallRestitution < 0.0 || wallRestitution > 1.0) {
            throw new IllegalArgumentException("wallRestitution must be in [0, 1]");
        }
        if (!Double.isFinite(netVelocityRetention)
                || netVelocityRetention <= 0.0
                || netVelocityRetention > 1.0) {
            throw new IllegalArgumentException("netVelocityRetention must be in (0, 1]");
        }
    }

    /**
     * Compatibility constructor that applies Realistic Magnus, wall, and net values.
     *
     * @param subSteps sub-steps per tick
     * @param gravity gravity magnitude
     * @param airDensity air density
     * @param dragCoefficient drag coefficient
     * @param airSpinDecay spin-decay rate
     * @param maxLinearSpeed linear speed cap
     * @param maxAngularSpeed angular speed cap
     * @param groundEnabled ground-contact flag
     */
    public IntegratorSettings(
            int subSteps,
            double gravity,
            double airDensity,
            double dragCoefficient,
            double airSpinDecay,
            double maxLinearSpeed,
            double maxAngularSpeed,
            boolean groundEnabled) {
        this(
                subSteps,
                gravity,
                airDensity,
                dragCoefficient,
                airSpinDecay,
                maxLinearSpeed,
                maxAngularSpeed,
                groundEnabled,
                PhysicsConstants.MAGNUS_SCALE,
                PhysicsConstants.WALL_RESTITUTION,
                PhysicsConstants.NET_VELOCITY_RETENTION);
    }

    /**
     * Realistic default: six sub-steps, standard drag, Magnus, gravity, and ground contact.
     *
     * @return default settings
     */
    public static IntegratorSettings realistic() {
        return PhysicsPreset.REALISTIC.integratorSettings();
    }

    /**
     * Fast Arcade default: four sub-steps with the arcade constant table.
     *
     * @return arcade settings
     */
    public static IntegratorSettings fastArcade() {
        return PhysicsPreset.FAST_ARCADE.integratorSettings();
    }

    /**
     * Vacuum free-flight settings used to isolate gravity from drag, Magnus, and ground.
     *
     * @param subSteps sub-step count
     * @return settings with zero drag, zero Magnus, zero spin decay, and no ground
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
                false,
                0.0,
                PhysicsConstants.WALL_RESTITUTION,
                PhysicsConstants.NET_VELOCITY_RETENTION);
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
