package io.github.leogalli.velin.platform.legacy.adapter;

import io.github.leogalli.velin.platform.legacy.capability.CapabilityBand;

/**
 * Adapter for {@code 1.20.4}. Uses the same display-entity path as
 * {@code 1.19.4} with the {@code 1.20.4} protocol metadata layout.
 */
public final class AdapterRelease1_20_4 implements VersionAdapter {

    /**
     * Creates the {@code 1.20.4} adapter.
     */
    public AdapterRelease1_20_4() {
    }

    @Override
    public String id() {
        return "adapter-1.20.4";
    }

    @Override
    public CapabilityBand band() {
        return CapabilityBand.V1_19_4_TO_1_20_6;
    }
}
