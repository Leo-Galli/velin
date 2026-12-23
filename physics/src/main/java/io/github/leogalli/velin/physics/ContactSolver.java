package io.github.leogalli.velin.physics;

import java.util.ArrayList;
import java.util.List;

/**
 * Resolves walls, goal frames, and netting in the local pitch frame.
 *
 * <p>Local {@code Y} is height above the pitch. Collision order matches the
 * physics spec: walls, posts, crossbar, then net.
 */
final class ContactSolver {

    private ContactSolver() {
    }

    static List<CollisionEvent> resolve(
            BallState ball, ArenaCollisionMesh mesh, IntegratorSettings settings, double dt) {
        List<CollisionEvent> events = new ArrayList<>();
        if (mesh.wallsEnabled()) {
            resolveWalls(ball, mesh, settings, events);
        }
        resolveGoal(ball, mesh, GoalEnd.NEGATIVE_Z, settings, dt, events);
        resolveGoal(ball, mesh, GoalEnd.POSITIVE_Z, settings, dt, events);
        return events;
    }

    private static void resolveGoal(
            BallState ball,
            ArenaCollisionMesh mesh,
            GoalEnd end,
            IntegratorSettings settings,
            double dt,
            List<CollisionEvent> events) {
        GoalFrame goal = mesh.goal(end);
        if (goal == null) {
            return;
        }
        resolvePosts(ball, mesh, end, goal, events);
        resolveCrossbar(ball, mesh, end, goal, events);
        resolveExteriorSideNet(ball, mesh, end, goal, events);
        resolveInteriorNet(ball, mesh, end, goal, settings, dt, events);
    }

    private static void resolveWalls(
            BallState ball, ArenaCollisionMesh mesh, IntegratorSettings settings, List<CollisionEvent> events) {
        Vec3 position = ball.position();
        if (position.y() - PhysicsConstants.RADIUS_M > PhysicsConstants.WALL_HEIGHT_M) {
            return;
        }
        double maxX = mesh.halfWidth() - PhysicsConstants.RADIUS_M;
        double maxZ = mesh.halfLength() - PhysicsConstants.RADIUS_M;
        boolean hit = false;
        if (position.x() > maxX) {
            ball.setPosition(position.withX(maxX));
            bounceWall(ball, new Vec3(-1.0, 0.0, 0.0), settings.wallRestitution());
            hit = true;
            position = ball.position();
        } else if (position.x() < -maxX) {
            ball.setPosition(position.withX(-maxX));
            bounceWall(ball, new Vec3(1.0, 0.0, 0.0), settings.wallRestitution());
            hit = true;
            position = ball.position();
        }
        if (position.z() > maxZ && !inGoalMouthOpening(position, mesh, GoalEnd.POSITIVE_Z)) {
            ball.setPosition(position.withZ(maxZ));
            bounceWall(ball, new Vec3(0.0, 0.0, -1.0), settings.wallRestitution());
            hit = true;
        } else if (position.z() < -maxZ && !inGoalMouthOpening(position, mesh, GoalEnd.NEGATIVE_Z)) {
            ball.setPosition(ball.position().withZ(-maxZ));
            bounceWall(ball, new Vec3(0.0, 0.0, 1.0), settings.wallRestitution());
            hit = true;
        }
        if (hit) {
            events.add(CollisionEvent.wall());
        }
    }

    private static boolean inGoalMouthOpening(Vec3 local, ArenaCollisionMesh mesh, GoalEnd end) {
        GoalFrame goal = mesh.goal(end);
        if (goal == null) {
            return false;
        }
        return Math.abs(local.x()) <= goal.halfWidth() + PhysicsConstants.MOUTH_SLACK_M
                && local.y() - PhysicsConstants.RADIUS_M < goal.heightMetres();
    }

    private static void bounceWall(BallState ball, Vec3 inwardNormal, double restitution) {
        Vec3 velocity = ball.velocity();
        double normalSpeed = velocity.dot(inwardNormal);
        if (normalSpeed >= 0.0) {
            return;
        }
        Vec3 reflected = velocity.subtract(inwardNormal.scale((1.0 + restitution) * normalSpeed));
        Vec3 normalPart = inwardNormal.scale(reflected.dot(inwardNormal));
        Vec3 tangent = reflected.subtract(normalPart);
        tangent = tangent.scale(1.0 - PhysicsConstants.WALL_TANGENTIAL_FRICTION);
        ball.setVelocity(normalPart.add(tangent));
    }

    private static void resolvePosts(
            BallState ball, ArenaCollisionMesh mesh, GoalEnd end, GoalFrame goal, List<CollisionEvent> events) {
        double z = mesh.goalLineZ(end);
        double axis = goal.postAxisOffset();
        double top = goal.heightMetres() + goal.postRadiusMetres();
        boolean hit = collideCylinder(
                ball,
                new Vec3(-axis, 0.0, z),
                new Vec3(-axis, top, z),
                goal.contactDistance(),
                true);
        hit |= collideCylinder(
                ball,
                new Vec3(axis, 0.0, z),
                new Vec3(axis, top, z),
                goal.contactDistance(),
                true);
        if (hit) {
            events.add(CollisionEvent.atGoal(CollisionKind.POST, end));
        }
    }

    private static void resolveCrossbar(
            BallState ball, ArenaCollisionMesh mesh, GoalEnd end, GoalFrame goal, List<CollisionEvent> events) {
        double z = mesh.goalLineZ(end);
        double axis = goal.postAxisOffset();
        double y = goal.heightMetres() + goal.postRadiusMetres();
        boolean hit = collideCylinder(
                ball,
                new Vec3(-axis, y, z),
                new Vec3(axis, y, z),
                goal.contactDistance(),
                false);
        if (hit) {
            events.add(CollisionEvent.atGoal(CollisionKind.CROSSBAR, end));
        }
    }

    private static boolean collideCylinder(
            BallState ball, Vec3 start, Vec3 finish, double contact, boolean horizontalNormal) {
        Vec3 centre = ball.position();
        Vec3 closest = closestPointOnSegment(centre, start, finish);
        Vec3 delta = centre.subtract(closest);
        double distance = delta.length();
        if (distance >= contact) {
            return false;
        }
        Vec3 normal;
        if (distance < 1.0e-12) {
            normal = horizontalNormal ? new Vec3(0.0, 0.0, -Math.signum(start.z() == 0.0 ? 1.0 : start.z())) : Vec3.UP;
            if (normal.lengthSquared() < 0.5) {
                normal = new Vec3(0.0, 0.0, -1.0);
            }
        } else {
            normal = delta.scale(1.0 / distance);
            if (horizontalNormal) {
                Vec3 flattened = normal.horizontal();
                if (flattened.lengthSquared() > 1.0e-12) {
                    normal = flattened.normalized();
                }
            }
        }
        ball.setPosition(closest.add(normal.scale(contact)));
        applyFrameImpulse(ball, normal);
        return true;
    }

    private static void applyFrameImpulse(BallState ball, Vec3 normal) {
        Vec3 velocity = ball.velocity();
        double normalSpeed = velocity.dot(normal);
        Vec3 nextVelocity = velocity;
        Vec3 impulse = Vec3.ZERO;
        if (normalSpeed < 0.0) {
            double nextNormal = -PhysicsConstants.FRAME_RESTITUTION * normalSpeed;
            nextVelocity = velocity.add(normal.scale(nextNormal - normalSpeed));
            impulse = normal.scale(PhysicsConstants.MASS_KG * (nextNormal - normalSpeed));
        }
        Vec3 tangent = nextVelocity.subtract(normal.scale(nextVelocity.dot(normal)));
        Vec3 frictionDelta = tangent.scale(-PhysicsConstants.FRAME_TANGENTIAL_FRICTION);
        nextVelocity = nextVelocity.add(frictionDelta);
        impulse = impulse.add(frictionDelta.scale(PhysicsConstants.MASS_KG));
        ball.setVelocity(nextVelocity);
        // Contact offset is from the ball centre to the frame surface: -r * n.
        Vec3 contactOffset = normal.scale(-PhysicsConstants.RADIUS_M);
        Vec3 deltaOmega = contactOffset.cross(impulse).scale(1.0 / PhysicsConstants.MOMENT_OF_INERTIA);
        ball.setAngularVelocity(ball.angularVelocity().add(deltaOmega));
    }

    private static Vec3 closestPointOnSegment(Vec3 point, Vec3 start, Vec3 finish) {
        Vec3 span = finish.subtract(start);
        double lengthSquared = span.lengthSquared();
        if (lengthSquared < 1.0e-18) {
            return start;
        }
        double t = point.subtract(start).dot(span) / lengthSquared;
        t = Math.max(0.0, Math.min(1.0, t));
        return start.add(span.scale(t));
    }

    private static void resolveExteriorSideNet(
            BallState ball, ArenaCollisionMesh mesh, GoalEnd end, GoalFrame goal, List<CollisionEvent> events) {
        if (ball.inNet()) {
            return;
        }
        Vec3 position = ball.position();
        double line = mesh.goalLineZ(end);
        double sign = mesh.outwardSign(end);
        double depthCoord = sign * (position.z() - line);
        if (depthCoord < 0.0 || depthCoord > goal.depthMetres()) {
            return;
        }
        if (position.y() < 0.0 || position.y() - PhysicsConstants.RADIUS_M >= goal.heightMetres()) {
            return;
        }
        double side = goal.halfWidth();
        boolean hit = false;
        if (position.x() > side && position.x() < side + PhysicsConstants.RADIUS_M && ball.velocity().x() < 0.0) {
            ball.setPosition(position.withX(side + PhysicsConstants.RADIUS_M));
            bounceWall(ball, new Vec3(1.0, 0.0, 0.0), PhysicsConstants.SIDE_NET_RESTITUTION);
            hit = true;
        } else if (position.x() < -side
                && position.x() > -side - PhysicsConstants.RADIUS_M
                && ball.velocity().x() > 0.0) {
            ball.setPosition(ball.position().withX(-side - PhysicsConstants.RADIUS_M));
            bounceWall(ball, new Vec3(-1.0, 0.0, 0.0), PhysicsConstants.SIDE_NET_RESTITUTION);
            hit = true;
        }
        if (hit) {
            events.add(CollisionEvent.atGoal(CollisionKind.SIDE_NET, end));
        }
    }

    private static void resolveInteriorNet(
            BallState ball,
            ArenaCollisionMesh mesh,
            GoalEnd end,
            GoalFrame goal,
            IntegratorSettings settings,
            double dt,
            List<CollisionEvent> events) {
        Vec3 position = ball.position();
        double line = mesh.goalLineZ(end);
        double sign = mesh.outwardSign(end);
        double depthCoord = sign * (position.z() - line);
        boolean inside = depthCoord > 0.0
                && depthCoord < goal.depthMetres() + PhysicsConstants.RADIUS_M
                && Math.abs(position.x()) <= goal.halfWidth() + PhysicsConstants.RADIUS_M
                && position.y() < goal.heightMetres() + goal.postRadiusMetres() + PhysicsConstants.RADIUS_M;
        if (!ball.inNet()
                && inside
                && Math.abs(position.x()) <= goal.halfWidth() + PhysicsConstants.RADIUS_M
                && position.y() - PhysicsConstants.RADIUS_M < goal.heightMetres()
                && depthCoord > 0.0) {
            ball.setInNet(true);
            ball.setNetGoal(end);
            ball.setNetEntryY(position.y());
        }
        if (!ball.inNet() || ball.netGoal() != end) {
            return;
        }
        if (depthCoord <= 0.0) {
            ball.setInNet(false);
            ball.setNetGoal(null);
            return;
        }
        Vec3 velocity = ball.velocity().scale(settings.netVelocityRetention());
        // A ball whose trailing edge is still on the line must not be sucked in.
        // The spring engages only after the whole ball has crossed.
        if (GoalLineDetector.trailingEdgeBeyondLine(depthCoord)) {
            Vec3 rest = new Vec3(
                    clamp(
                            position.x(),
                            -goal.halfWidth() + PhysicsConstants.RADIUS_M,
                            goal.halfWidth() - PhysicsConstants.RADIUS_M),
                    clamp(
                            ball.netEntryY(),
                            PhysicsConstants.RADIUS_M,
                            goal.heightMetres() - PhysicsConstants.RADIUS_M),
                    line + sign * PhysicsConstants.NET_REST_BEHIND_LINE_M);
            velocity = velocity.add(rest.subtract(position).scale(PhysicsConstants.NET_SPRING * dt));
        }
        ball.setVelocity(velocity);
        position = ball.position();
        double back = goal.depthMetres() - PhysicsConstants.RADIUS_M;
        depthCoord = sign * (position.z() - line);
        if (depthCoord > back) {
            ball.setPosition(position.withZ(line + sign * back));
            Vec3 current = ball.velocity();
            if (sign * current.z() > 0.0) {
                ball.setVelocity(current.withZ(0.0));
            }
        }
        position = ball.position();
        double inner = goal.halfWidth() - PhysicsConstants.RADIUS_M;
        if (position.x() > inner) {
            ball.setPosition(position.withX(inner));
            if (ball.velocity().x() > 0.0) {
                ball.setVelocity(ball.velocity().withX(0.0));
            }
        } else if (position.x() < -inner) {
            ball.setPosition(ball.position().withX(-inner));
            if (ball.velocity().x() < 0.0) {
                ball.setVelocity(ball.velocity().withX(0.0));
            }
        }
        events.add(CollisionEvent.atGoal(CollisionKind.NET, end));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
