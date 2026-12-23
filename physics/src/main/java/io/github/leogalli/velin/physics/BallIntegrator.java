package io.github.leogalli.velin.physics;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Fixed-step football integrator using semi-implicit Euler.
 *
 * <p>Each 50 ms tick is split into {@code N} identical sub-steps. Explicit Euler
 * is not used because bounce energy drifts. The loop is deterministic for a
 * given initial state, settings, and collision mesh.
 *
 * <p>Arena frame: {@code +Y} is up, {@code +Z} is the default attack direction,
 * and {@code +X} is the local right when facing {@code +Z}. Magnus force uses
 * the right-hand product {@code w x v}. Backspin for a ball travelling toward
 * {@code +Z} is therefore negative {@code w_x} and produces {@code +Y} lift.
 */
public final class BallIntegrator {

    /**
     * Creates an integrator with no mutable configuration of its own.
     */
    public BallIntegrator() {
    }

    /**
     * Advances the ball by one server tick on an infinite ground plane.
     *
     * @param ball mutable ball state
     * @param ground pitch plane, ignored when ground contact is disabled
     * @param settings integrator settings
     */
    public void stepTick(BallState ball, GroundPlane ground, IntegratorSettings settings) {
        stepTick(ball, ArenaCollisionMesh.groundOnly(ground), settings);
    }

    /**
     * Advances the ball by one server tick against an arena mesh.
     *
     * @param ball mutable ball state in world space
     * @param mesh arena collision mesh
     * @param settings integrator settings
     * @return contacts and play outcome for the tick
     */
    public TickResult stepTick(BallState ball, ArenaCollisionMesh mesh, IntegratorSettings settings) {
        Objects.requireNonNull(ball, "ball");
        Objects.requireNonNull(mesh, "mesh");
        Objects.requireNonNull(settings, "settings");
        toLocal(ball, mesh);
        List<CollisionEvent> collisions = new ArrayList<>();
        PlayOutcome outcome = PlayOutcome.IN_PLAY;
        Optional<GoalEnd> scoringEnd = Optional.empty();
        double dt = settings.subStepSeconds();
        GroundPlane localGround = new GroundPlane(0.0, mesh.surface());
        for (int i = 0; i < settings.subSteps(); i++) {
            Vec3 previous = ball.position();
            boolean bounced = step(ball, localGround, mesh, settings, dt, collisions);
            if (bounced) {
                collisions.add(CollisionEvent.ground());
            }
            if (outcome == PlayOutcome.IN_PLAY) {
                PlayResult play = evaluatePlay(previous, ball.position(), mesh);
                outcome = play.outcome;
                scoringEnd = play.scoringEnd;
            }
        }
        toWorld(ball, mesh);
        if (outcome == PlayOutcome.GOAL) {
            return new TickResult(collisions, outcome, scoringEnd);
        }
        return new TickResult(collisions, outcome, Optional.empty());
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

    /**
     * Advances the ball by {@code ticks} server ticks against an arena mesh.
     *
     * @param ball mutable ball state
     * @param mesh arena mesh
     * @param settings integrator settings
     * @param ticks tick count, must be non-negative
     * @return result of the last tick
     */
    public TickResult stepTicks(
            BallState ball, ArenaCollisionMesh mesh, IntegratorSettings settings, int ticks) {
        if (ticks < 0) {
            throw new IllegalArgumentException("ticks must be non-negative");
        }
        TickResult last = TickResult.inPlay(List.of());
        for (int i = 0; i < ticks; i++) {
            last = stepTick(ball, mesh, settings);
            if (last.outcome() != PlayOutcome.IN_PLAY) {
                return last;
            }
        }
        return last;
    }

    /**
     * Magnus acceleration {@code Cm * 0.5 * rho * A * r * (w x v) / m}.
     *
     * @param angularVelocity spin
     * @param velocity linear velocity
     * @param settings integrator settings
     * @return acceleration
     */
    public static Vec3 magnusAcceleration(Vec3 angularVelocity, Vec3 velocity, IntegratorSettings settings) {
        Objects.requireNonNull(angularVelocity, "angularVelocity");
        Objects.requireNonNull(velocity, "velocity");
        Objects.requireNonNull(settings, "settings");
        if (settings.magnusScale() == 0.0) {
            return Vec3.ZERO;
        }
        double scale = settings.magnusScale()
                * 0.5
                * settings.airDensity()
                * PhysicsConstants.CROSS_SECTION_M2
                * PhysicsConstants.RADIUS_M
                / PhysicsConstants.MASS_KG;
        return angularVelocity.cross(velocity).scale(scale);
    }

    private boolean step(
            BallState ball,
            GroundPlane ground,
            ArenaCollisionMesh mesh,
            IntegratorSettings settings,
            double dt,
            List<CollisionEvent> collisions) {
        Vec3 velocity = integrateLinearVelocity(ball, settings, dt);
        ball.setVelocity(velocity);
        ball.setPosition(ball.position().add(velocity.scale(dt)));
        ball.setAngularVelocity(decaySpin(ball.angularVelocity(), settings, dt));
        ball.setOrientation(ball.orientation().integrate(ball.angularVelocity(), dt));
        boolean bounced = false;
        if (settings.groundEnabled()) {
            bounced = resolveGround(ball, ground, settings, dt);
        } else {
            ball.setGrounded(false);
        }
        collisions.addAll(ContactSolver.resolve(ball, mesh, settings, dt));
        return bounced;
    }

    private static Vec3 integrateLinearVelocity(BallState ball, IntegratorSettings settings, double dt) {
        Vec3 velocity = ball.velocity();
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
        if (!ball.grounded()) {
            acceleration = acceleration.add(magnusAcceleration(ball.angularVelocity(), velocity, settings));
        }
        return velocity.add(acceleration.scale(dt)).clampLength(settings.maxLinearSpeed());
    }

    private static Vec3 decaySpin(Vec3 angularVelocity, IntegratorSettings settings, double dt) {
        double decay = Math.exp(-settings.airSpinDecay() * dt);
        return angularVelocity.scale(decay).clampLength(settings.maxAngularSpeed());
    }

    private static boolean resolveGround(
            BallState ball, GroundPlane ground, IntegratorSettings settings, double dt) {
        ball.setSurface(ground.surface());
        double restY = ground.restHeight();
        Vec3 position = ball.position();
        Vec3 velocity = ball.velocity();
        boolean bounced = false;
        boolean onOrBelow = position.y() <= restY + 1.0e-9;
        if (onOrBelow && velocity.y() < 0.0) {
            double bouncedY = -ground.surface().restitution() * velocity.y();
            bounced = true;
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
        return bounced;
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

    private static PlayResult evaluatePlay(Vec3 previous, Vec3 current, ArenaCollisionMesh mesh) {
        PlayOutcome negative = GoalLineDetector.evaluateGoalCrossing(previous, current, mesh, GoalEnd.NEGATIVE_Z);
        if (negative == PlayOutcome.GOAL) {
            return new PlayResult(PlayOutcome.GOAL, Optional.of(GoalEnd.NEGATIVE_Z));
        }
        PlayOutcome positive = GoalLineDetector.evaluateGoalCrossing(previous, current, mesh, GoalEnd.POSITIVE_Z);
        if (positive == PlayOutcome.GOAL) {
            return new PlayResult(PlayOutcome.GOAL, Optional.of(GoalEnd.POSITIVE_Z));
        }
        if (negative == PlayOutcome.OUT_GOAL_LINE || positive == PlayOutcome.OUT_GOAL_LINE) {
            return new PlayResult(PlayOutcome.OUT_GOAL_LINE, Optional.empty());
        }
        PlayOutcome touch = GoalLineDetector.evaluateTouchline(previous, current, mesh);
        if (touch == PlayOutcome.OUT_TOUCHLINE) {
            return new PlayResult(PlayOutcome.OUT_TOUCHLINE, Optional.empty());
        }
        return new PlayResult(PlayOutcome.IN_PLAY, Optional.empty());
    }

    private static void toLocal(BallState ball, ArenaCollisionMesh mesh) {
        ball.setPosition(mesh.toLocal(ball.position()));
        ball.setVelocity(mesh.vectorToLocal(ball.velocity()));
        ball.setAngularVelocity(mesh.vectorToLocal(ball.angularVelocity()));
        ball.setOrientation(yaw(mesh.yawDegrees()).conjugate().multiply(ball.orientation()).normalized());
        ball.setNetEntryY(ball.netEntryY() - mesh.surfaceY());
    }

    private static void toWorld(BallState ball, ArenaCollisionMesh mesh) {
        ball.setPosition(mesh.toWorld(ball.position()));
        ball.setVelocity(mesh.vectorToWorld(ball.velocity()));
        ball.setAngularVelocity(mesh.vectorToWorld(ball.angularVelocity()));
        ball.setOrientation(yaw(mesh.yawDegrees()).multiply(ball.orientation()).normalized());
        ball.setNetEntryY(ball.netEntryY() + mesh.surfaceY());
    }

    private static Quat yaw(double yawDegrees) {
        double half = 0.5 * Math.toRadians(yawDegrees);
        return new Quat(0.0, Math.sin(half), 0.0, Math.cos(half));
    }

    private record PlayResult(PlayOutcome outcome, Optional<GoalEnd> scoringEnd) {
    }
}
