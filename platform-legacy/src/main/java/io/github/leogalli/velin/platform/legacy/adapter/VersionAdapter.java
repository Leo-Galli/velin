package io.github.leogalli.velin.platform.legacy.adapter;

import io.github.leogalli.velin.platform.legacy.capability.CapabilityBand;
import io.github.leogalli.velin.platform.legacy.capability.CapabilityProfile;

/**
 * Named adapter for one server capability band.
 */
public interface VersionAdapter {

    /**
     * Adapter identity used by {@code /velin version}.
     *
     * @return stable adapter id
     */
    String id();

    /**
     * Band this adapter implements.
     *
     * @return band
     */
    CapabilityBand band();

    /**
     * Honest profile for this adapter.
     *
     * @return profile
     */
    default CapabilityProfile profile() {
        return CapabilityProfile.of(band());
    }
}
