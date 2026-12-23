package io.github.leogalli.velin.platform.legacy.capability;

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parsed Minecraft release version used for capability-band selection.
 *
 * @param major major release, {@code 1} for classic versions and {@code 26} for year-based releases
 * @param minor minor release, for example {@code 21} in {@code 1.21.4}
 * @param patch patch release, {@code 0} when the patch is omitted
 */
public record MinecraftVersion(int major, int minor, int patch) implements Comparable<MinecraftVersion> {

    private static final Pattern VERSION = Pattern.compile("(\\d+)\\.(\\d+)(?:\\.(\\d+))?");

    /**
     * Compact constructor that rejects negative components.
     */
    public MinecraftVersion {
        if (major < 0 || minor < 0 || patch < 0) {
            throw new IllegalArgumentException("version components must be non-negative");
        }
    }

    /**
     * Parses the first {@code major.minor.patch} triple found in {@code raw}.
     *
     * <p>Accepts server strings such as {@code 1.21.11-R0.1-SNAPSHOT} and
     * PacketEvents release names such as {@code 1.16.4}.
     *
     * @param raw version text
     * @return parsed version
     */
    public static MinecraftVersion parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        Matcher matcher = VERSION.matcher(raw);
        if (!matcher.find()) {
            throw new IllegalArgumentException("Unrecognized Minecraft version: " + raw);
        }
        int major = Integer.parseInt(matcher.group(1));
        int minor = Integer.parseInt(matcher.group(2));
        int patch = matcher.group(3) == null ? 0 : Integer.parseInt(matcher.group(3));
        return new MinecraftVersion(major, minor, patch);
    }

    /**
     * Returns whether this version is at least {@code other}.
     *
     * @param other lower bound
     * @return {@code true} when this version is newer or equal
     */
    public boolean atLeast(MinecraftVersion other) {
        return compareTo(other) >= 0;
    }

    /**
     * Returns whether this version is strictly older than {@code other}.
     *
     * @param other exclusive upper bound
     * @return {@code true} when this version is older
     */
    public boolean olderThan(MinecraftVersion other) {
        return compareTo(other) < 0;
    }

    @Override
    public int compareTo(MinecraftVersion other) {
        int majorCmp = Integer.compare(major, other.major);
        if (majorCmp != 0) {
            return majorCmp;
        }
        int minorCmp = Integer.compare(minor, other.minor);
        if (minorCmp != 0) {
            return minorCmp;
        }
        return Integer.compare(patch, other.patch);
    }

    @Override
    public String toString() {
        return major + "." + minor + "." + patch;
    }
}
