package io.github.leogalli.velin.physics;

import java.util.Objects;

/**
 * Fixed-step football integrator using semi-implicit Euler.
 *
 * <p>Each 50 ms tick is split into {@code N} identical sub-steps. Explicit Euler
 * is not used because bounce energy drifts. The loop is deterministic for a
 * given initial state, settings, and ground plane.
 */
public final class BallIntegrator {

    /**
     * Advances the ball by one server tick.
     *
     * @param ball mutable ball state
     * @param ground pitch plane, ignored when ground contact is disabled
     * @param settings integrator settings
     */
    public void stepTick(BallState ball, GroundPlane ground, IntegratorSettings settings) {
        Objects.requireNonNull(ball, "ball");
        Objects.requireNonNull(ground, "ground");
        Objects.requireNonNull(settings, "settings");
        double dt = settings.subStepSeconds();
        for (int i = 0; i < settings.subSteps(); i++) {
            step(ball, ground, settings, dt);
        }
    }

    /**
     * Advances the ball by {@code ticks} server ticks.
     *
     * @param ball mutable ball state
     * @param ground pitch plane
     * @param settings integrator settings
     * @param ticks tick count, must be non-negative
     */
    public void stepTicks(BallState ball, GroundPlane ground, IntegratorSettings settings, int ticks) {
        if (ticks < 0) {
            throw new IllegalArgumentException("ticks must be non-negative");
        }
        for (int i = 0; i < ticks; i++) {
            stepTick(ball, ground, settings);
        }
    }

    private void step(BallState ball, GroundPlane ground, IntegratorSettings settings, double dt) {
        Vec3 velocity = integrateLinearVelocity(ball.velocity(), settings, dt);
        ball.setVelocity(velocity);
        ball.setPosition(ball.position().add(velocity.scale(dt)));
        ball.setAngularVelocity(decaySpin(ball.angularVelocity(), settings, dt));
        ball.setOrientation(ball.orientation().integrate(ball.angularVelocity(), dt));
        if (settings.groundEnabled()) {
            resolveGround(ball, ground, settings, dt);
        } else {
            ball.setGrounded(false);
        }
    }

    private static Vec3 integrateLinearVelocity(Vec3 velocity, IntegratorSettings settings, double dt) {
        Vec3 acceleration = new Vec3(0.0, -settings.gravity(), 0.0);
        double speed = velocity.length();
        if (speed > PhysicsConstants.DRAG_SPEED_EPSILON && settings.dragCoefficient() > 0.0) {
            // Quadratic drag: F = -0.5 * Cd * rho * A * |v| * v, then a = F / m.
            double dragScale = 0.5
                    * settings.dragCoefficient()
                    * settings.airDensity()
                    * PhysicsConstants.CROSS_SECTION_M2
                    * speed
                    / PhysicsConstants.MASS_KG;
            acceleration = acceleration.add(velocity.scale(-dragScale));
        }
        return velocity.add(acceleration.scale(dt)).clampLength(settings.maxLinearSpeed());
    }

    private static Vec3 decaySpin(Vec3 angularVelocity, IntegratorSettings settings, double dt) {
        double decay = Math.exp(-settings.airSpinDecay() * dt);
        return angularVelocity.scale(decay).clampLength(settings.maxAngularSpeed());
    }

    private static void resolveGround(
            BallState ball, GroundPlane ground, IntegratorSettings settings, double dt) {
        ball.setSurface(ground.surface());
        double restY = ground.restHeight();
        Vec3 position = ball.position();
        Vec3 velocity = ball.velocity();
        boolean onOrBelow = position.y() <= restY + 1.0e-9;
        if (onOrBelow && velocity.y() < 0.0) {
            double bouncedY = -ground.surface().restitution() * velocity.y();
            if (Math.abs(bouncedY) < PhysicsConstants.BOUNCE_SLEEP_SPEED) {
                bouncedY = 0.0;
                ball.setGrounded(true);
            } else {
                ball.setGrounded(false);
            }
            velocity = velocity.withY(bouncedY);
            position = position.withY(restY);
        } else if (ball.grounded() || (onOrBelow && velocity.y() <= 0.0)) {
            // Resting or rolling contact stays on the plane. A rising ball at
            // rest height after a bounce is left alone so the next sub-step can
            // separate it from the pitch.
            position = position.withY(restY);
            velocity = velocity.withY(0.0);
            ball.setGrounded(true);
        }
        if (position.y() > restY + 1.0e-6) {
            ball.setGrounded(false);
        }
        ball.setPosition(position);
        ball.setVelocity(velocity);
        if (ball.grounded()) {
            applyGroundFriction(ball, ground.surface(), settings, dt);
        }
    }

    private static void applyGroundFriction(
            BallState ball, SurfaceMaterial surface, IntegratorSettings settings, double dt) {
        Vec3 velocity = ball.velocity();
        Vec3 omega = ball.angularVelocity();
        // Contact-point slip of the material point touching the pitch:
        // v + omega x (-r n) = v + r (n x omega). This matches the rolling
        // constraint omega_target = (n x v) / r with n = +Y.
        Vec3 slip = velocity.horizontal().add(Vec3.UP.cross(omega).scale(PhysicsConstants.RADIUS_M));
        double slipSpeed = slip.horizontalLength();
        Vec3 horizontal = velocity.horizontal();
        double horizontalSpeed = horizontal.length();
        boolean sliding = slipSpeed > PhysicsConstants.SLIP_SPEED_THRESHOLD;
        Vec3 frictionDirection;
        double remaining;
        double mu;
        if (sliding) {
            frictionDirection = slip.normalized();
            remaining = slipSpeed;
            mu = surface.slidingMu();
        } else {
            frictionDirection = horizontal.normalized();
            remaining = horizontalSpeed;
            mu = surface.rollingMu();
        }
        if (remaining > 1.0e-12) {
            double delta = Math.min(mu * settings.gravity() * dt, remaining);
            Vec3 nextHorizontal = horizontal.subtract(frictionDirection.scale(delta));
            // Coulomb friction must not reverse the resisted motion in one sub-step.
            if (sliding) {
                Vec3 nextSlip = nextHorizontal.add(Vec3.UP.cross(omega).scale(PhysicsConstants.RADIUS_M));
                if (nextSlip.dot(slip) < 0.0) {
                    nextHorizontal = omegaCrossRadiusCancel(omega);
                }
            } else if (nextHorizontal.dot(horizontal) < 0.0) {
                nextHorizontal = Vec3.ZERO;
            }
            ball.setVelocity(nextHorizontal.withY(velocity.y()));
        }
        Vec3 rollingTarget = Vec3.UP.cross(ball.velocity()).scale(1.0 / PhysicsConstants.RADIUS_M);
        double blend = 1.0 - Math.exp(-PhysicsConstants.SPIN_GRIP_RATE * surface.spinGrip() * dt);
        Vec3 nextOmega = omega.add(rollingTarget.subtract(omega).scale(blend));
        ball.setAngularVelocity(nextOmega.clampLength(settings.maxAngularSpeed()));
    }

    /**
     * Horizontal velocity that cancels contact slip for the current spin:
     * {@code v_h = -r (n x omega)}.
     */
    private static Vec3 omegaCrossRadiusCancel(Vec3 omega) {
        return Vec3.UP.cross(omega).scale(-PhysicsConstants.RADIUS_M).horizontal();
    }
}
