package io.github.leogalli.velin.platform.legacy.metadata;

import io.github.leogalli.velin.platform.legacy.capability.MinecraftVersion;

/**
 * Protocol metadata indices that shifted as Mojang inserted entity fields.
 *
 * <p>PacketEvents re-encodes for the viewer protocol, so these indices follow
 * the client version rather than the server version. Invisible lives on shared
 * flags index {@code 0} with bit {@code 0x20} on every supported release.
 */
public final class LegacyMetadata {

    /** Shared entity flags index. */
    public static final int FLAGS_INDEX = 0;

    /** Invisible bit on shared flags. */
    public static final byte INVISIBLE_FLAG = 0x20;

    /** Small armor stand. */
    public static final byte STAND_SMALL = 0x01;

    /** Hide the armor-stand base plate. */
    public static final byte STAND_NO_BASE_PLATE = 0x08;

    /** Marker armor stand: zero hitbox so the slime remains the click target. */
    public static final byte STAND_MARKER = 0x10;

    private LegacyMetadata() {
    }

    /**
     * Armor-stand client flags index for {@code version}.
     *
     * @param version client or server protocol version
     * @return metadata index
     */
    public static int armorStandFlagsIndex(MinecraftVersion version) {
        if (version.olderThan(new MinecraftVersion(1, 10, 0))) {
            return 10;
        }
        if (version.olderThan(new MinecraftVersion(1, 14, 0))) {
            return 11;
        }
        if (version.olderThan(new MinecraftVersion(1, 15, 0))) {
            return 13;
        }
        if (version.olderThan(new MinecraftVersion(1, 17, 0))) {
            return 14;
        }
        return 15;
    }

    /**
     * Slime size metadata index for {@code version}.
     *
     * @param version client or server protocol version
     * @return metadata index
     */
    public static int slimeSizeIndex(MinecraftVersion version) {
        if (version.olderThan(new MinecraftVersion(1, 9, 0))) {
            return 16;
        }
        if (version.olderThan(new MinecraftVersion(1, 10, 0))) {
            return 11;
        }
        if (version.olderThan(new MinecraftVersion(1, 14, 0))) {
            return 12;
        }
        if (version.olderThan(new MinecraftVersion(1, 15, 0))) {
            return 14;
        }
        if (version.olderThan(new MinecraftVersion(1, 17, 0))) {
            return 15;
        }
        // 1.17 through 26.1 keep slime size at 16. 26.2 moved it onto Abstract
        // Cube Mob at index 18 after ageable mobs gained an extra field.
        if (version.major() == 1 || version.olderThan(new MinecraftVersion(26, 2, 0))) {
            return 16;
        }
        return 18;
    }

    /**
     * Whether slime size is encoded as a byte rather than a VarInt.
     *
     * @param version protocol version
     * @return {@code true} only on {@code 1.8}
     */
    public static boolean slimeSizeIsByte(MinecraftVersion version) {
        return version.olderThan(new MinecraftVersion(1, 9, 0));
    }
}
