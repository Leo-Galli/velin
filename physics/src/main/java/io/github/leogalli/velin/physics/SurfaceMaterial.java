package io.github.leogalli.velin.physics;

/**
 * Playing-surface constants for sliding, rolling, bounce, and spin grip.
 *
 * <p>Each enum constant is one row of the physics surface table. Friction
 * coefficients are dimensionless. Restitution is the normal bounce factor.
 */
public enum SurfaceMaterial {
    /** Natural grass. */
    GRASS(0.35, 0.08, 0.60, 0.70),
    /** Artificial turf. */
    TURF(0.30, 0.06, 0.62, 0.75),
    /** Ice. */
    ICE(0.05, 0.015, 0.72, 0.15),
    /** Mud. */
    MUD(0.55, 0.18, 0.35, 0.80),
    /** Wet grass or turf. */
    WET(0.22, 0.05, 0.55, 0.40),
    /** Concrete or hard court. */
    CONCRETE(0.45, 0.10, 0.68, 0.65);

    private final double slidingMu;
    private final double rollingMu;
    private final double restitution;
    private final double spinGrip;

    SurfaceMaterial(double slidingMu, double rollingMu, double restitution, double spinGrip) {
        this.slidingMu = slidingMu;
        this.rollingMu = rollingMu;
        this.restitution = restitution;
        this.spinGrip = spinGrip;
    }

    /**
     * Sliding friction coefficient.
     *
     * @return {@code mu_slide}
     */
    public double slidingMu() {
        return slidingMu;
    }

    /**
     * Rolling resistance coefficient.
     *
     * @return {@code mu_roll}
     */
    public double rollingMu() {
        return rollingMu;
    }

    /**
     * Ground bounce restitution.
     *
     * @return {@code e}
     */
    public double restitution() {
        return restitution;
    }

    /**
     * Grounded spin-grip fraction in {@code [0, 1]}.
     *
     * @return spin grip
     */
    public double spinGrip() {
        return spinGrip;
    }
}
