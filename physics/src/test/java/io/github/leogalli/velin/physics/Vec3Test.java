package io.github.leogalli.velin.physics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class Vec3Test {

    @Test
    void arithmeticAndProductsAreDeterministic() {
        Vec3 a = new Vec3(1.0, 2.0, 3.0);
        Vec3 b = new Vec3(-4.0, 5.0, 0.5);
        assertEquals(new Vec3(-3.0, 7.0, 3.5), a.add(b));
        assertEquals(new Vec3(5.0, -3.0, 2.5), a.subtract(b));
        assertEquals(new Vec3(2.0, 4.0, 6.0), a.scale(2.0));
        assertEquals(new Vec3(-1.0, -2.0, -3.0), a.negate());
        assertEquals(7.5, a.dot(b), 0.0);
        assertEquals(new Vec3(0.0, 0.0, 1.0), new Vec3(1.0, 0.0, 0.0).cross(new Vec3(0.0, 1.0, 0.0)));
        assertEquals(5.0, new Vec3(3.0, 0.0, 4.0).horizontalLength(), 0.0);
        assertEquals(new Vec3(3.0, 0.0, 4.0), new Vec3(3.0, 9.0, 4.0).horizontal());
        assertEquals(new Vec3(3.0, 1.0, 4.0), new Vec3(3.0, 9.0, 4.0).withY(1.0));
    }

    @Test
    void normalizeAndClampHandleZeroAndCaps() {
        assertEquals(Vec3.ZERO, Vec3.ZERO.normalized());
        Vec3 unit = new Vec3(0.0, 3.0, 4.0).normalized();
        assertEquals(0.0, unit.x(), 0.0);
        assertEquals(0.6, unit.y(), 1.0e-15);
        assertEquals(0.8, unit.z(), 1.0e-15);
        assertEquals(new Vec3(0.0, 3.0, 4.0), new Vec3(0.0, 3.0, 4.0).clampLength(10.0));
        Vec3 clamped = new Vec3(0.0, 3.0, 4.0).clampLength(2.5);
        assertEquals(2.5, clamped.length(), 1.0e-12);
        assertThrows(IllegalArgumentException.class, () -> new Vec3(Double.NaN, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> Vec3.UP.clampLength(0.0));
    }
}
