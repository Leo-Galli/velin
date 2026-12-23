package io.github.leogalli.velin.platform.legacy.capability;

/**
 * Features a server or client can actually run on one capability band.
 *
 * @param band capability band
 * @param visual football visual
 * @param hitHelper targeting helper
 * @param displayInterpolation {@code true} when display interpolation and teleport duration exist
 * @param customFont {@code true} when a resource-pack font atlas can render
 * @param hexColors {@code true} when chat hex colors exist
 * @param itemModelDefinitions {@code true} when {@code 1.21.4+} {@code items/} definitions apply
 */
public record CapabilityProfile(
        CapabilityBand band,
        BallVisual visual,
        HitHelper hitHelper,
        boolean displayInterpolation,
        boolean customFont,
        boolean hexColors,
        boolean itemModelDefinitions) {

    /**
     * Builds the honest profile for {@code band}.
     *
     * @param band capability band
     * @return profile
     */
    public static CapabilityProfile of(CapabilityBand band) {
        return switch (band) {
            case V1_8_9_TO_1_15_2 -> new CapabilityProfile(
                    band, BallVisual.ARMOR_STAND, HitHelper.SLIME, false, false, false, false);
            case V1_16_5_TO_1_19_3 -> new CapabilityProfile(
                    band, BallVisual.ARMOR_STAND, HitHelper.SLIME, false, true, true, false);
            case V1_19_4_TO_1_20_6, V1_21_TO_1_21_3 -> new CapabilityProfile(
                    band, BallVisual.ITEM_DISPLAY, HitHelper.INTERACTION, true, true, true, false);
            case V1_21_4_PLUS -> new CapabilityProfile(
                    band, BallVisual.ITEM_DISPLAY, HitHelper.INTERACTION, true, true, true, true);
        };
    }

    /**
     * Returns whether this profile can render {@code ItemDisplay} entities.
     *
     * @return {@code true} on {@code 1.19.4} and newer
     */
    public boolean itemDisplay() {
        return visual == BallVisual.ITEM_DISPLAY;
    }
}
