package io.github.leogalli.velin.physics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class SurfaceMaterialTest {

    @ParameterizedTest
    @CsvSource({
        "GRASS, 0.35, 0.08, 0.60, 0.70",
        "TURF, 0.30, 0.06, 0.62, 0.75",
        "ICE, 0.05, 0.015, 0.72, 0.15",
        "MUD, 0.55, 0.18, 0.35, 0.80",
        "WET, 0.22, 0.05, 0.55, 0.40",
        "CONCRETE, 0.45, 0.10, 0.68, 0.65"
    })
    void tableMatchesThePhysicsSpec(
            SurfaceMaterial surface, double sliding, double rolling, double restitution, double grip) {
        assertEquals(sliding, surface.slidingMu(), 0.0);
        assertEquals(rolling, surface.rollingMu(), 0.0);
        assertEquals(restitution, surface.restitution(), 0.0);
        assertEquals(grip, surface.spinGrip(), 0.0);
    }

    @ParameterizedTest
    @EnumSource(SurfaceMaterial.class)
    void everySurfaceHasPositiveFiniteConstants(SurfaceMaterial surface) {
        assertTrue(surface.slidingMu() > 0.0);
        assertTrue(surface.rollingMu() > 0.0);
        assertTrue(surface.restitution() > 0.0);
        assertTrue(surface.spinGrip() > 0.0);
        assertTrue(surface.slidingMu() > surface.rollingMu());
    }

    @Test
    void iceIsSlickerAndBouncierThanMud() {
        assertTrue(SurfaceMaterial.ICE.slidingMu() < SurfaceMaterial.MUD.slidingMu());
        assertTrue(SurfaceMaterial.ICE.restitution() > SurfaceMaterial.MUD.restitution());
        assertTrue(SurfaceMaterial.ICE.spinGrip() < SurfaceMaterial.GRASS.spinGrip());
    }
}
