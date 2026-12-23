package io.github.leogalli.velin.platform.legacy.adapter;

import io.github.leogalli.velin.platform.legacy.capability.CapabilityBand;

/**
 * Adapter for {@code 1.16.5} through {@code 1.19.3}. Hex colors and modern
 * packs exist, but {@code ItemDisplay} and {@code Interaction} do not.
 */
public final class AdapterRelease1_16_5 implements VersionAdapter {

    /**
     * Creates the {@code 1.16.5} adapter.
     */
    public AdapterRelease1_16_5() {
    }

    @Override
    public String id() {
        return "adapter-1.16.5";
    }

    @Override
    public CapabilityBand band() {
        return CapabilityBand.V1_16_5_TO_1_19_3;
    }
}
