package io.github.leogalli.velin.platform.legacy.capability;

/**
 * Honest capability bands from the Velin architecture matrix.
 *
 * <p>Match rules, scoring, and physics stay identical on every band. Visuals,
 * hit helpers, HUD glyphs, and pack delivery degrade independently.
 */
public enum CapabilityBand {
    /** {@code 1.8.9} through {@code 1.15.2}. */
    V1_8_9_TO_1_15_2("1.8.9 to 1.15.2"),
    /** {@code 1.16.5} through {@code 1.19.3}. */
    V1_16_5_TO_1_19_3("1.16.5 to 1.19.3"),
    /** {@code 1.19.4} through {@code 1.20.6}. */
    V1_19_4_TO_1_20_6("1.19.4 to 1.20.6"),
    /** {@code 1.21} through {@code 1.21.3}. */
    V1_21_TO_1_21_3("1.21 to 1.21.3"),
    /** {@code 1.21.4} and newer. */
    V1_21_4_PLUS("1.21.4 and newer");

    private final String label;

    CapabilityBand(String label) {
        this.label = label;
    }

    /**
     * Returns the human-readable band label printed by {@code /velin version}.
     *
     * @return label
     */
    public String label() {
        return label;
    }

    /**
     * Selects the band for {@code version}.
     *
     * <p>Versions older than {@code 1.8.9} use the oldest fallback band.
     * {@code 1.16.0} through {@code 1.16.4} share the {@code 1.16.5} band
     * because hex colors and modern packs already exist.
     *
     * @param version parsed Minecraft version
     * @return capability band
     */
    public static CapabilityBand of(MinecraftVersion version) {
        if (version.olderThan(new MinecraftVersion(1, 16, 0))) {
            return V1_8_9_TO_1_15_2;
        }
        if (version.olderThan(new MinecraftVersion(1, 19, 4))) {
            return V1_16_5_TO_1_19_3;
        }
        if (version.olderThan(new MinecraftVersion(1, 21, 0))) {
            return V1_19_4_TO_1_20_6;
        }
        if (version.olderThan(new MinecraftVersion(1, 21, 4))) {
            return V1_21_TO_1_21_3;
        }
        return V1_21_4_PLUS;
    }

    /**
     * Selects the band for a raw version string.
     *
     * @param raw version text
     * @return capability band
     */
    public static CapabilityBand of(String raw) {
        return of(MinecraftVersion.parse(raw));
    }
}
