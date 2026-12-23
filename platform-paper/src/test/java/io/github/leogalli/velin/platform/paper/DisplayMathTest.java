package io.github.leogalli.velin.platform.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.leogalli.velin.api.ball.BallSnapshot;
import io.github.leogalli.velin.api.ball.SurfaceType;
import io.github.leogalli.velin.api.geom.Vector3;
import org.junit.jupiter.api.Test;

class DisplayMathTest {

    @Test
    void interactionBoxIsCentredOnTheBall() {
        assertEquals(1.80, DisplayMath.interactionY(2.00), 1.0e-12);
        assertEquals(0.22f, DisplayMath.DISPLAY_SCALE, 1.0e-6f);
        assertEquals(0.40f, DisplayMath.INTERACTION_SIZE, 0.0f);
    }

    @Test
    void shortestPathFlipsOppositeHemisphere() {
        double[] previous = {0.0, 0.0, 0.0, 1.0};
        double[] next = {0.0, 0.0, 0.0, -1.0};
        DisplayMath.shortestPath(previous, next);
        assertEquals(1.0, next[3], 0.0);
        double[] same = {0.0, 0.0, 0.0, 1.0};
        DisplayMath.shortestPath(previous, same);
        assertEquals(1.0, same[3], 0.0);
    }

    @Test
    void orientationNormalizesSnapshotQuaternion() {
        BallSnapshot snapshot = new BallSnapshot(
                Vector3.ZERO,
                Vector3.ZERO,
                Vector3.ZERO,
                0.0,
                0.0,
                0.0,
                2.0,
                SurfaceType.GRASS,
                true);
        double[] xyzW = new double[4];
        DisplayMath.orientation(snapshot, xyzW);
        assertEquals(1.0, xyzW[3], 1.0e-12);
        assertTrue(Math.abs(xyzW[0]) < 1.0e-12);
    }
}
