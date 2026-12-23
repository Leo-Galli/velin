package io.github.leogalli.velin.physics;

/**
 * Whole-ball goal-line and boundary tests in the local pitch frame.
 *
 * <p>Signed distance {@code dCentre} is measured from the ball centre to the
 * goal-line plane, positive into the net. The trailing edge sits at
 * {@code dCentre - radius}. IFAB Law 10 requires the whole ball to cross, so a
 * trailing edge exactly on the line is not a goal.
 */
public final class GoalLineDetector {

    private GoalLineDetector() {
    }

    /**
     * Signed centre distance to a goal line, positive into the net.
     *
     * @param localCentre ball centre in the local frame, surface at {@code y = 0}
     * @param mesh arena mesh
     * @param end goal end
     * @return signed distance in metres
     */
    public static double signedDistance(Vec3 localCentre, ArenaCollisionMesh mesh, GoalEnd end) {
        return mesh.outwardSign(end) * (localCentre.z() - mesh.goalLineZ(end));
    }

    /**
     * {@code true} when the trailing edge is strictly beyond the goal line.
     *
     * @param dCentre signed centre distance
     * @return whole-ball crossing flag
     */
    public static boolean trailingEdgeBeyondLine(double dCentre) {
        return dCentre > PhysicsConstants.RADIUS_M + PhysicsConstants.GOAL_LINE_EPSILON_M;
    }

    /**
     * {@code true} when the trailing edge has not yet passed the line.
     *
     * @param dCentre signed centre distance
     * @return {@code true} while the ball is still on the field side or on the line
     */
    public static boolean trailingEdgeNotBeyondLine(double dCentre) {
        return !trailingEdgeBeyondLine(dCentre);
    }

    /**
     * Evaluates a swept sub-step against one goal.
     *
     * @param previousLocal centre at the start of the sub-step
     * @param currentLocal centre after integration and collisions
     * @param mesh arena mesh
     * @param end goal end
     * @return goal, out on the goal line, or in play
     */
    public static PlayOutcome evaluateGoalCrossing(
            Vec3 previousLocal, Vec3 currentLocal, ArenaCollisionMesh mesh, GoalEnd end) {
        GoalFrame goal = mesh.goal(end);
        if (goal == null) {
            return evaluateOpenGoalLine(previousLocal, currentLocal, mesh, end);
        }
        double previous = signedDistance(previousLocal, mesh, end);
        double current = signedDistance(currentLocal, mesh, end);
        if (!trailingEdgeNotBeyondLine(previous) || !trailingEdgeBeyondLine(current)) {
            return PlayOutcome.IN_PLAY;
        }
        Vec3 crossing = interpolateToDistance(previousLocal, currentLocal, previous, current, PhysicsConstants.RADIUS_M);
        if (isLegalGoalMouth(crossing, goal)) {
            return PlayOutcome.GOAL;
        }
        return PlayOutcome.OUT_GOAL_LINE;
    }

    /**
     * Touchline whole-ball test. The ball is out when the centre lies beyond the
     * touchline by at least one radius.
     *
     * @param previousLocal start centre
     * @param currentLocal end centre
     * @param mesh arena mesh
     * @return out or in play
     */
    public static PlayOutcome evaluateTouchline(Vec3 previousLocal, Vec3 currentLocal, ArenaCollisionMesh mesh) {
        double limit = mesh.halfWidth() + PhysicsConstants.RADIUS_M;
        double previous = Math.abs(previousLocal.x());
        double current = Math.abs(currentLocal.x());
        if (previous < limit - PhysicsConstants.GOAL_LINE_EPSILON_M
                && current >= limit - PhysicsConstants.GOAL_LINE_EPSILON_M) {
            return PlayOutcome.OUT_TOUCHLINE;
        }
        return PlayOutcome.IN_PLAY;
    }

    /**
     * Horizontal mouth, ground, and crossbar tests at a crossing point.
     *
     * @param localCentre ball centre
     * @param goal goal frame
     * @return {@code true} when the whole ball is inside the mouth and under the bar
     */
    public static boolean isLegalGoalMouth(Vec3 localCentre, GoalFrame goal) {
        if (Math.abs(localCentre.x()) > goal.halfWidth() + PhysicsConstants.MOUTH_SLACK_M) {
            return false;
        }
        if (localCentre.y() - PhysicsConstants.RADIUS_M < -PhysicsConstants.GOAL_GROUND_SLACK_M) {
            return false;
        }
        // The ball is under the bar only while its top remains below the underside.
        return localCentre.y() - PhysicsConstants.RADIUS_M < goal.heightMetres();
    }

    private static PlayOutcome evaluateOpenGoalLine(
            Vec3 previousLocal, Vec3 currentLocal, ArenaCollisionMesh mesh, GoalEnd end) {
        double previous = signedDistance(previousLocal, mesh, end);
        double current = signedDistance(currentLocal, mesh, end);
        if (trailingEdgeNotBeyondLine(previous) && trailingEdgeBeyondLine(current)) {
            return PlayOutcome.OUT_GOAL_LINE;
        }
        return PlayOutcome.IN_PLAY;
    }

    private static Vec3 interpolateToDistance(
            Vec3 previous, Vec3 current, double previousDistance, double currentDistance, double target) {
        double span = currentDistance - previousDistance;
        if (Math.abs(span) < 1.0e-15) {
            return current;
        }
        double t = (target - previousDistance) / span;
        t = Math.max(0.0, Math.min(1.0, t));
        return previous.add(current.subtract(previous).scale(t));
    }
}
