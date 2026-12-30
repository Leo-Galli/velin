package io.github.leogalli.velin.core.control;

import io.github.leogalli.velin.api.event.KickType;

/**
 * Selectable shot modes and their full-charge parameters.
 */
public enum ShotMode {
    /** Low driven shot with light topspin. */
    DRIVEN(KickType.DRIVEN, 28.0, 4.0, 12.0, SpinKind.TOPSPIN),
    /** Curved finesse shot with sidespin from strafe. */
    FINESSE(KickType.FINESSE, 22.0, 10.0, 28.0, SpinKind.SIDESPIN),
    /** Lofted pass or cross with backspin. */
    LOFTED(KickType.LOFTED, 24.0, 28.0, 10.0, SpinKind.BACKSPIN),
    /** High chip or lob with backspin. */
    CHIP(KickType.CHIP, 16.0, 42.0, 18.0, SpinKind.BACKSPIN);

    /**
     * Spin axis family for a shot mode.
     */
    public enum SpinKind {
        /** Downward curving topspin around the local right axis. */
        TOPSPIN,
        /** Lifting backspin around the local right axis. */
        BACKSPIN,
        /** Left or right curve around the world up axis. */
        SIDESPIN
    }

    private final KickType kickType;
    private final double fullSpeed;
    private final double elevationDegrees;
    private final double fullSpin;
    private final SpinKind spinKind;

    ShotMode(KickType kickType, double fullSpeed, double elevationDegrees, double fullSpin, SpinKind spinKind) {
        this.kickType = kickType;
        this.fullSpeed = fullSpeed;
        this.elevationDegrees = elevationDegrees;
        this.fullSpin = fullSpin;
        this.spinKind = spinKind;
    }

    /**
     * Public event kick type for this mode.
     *
     * @return kick type
     */
    public KickType kickType() {
        return kickType;
    }

    /**
     * Speed at full charge, in m/s.
     *
     * @return full-charge speed
     */
    public double fullSpeed() {
        return fullSpeed;
    }

    /**
     * Elevation at full charge, in degrees.
     *
     * @return elevation in degrees
     */
    public double elevationDegrees() {
        return elevationDegrees;
    }

    /**
     * Spin magnitude at full charge, in rad/s.
     *
     * @return spin magnitude
     */
    public double fullSpin() {
        return fullSpin;
    }

    /**
     * Spin family used to orient the angular velocity.
     *
     * @return spin kind
     */
    public SpinKind spinKind() {
        return spinKind;
    }

    /**
     * Cycles to the next shot mode.
     *
     * @return next mode
     */
    public ShotMode next() {
        ShotMode[] values = values();
        return values[(ordinal() + 1) % values.length];
    }

    /**
     * Parses a mode id, or returns {@code null} when unknown.
     *
     * @param raw text
     * @return mode, or {@code null}
     */
    public static ShotMode parse(String raw) {
        if (raw == null) {
            return null;
        }
        String normalized = raw.trim().toUpperCase(java.util.Locale.ROOT);
        for (ShotMode mode : values()) {
            if (mode.name().equals(normalized)) {
                return mode;
            }
        }
        return null;
    }
}
