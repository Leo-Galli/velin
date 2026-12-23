package io.github.leogalli.velin.platform.legacy.render;

/**
 * Placement offsets that put a small armor-stand helmet and a size-1 slime on
 * the FIFA ball centre.
 *
 * <p>A small armor stand is {@code 0.9875 m} tall. The helmet sits near the
 * top of that model, so the stand feet are placed {@code 0.70 m} below the
 * ball centre. A size-1 slime is {@code 0.52 m} on each edge; its feet sit
 * half that height below the ball centre.
 */
public final class LegacyBallGeometry {

    /** Stand feet Y relative to the ball centre. */
    public static final double STAND_FEET_OFFSET = -0.70;

    /** Slime feet Y relative to the ball centre. */
    public static final double SLIME_FEET_OFFSET = -0.26;

    /** Protocol slime size that maps to the smallest slime. */
    public static final int SLIME_SIZE = 1;

    private LegacyBallGeometry() {
    }

    /**
     * Armor-stand feet Y for a ball whose centre is {@code ballCentreY}.
     *
     * @param ballCentreY ball centre height
     * @return stand feet height
     */
    public static double standFeetY(double ballCentreY) {
        return ballCentreY + STAND_FEET_OFFSET;
    }

    /**
     * Slime feet Y for a ball whose centre is {@code ballCentreY}.
     *
     * @param ballCentreY ball centre height
     * @return slime feet height
     */
    public static double slimeFeetY(double ballCentreY) {
        return ballCentreY + SLIME_FEET_OFFSET;
    }
}
