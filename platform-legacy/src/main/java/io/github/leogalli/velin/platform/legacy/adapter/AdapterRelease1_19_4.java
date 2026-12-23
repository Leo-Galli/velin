package io.github.leogalli.velin.platform.legacy.adapter;

import io.github.leogalli.velin.platform.legacy.capability.CapabilityBand;

/**
 * Adapter for {@code 1.19.4}. {@code ItemDisplay} interpolation and
 * {@code Interaction} hit helpers arrived in this release.
 */
public final class AdapterRelease1_19_4 implements VersionAdapter {

    /**
     * Creates the {@code 1.19.4} adapter.
     */
    public AdapterRelease1_19_4() {
    }

    @Override
    public String id() {
        return "adapter-1.19.4";
    }

    @Override
    public CapabilityBand band() {
        return CapabilityBand.V1_19_4_TO_1_20_6;
    }
}
