package io.github.leogalli.velin.physics;

/**
 * Immutable three-component vector with deterministic IEEE-754 operations.
 *
 * @param x X component
 * @param y Y component, world up
 * @param z Z component
 */
public record Vec3(double x, double y, double z) {

    /** Zero vector. */
    public static final Vec3 ZERO = new Vec3(0.0, 0.0, 0.0);

    /** World-up unit vector. */
    public static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

    /**
     * Rejects non-finite components so a bad impulse cannot poison a trajectory.
     */
    public Vec3 {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Vector components must be finite");
        }
    }

    /**
     * Returns the vector sum.
     *
     * @param other addend
     * @return {@code this + other}
     */
    public Vec3 add(Vec3 other) {
        return new Vec3(x + other.x, y + other.y, z + other.z);
    }

    /**
     * Returns the vector difference.
     *
     * @param other subtrahend
     * @return {@code this - other}
     */
    public Vec3 subtract(Vec3 other) {
        return new Vec3(x - other.x, y - other.y, z - other.z);
    }

    /**
     * Returns a scaled copy.
     *
     * @param scalar scale factor
     * @return scaled vector
     */
    public Vec3 scale(double scalar) {
        return new Vec3(x * scalar, y * scalar, z * scalar);
    }

    /**
     * Returns the additive inverse.
     *
     * @return {@code -this}
     */
    public Vec3 negate() {
        return new Vec3(-x, -y, -z);
    }

    /**
     * Dot product.
     *
     * @param other other vector
     * @return scalar product
     */
    public double dot(Vec3 other) {
        return x * other.x + y * other.y + z * other.z;
    }

    /**
     * Right-handed cross product.
     *
     * @param other other vector
     * @return {@code this x other}
     */
    public Vec3 cross(Vec3 other) {
        return new Vec3(
                y * other.z - z * other.y,
                z * other.x - x * other.z,
                x * other.y - y * other.x);
    }

    /**
     * Euclidean length.
     *
     * @return {@code |this|}
     */
    public double length() {
        return Math.sqrt(lengthSquared());
    }

    /**
     * Squared Euclidean length.
     *
     * @return {@code this dot this}
     */
    public double lengthSquared() {
        return x * x + y * y + z * z;
    }

    /**
     * Length of the XZ projection.
     *
     * @return horizontal speed or distance
     */
    public double horizontalLength() {
        return Math.sqrt(x * x + z * z);
    }

    /**
     * Returns the XZ projection with {@code y = 0}.
     *
     * @return horizontal vector
     */
    public Vec3 horizontal() {
        return new Vec3(x, 0.0, z);
    }

    /**
     * Returns a copy with a replaced X component.
     *
     * @param newX new X value
     * @return copy
     */
    public Vec3 withX(double newX) {
        return new Vec3(newX, y, z);
    }

    /**
     * Returns a copy with a replaced Y component.
     *
     * @param newY new Y value
     * @return copy
     */
    public Vec3 withY(double newY) {
        return new Vec3(x, newY, z);
    }

    /**
     * Returns a copy with a replaced Z component.
     *
     * @param newZ new Z value
     * @return copy
     */
    public Vec3 withZ(double newZ) {
        return new Vec3(x, y, newZ);
    }

    /**
     * Unit vector, or {@link #ZERO} when the length is below {@code 1e-12}.
     *
     * @return normalized vector
     */
    public Vec3 normalized() {
        double length = length();
        if (length < 1.0e-12) {
            return ZERO;
        }
        return scale(1.0 / length);
    }

    /**
     * Clamps the length to {@code maxLength} without changing direction.
     *
     * @param maxLength maximum length, must be positive
     * @return clamped vector
     */
    public Vec3 clampLength(double maxLength) {
        if (maxLength <= 0.0) {
            throw new IllegalArgumentException("maxLength must be positive");
        }
        double length = length();
        if (length <= maxLength) {
            return this;
        }
        return scale(maxLength / length);
    }
}
