package io.github.leogalli.velin.platform.legacy.capability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.leogalli.velin.platform.legacy.adapter.VersionAdapters;
import io.github.leogalli.velin.platform.legacy.metadata.LegacyMetadata;
import org.junit.jupiter.api.Test;

class CapabilityBandTest {

    @Test
    void representativeVersionsSelectTheDocumentedBands() {
        assertEquals(CapabilityBand.V1_8_9_TO_1_15_2, CapabilityBand.of("1.8.9"));
        assertEquals(CapabilityBand.V1_8_9_TO_1_15_2, CapabilityBand.of("1.12.2"));
        assertEquals(CapabilityBand.V1_16_5_TO_1_19_3, CapabilityBand.of("1.16.5"));
        assertEquals(CapabilityBand.V1_16_5_TO_1_19_3, CapabilityBand.of("1.19.3"));
        assertEquals(CapabilityBand.V1_19_4_TO_1_20_6, CapabilityBand.of("1.19.4"));
        assertEquals(CapabilityBand.V1_19_4_TO_1_20_6, CapabilityBand.of("1.20.4"));
        assertEquals(CapabilityBand.V1_21_TO_1_21_3, CapabilityBand.of("1.21.1"));
        assertEquals(CapabilityBand.V1_21_4_PLUS, CapabilityBand.of("1.21.4"));
        assertEquals(CapabilityBand.V1_21_4_PLUS, CapabilityBand.of("1.21.11-R0.1-SNAPSHOT"));
        assertEquals(CapabilityBand.V1_21_4_PLUS, CapabilityBand.of("26.3"));
    }

    @Test
    void profilesMatchTheCapabilityMatrix() {
        CapabilityProfile legacy = CapabilityProfile.of(CapabilityBand.V1_8_9_TO_1_15_2);
        assertEquals(BallVisual.ARMOR_STAND, legacy.visual());
        assertEquals(HitHelper.SLIME, legacy.hitHelper());
        assertFalse(legacy.displayInterpolation());
        assertFalse(legacy.customFont());
        assertFalse(legacy.hexColors());

        CapabilityProfile hex = CapabilityProfile.of(CapabilityBand.V1_16_5_TO_1_19_3);
        assertEquals(BallVisual.ARMOR_STAND, hex.visual());
        assertTrue(hex.customFont());
        assertTrue(hex.hexColors());
        assertFalse(hex.itemDisplay());

        CapabilityProfile display = CapabilityProfile.of(CapabilityBand.V1_19_4_TO_1_20_6);
        assertEquals(BallVisual.ITEM_DISPLAY, display.visual());
        assertEquals(HitHelper.INTERACTION, display.hitHelper());
        assertTrue(display.displayInterpolation());
        assertFalse(display.itemModelDefinitions());

        CapabilityProfile modern = CapabilityProfile.of(CapabilityBand.V1_21_4_PLUS);
        assertTrue(modern.itemModelDefinitions());
        assertTrue(modern.itemDisplay());
    }

    @Test
    void adaptersCoverTheNamedServerReleases() {
        assertEquals("legacy-1.8.9-1.15.2", VersionAdapters.forServer(MinecraftVersion.parse("1.8.9")).id());
        assertEquals("adapter-1.16.5", VersionAdapters.forServer(MinecraftVersion.parse("1.16.5")).id());
        assertEquals("adapter-1.19.4", VersionAdapters.forServer(MinecraftVersion.parse("1.19.4")).id());
        assertEquals("adapter-1.20.4", VersionAdapters.forServer(MinecraftVersion.parse("1.20.4")).id());
        assertEquals("adapter-1.21", VersionAdapters.forServer(MinecraftVersion.parse("1.21.1")).id());
        assertEquals("adapter-1.21.4", VersionAdapters.forServer(MinecraftVersion.parse("1.21.4")).id());
    }

    @Test
    void metadataIndicesFollowProtocolShifts() {
        assertEquals(10, LegacyMetadata.armorStandFlagsIndex(MinecraftVersion.parse("1.8.9")));
        assertEquals(11, LegacyMetadata.armorStandFlagsIndex(MinecraftVersion.parse("1.12.2")));
        assertEquals(13, LegacyMetadata.armorStandFlagsIndex(MinecraftVersion.parse("1.14.4")));
        assertEquals(14, LegacyMetadata.armorStandFlagsIndex(MinecraftVersion.parse("1.15.2")));
        assertEquals(14, LegacyMetadata.armorStandFlagsIndex(MinecraftVersion.parse("1.16.5")));
        assertEquals(15, LegacyMetadata.slimeSizeIndex(MinecraftVersion.parse("1.16.5")));
        assertEquals(15, LegacyMetadata.armorStandFlagsIndex(MinecraftVersion.parse("1.21.11")));
        assertEquals(16, LegacyMetadata.slimeSizeIndex(MinecraftVersion.parse("1.8.9")));
        assertTrue(LegacyMetadata.slimeSizeIsByte(MinecraftVersion.parse("1.8.9")));
        assertEquals(11, LegacyMetadata.slimeSizeIndex(MinecraftVersion.parse("1.9.4")));
        assertEquals(14, LegacyMetadata.slimeSizeIndex(MinecraftVersion.parse("1.14.4")));
        assertEquals(15, LegacyMetadata.slimeSizeIndex(MinecraftVersion.parse("1.15.2")));
        assertEquals(12, LegacyMetadata.slimeSizeIndex(MinecraftVersion.parse("1.12.2")));
        assertEquals(16, LegacyMetadata.slimeSizeIndex(MinecraftVersion.parse("1.17.1")));
        assertEquals(16, LegacyMetadata.slimeSizeIndex(MinecraftVersion.parse("1.21.11")));
        assertEquals(16, LegacyMetadata.slimeSizeIndex(MinecraftVersion.parse("26.1")));
        assertEquals(18, LegacyMetadata.slimeSizeIndex(MinecraftVersion.parse("26.2")));
        assertEquals(18, LegacyMetadata.slimeSizeIndex(MinecraftVersion.parse("26.4")));
        assertFalse(LegacyMetadata.slimeSizeIsByte(MinecraftVersion.parse("1.21.11")));
    }
}
