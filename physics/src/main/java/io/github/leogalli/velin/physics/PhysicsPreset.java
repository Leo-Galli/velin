package io.github.leogalli.velin.physics;

/**
 * Integrator and collision presets.
 *
 * <p>Arcade is allowed to feel quicker through control impulses and magnetism.
 * The integrator uses the same equations with the constant table of the preset.
 */
public enum PhysicsPreset {
    /** FIFA-like drag, Magnus scale, wall bounce, and six sub-steps per tick. */
    REALISTIC(
            PhysicsConstants.DEFAULT_SUB_STEPS,
            PhysicsConstants.DRAG_COEFFICIENT,
            PhysicsConstants.MAGNUS_SCALE,
            PhysicsConstants.AIR_SPIN_DECAY,
            PhysicsConstants.MAX_LINEAR_SPEED,
            PhysicsConstants.MAX_ANGULAR_SPEED,
            PhysicsConstants.WALL_RESTITUTION,
            PhysicsConstants.NET_VELOCITY_RETENTION,
            new MagnetismConstants(
                    PhysicsConstants.CLOSE_CONTROL_ACCEL, PhysicsConstants.SPRINT_DRIBBLE_ACCEL)),
    /** Faster arcade flight with reduced drag, Magnus, and four sub-steps. */
    FAST_ARCADE(
            PhysicsConstants.ARCADE_SUB_STEPS,
            PhysicsConstants.DRAG_COEFFICIENT_ARCADE,
            PhysicsConstants.MAGNUS_SCALE_ARCADE,
            PhysicsConstants.AIR_SPIN_DECAY_ARCADE,
            PhysicsConstants.MAX_LINEAR_SPEED_ARCADE,
            PhysicsConstants.MAX_ANGULAR_SPEED_ARCADE,
            PhysicsConstants.WALL_RESTITUTION_ARCADE,
            PhysicsConstants.NET_VELOCITY_RETENTION_ARCADE,
            arcadeMagnetism());

    private final int subSteps;
    private final double dragCoefficient;
    private final double magnusScale;
    private final double airSpinDecay;
    private final double maxLinearSpeed;
    private final double maxAngularSpeed;
    private final double wallRestitution;
    private final double netVelocityRetention;
    private final MagnetismConstants magnetism;

    PhysicsPreset(
            int subSteps,
            double dragCoefficient,
            double magnusScale,
            double airSpinDecay,
            double maxLinearSpeed,
            double maxAngularSpeed,
            double wallRestitution,
            double netVelocityRetention,
            MagnetismConstants magnetism) {
        this.subSteps = subSteps;
        this.dragCoefficient = dragCoefficient;
        this.magnusScale = magnusScale;
        this.airSpinDecay = airSpinDecay;
        this.maxLinearSpeed = maxLinearSpeed;
        this.maxAngularSpeed = maxAngularSpeed;
        this.wallRestitution = wallRestitution;
        this.netVelocityRetention = netVelocityRetention;
        this.magnetism = magnetism;
    }

    /**
     * Returns the sub-step count per tick.
     *
     * @return sub-steps per 50 ms tick
     */
    public int subSteps() {
        return subSteps;
    }

    /**
     * Returns the quadratic drag coefficient.
     *
     * @return quadratic drag coefficient
     */
    public double dragCoefficient() {
        return dragCoefficient;
    }

    /**
     * Returns the Magnus scale.
     *
     * @return Magnus scale {@code Cm}
     */
    public double magnusScale() {
        return magnusScale;
    }

    /**
     * Returns the air spin-decay rate.
     *
     * @return air spin-decay rate in s^-1
     */
    public double airSpinDecay() {
        return airSpinDecay;
    }

    /**
     * Returns the linear speed cap.
     *
     * @return linear speed cap in m/s
     */
    public double maxLinearSpeed() {
        return maxLinearSpeed;
    }

    /**
     * Returns the angular speed cap.
     *
     * @return angular speed cap in rad/s
     */
    public double maxAngularSpeed() {
        return maxAngularSpeed;
    }

    /**
     * Returns the wall bounce restitution.
     *
     * @return wall bounce restitution
     */
    public double wallRestitution() {
        return wallRestitution;
    }

    /**
     * Returns the net velocity retention.
     *
     * @return per-sub-step velocity retention inside the net
     */
    public double netVelocityRetention() {
        return netVelocityRetention;
    }

    /**
     * Returns the dribble-magnetism caps.
     *
     * @return dribble-magnetism caps for this preset
     */
    public MagnetismConstants magnetism() {
        return magnetism;
    }

    /**
     * Integrator settings that apply this preset with ground contact enabled.
     *
     * @return settings
     */
    public IntegratorSettings integratorSettings() {
        return new IntegratorSettings(
                subSteps,
                PhysicsConstants.GRAVITY,
                PhysicsConstants.AIR_DENSITY,
                dragCoefficient,
                airSpinDecay,
                maxLinearSpeed,
                maxAngularSpeed,
                true,
                magnusScale,
                wallRestitution,
                netVelocityRetention);
    }

    private static MagnetismConstants arcadeMagnetism() {
        double scale = PhysicsConstants.MAX_LINEAR_SPEED_ARCADE / PhysicsConstants.MAX_LINEAR_SPEED;
        return new MagnetismConstants(
                PhysicsConstants.CLOSE_CONTROL_ACCEL * scale, PhysicsConstants.SPRINT_DRIBBLE_ACCEL * scale);
    }
}
