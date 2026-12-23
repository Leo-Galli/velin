package io.github.leogalli.velin.platform.legacy.adapter;

import io.github.leogalli.velin.platform.legacy.capability.CapabilityBand;
import io.github.leogalli.velin.platform.legacy.capability.MinecraftVersion;
import java.util.Objects;

/**
 * Selects the version adapter that matches a detected server release.
 */
public final class VersionAdapters {

    private VersionAdapters() {
    }

    /**
     * Returns the adapter for {@code serverVersion}.
     *
     * @param serverVersion detected server version
     * @return adapter
     */
    public static VersionAdapter forServer(MinecraftVersion serverVersion) {
        Objects.requireNonNull(serverVersion, "serverVersion");
        CapabilityBand band = CapabilityBand.of(serverVersion);
        return switch (band) {
            case V1_8_9_TO_1_15_2 -> new LegacyPacketFallbackAdapter();
            case V1_16_5_TO_1_19_3 -> new AdapterRelease1_16_5();
            case V1_19_4_TO_1_20_6 -> serverVersion.olderThan(new MinecraftVersion(1, 20, 4))
                    ? new AdapterRelease1_19_4()
                    : new AdapterRelease1_20_4();
            case V1_21_TO_1_21_3, V1_21_4_PLUS -> new AdapterRelease1_21(serverVersion);
        };
    }
}
