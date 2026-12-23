package io.github.leogalli.velin.physics;

/**
 * Unit quaternion used to roll the ball visual from angular velocity.
 *
 * <p>Physics forces use angular velocity, not this orientation. The quaternion
 * exists so a renderer can apply the same deterministic spin.
 *
 * @param x imaginary X
 * @param y imaginary Y
 * @param z imaginary Z
 * @param w real W
 */
public record Quat(double x, double y, double z, double w) {

    /** Identity orientation. */
    public static final Quat IDENTITY = new Quat(0.0, 0.0, 0.0, 1.0);

    /**
     * Rejects non-finite components.
     */
    public Quat {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z) || !Double.isFinite(w)) {
            throw new IllegalArgumentException("Quaternion components must be finite");
        }
    }

    /**
     * Hamilton product {@code this * other}.
     *
     * @param other right-hand factor
     * @return product
     */
    public Quat multiply(Quat other) {
        return new Quat(
                w * other.x + x * other.w + y * other.z - z * other.y,
                w * other.y - x * other.z + y * other.w + z * other.x,
                w * other.z + x * other.y - y * other.x + z * other.w,
                w * other.w - x * other.x - y * other.y - z * other.z);
    }

    /**
     * Euclidean quaternion length.
     *
     * @return length
     */
    public double length() {
        return Math.sqrt(x * x + y * y + z * z + w * w);
    }

    /**
     * Returns a unit quaternion, or {@link #IDENTITY} if the length is degenerate.
     *
     * @return normalized quaternion
     */
    public Quat normalized() {
        double length = length();
        if (length < 1.0e-12) {
            return IDENTITY;
        }
        double inverse = 1.0 / length;
        return new Quat(x * inverse, y * inverse, z * inverse, w * inverse);
    }

    /**
     * Integrates world-frame angular velocity for {@code dt} seconds.
     *
     * <p>The delta rotation is applied on the left: {@code q <- dq * q}. That
     * matches a renderer that treats {@code omega} as a world-space spin.
     *
     * @param omega angular velocity in rad/s
     * @param dt time step in seconds
     * @return updated unit quaternion
     */
    public Quat integrate(Vec3 omega, double dt) {
        double speed = omega.length();
        if (speed < 1.0e-12 || dt == 0.0) {
            return normalized();
        }
        double halfAngle = 0.5 * speed * dt;
        double scale = Math.sin(halfAngle) / speed;
        Quat delta = new Quat(omega.x() * scale, omega.y() * scale, omega.z() * scale, Math.cos(halfAngle));
        return delta.multiply(this).normalized();
    }

    /**
     * Rotates a vector by this unit quaternion.
     *
     * @param vector vector to rotate
     * @return rotated vector
     */
    public Vec3 rotate(Vec3 vector) {
        Quat unit = normalized();
        Quat point = new Quat(vector.x(), vector.y(), vector.z(), 0.0);
        Quat rotated = unit.multiply(point).multiply(unit.conjugate());
        return new Vec3(rotated.x, rotated.y, rotated.z);
    }

    /**
     * Conjugate, equal to the inverse for a unit quaternion.
     *
     * @return conjugate
     */
    public Quat conjugate() {
        return new Quat(-x, -y, -z, w);
    }
}
