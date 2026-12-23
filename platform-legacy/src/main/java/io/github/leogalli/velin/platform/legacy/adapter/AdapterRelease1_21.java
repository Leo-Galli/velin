package io.github.leogalli.velin.platform.legacy.adapter;

import io.github.leogalli.velin.platform.legacy.capability.CapabilityBand;
import io.github.leogalli.velin.platform.legacy.capability.MinecraftVersion;

/**
 * First-class adapter for {@code 1.21} and newer, including Folia-aware Paper
 * display rendering when those entity types exist.
 */
public final class AdapterRelease1_21 implements VersionAdapter {

    private final CapabilityBand band;

    /**
     * Creates a {@code 1.21+} adapter whose band follows the server patch.
     *
     * @param serverVersion detected server version
     */
    public AdapterRelease1_21(MinecraftVersion serverVersion) {
        this.band = CapabilityBand.of(serverVersion);
        if (band != CapabilityBand.V1_21_TO_1_21_3 && band != CapabilityBand.V1_21_4_PLUS) {
            throw new IllegalArgumentException("1.21 adapter requires a 1.21 server");
        }
    }

    @Override
    public String id() {
        return band == CapabilityBand.V1_21_4_PLUS ? "adapter-1.21.4" : "adapter-1.21";
    }

    @Override
    public CapabilityBand band() {
        return band;
    }
}
