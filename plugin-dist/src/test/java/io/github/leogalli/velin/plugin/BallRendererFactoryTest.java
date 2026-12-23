package io.github.leogalli.velin.plugin;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.leogalli.velin.platform.legacy.capability.CapabilityBand;
import io.github.leogalli.velin.platform.legacy.capability.CapabilityProfile;
import org.junit.jupiter.api.Test;

class BallRendererFactoryTest {

    @Test
    void displayRendererRequiresBandAndRuntimeSupport() {
        CapabilityProfile modern = CapabilityProfile.of(CapabilityBand.V1_21_4_PLUS);
        CapabilityProfile legacy = CapabilityProfile.of(CapabilityBand.V1_8_9_TO_1_15_2);
        assertTrue(BallRendererFactory.useDisplayRenderer(modern, true));
        assertFalse(BallRendererFactory.useDisplayRenderer(modern, false));
        assertFalse(BallRendererFactory.useDisplayRenderer(legacy, true));
        assertFalse(BallRendererFactory.useDisplayRenderer(legacy, false));
    }
}
