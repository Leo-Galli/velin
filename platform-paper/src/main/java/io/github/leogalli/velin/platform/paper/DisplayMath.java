package io.github.leogalli.velin.platform.paper;

import io.github.leogalli.velin.api.ball.BallSnapshot;

/**
 * Pure geometry for the Paper ball renderer.
 *
 * <p>The interaction helper is a cube of side {@code 0.40 m} centred on the ball.
 * Display scale matches the FIFA ball diameter {@code 0.22 m}. Quaternion signs
 * are flipped when the dot product with the previous orientation is negative so
 * client interpolation takes the short path.
 */
public final class DisplayMath {

    /** Interaction width and height in metres, larger than the ball diameter. */
    public static final float INTERACTION_SIZE = 0.40f;

    /** Display scale that matches the FIFA ball diameter. */
    public static final float DISPLAY_SCALE = 0.22f;

    private DisplayMath() {
    }

    /**
     * Y coordinate of the interaction entity so its box is centred on the ball.
     *
     * @param ballCentreY ball centre height
     * @return interaction feet height
     */
    public static double interactionY(double ballCentreY) {
        return ballCentreY - 0.20;
    }

    /**
     * Copies snapshot orientation into {@code xyzW}.
     *
     * @param snapshot published ball
     * @param xyzW destination of length 4
     */
    public static void orientation(BallSnapshot snapshot, double[] xyzW) {
        xyzW[0] = snapshot.orientationX();
        xyzW[1] = snapshot.orientationY();
        xyzW[2] = snapshot.orientationZ();
        xyzW[3] = snapshot.orientationW();
        normalize(xyzW);
    }

    /**
     * Negates {@code next} when it lies in the opposite hemisphere from {@code previous}.
     *
     * @param previous last sent orientation, length 4
     * @param next candidate orientation, length 4, mutated in place
     */
    public static void shortestPath(double[] previous, double[] next) {
        double dot = previous[0] * next[0]
                + previous[1] * next[1]
                + previous[2] * next[2]
                + previous[3] * next[3];
        if (dot < 0.0) {
            next[0] = -next[0];
            next[1] = -next[1];
            next[2] = -next[2];
            next[3] = -next[3];
        }
    }

    private static void normalize(double[] xyzW) {
        double length = Math.sqrt(
                xyzW[0] * xyzW[0] + xyzW[1] * xyzW[1] + xyzW[2] * xyzW[2] + xyzW[3] * xyzW[3]);
        if (length < 1.0e-12) {
            xyzW[0] = 0.0;
            xyzW[1] = 0.0;
            xyzW[2] = 0.0;
            xyzW[3] = 1.0;
            return;
        }
        xyzW[0] /= length;
        xyzW[1] /= length;
        xyzW[2] /= length;
        xyzW[3] /= length;
    }
}
