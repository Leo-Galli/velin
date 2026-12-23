package io.github.leogalli.velin.platform.legacy.adapter;

import io.github.leogalli.velin.platform.legacy.capability.CapabilityBand;

/**
 * Packet fallback for {@code 1.8.9} through {@code 1.15.2}: armor-stand visual
 * and slime hitbox. Display entities do not exist on this band.
 */
public final class LegacyPacketFallbackAdapter implements VersionAdapter {

    /**
     * Creates the oldest packet fallback adapter.
     */
    public LegacyPacketFallbackAdapter() {
    }

    @Override
    public String id() {
        return "legacy-1.8.9-1.15.2";
    }

    @Override
    public CapabilityBand band() {
        return CapabilityBand.V1_8_9_TO_1_15_2;
    }
}
