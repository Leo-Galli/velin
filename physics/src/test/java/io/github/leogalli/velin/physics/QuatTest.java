package io.github.leogalli.velin.physics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class QuatTest {

    @Test
    void identityLeavesVectorsUnchanged() {
        Vec3 vector = new Vec3(0.2, -1.5, 4.0);
        Vec3 rotated = Quat.IDENTITY.rotate(vector);
        assertEquals(vector.x(), rotated.x(), 1.0e-15);
        assertEquals(vector.y(), rotated.y(), 1.0e-15);
        assertEquals(vector.z(), rotated.z(), 1.0e-15);
        assertEquals(1.0, Quat.IDENTITY.multiply(Quat.IDENTITY).w(), 0.0);
        assertThrows(IllegalArgumentException.class, () -> new Quat(0.0, Double.POSITIVE_INFINITY, 0.0, 1.0));
    }

    @Test
    void integrateRollsAroundWorldUpByNinetyDegrees() {
        Quat rolled = Quat.IDENTITY.integrate(new Vec3(0.0, Math.PI / 2.0, 0.0), 1.0);
        Vec3 rotated = rolled.rotate(new Vec3(1.0, 0.0, 0.0));
        assertEquals(0.0, rotated.x(), 1.0e-12);
        assertEquals(0.0, rotated.y(), 1.0e-12);
        assertEquals(-1.0, rotated.z(), 1.0e-12);
        assertEquals(1.0, rolled.length(), 1.0e-12);
    }

    @Test
    void degenerateNormalizeReturnsIdentity() {
        assertEquals(Quat.IDENTITY, new Quat(0.0, 0.0, 0.0, 0.0).normalized());
        Quat still = Quat.IDENTITY.integrate(Vec3.ZERO, 0.05);
        assertEquals(Quat.IDENTITY, still);
    }
}
