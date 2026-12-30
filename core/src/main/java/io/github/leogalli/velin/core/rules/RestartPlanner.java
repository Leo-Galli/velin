package io.github.leogalli.velin.core.rules;

import io.github.leogalli.velin.api.match.TeamSide;
import io.github.leogalli.velin.core.arena.Arena;
import io.github.leogalli.velin.core.arena.ArenaMarkings;
import io.github.leogalli.velin.core.arena.ArenaPoint;
import io.github.leogalli.velin.core.arena.AxisBox;
import io.github.leogalli.velin.core.arena.GoalEnd;
import io.github.leogalli.velin.core.arena.LocalFrame;
import io.github.leogalli.velin.physics.PhysicsConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Computes legal restart placement from arena geometry and the Laws of the Game.
 *
 * <p>All output spots are local ball-centre positions. A ball resting on the
 * ground uses the ball radius as its centre height.
 */
public final class RestartPlanner {

    /** Throw-in release height for the ball centre in metres. */
    public static final double THROW_IN_HEIGHT_METRES = 1.6;

    /** Goal-kick distance from the goal line into the field in metres. */
    public static final double GOAL_KICK_INSET_METRES = 1.0;

    private static final double EPSILON = 1.0e-9;

    private RestartPlanner() {
    }

    /**
     * Opposite team side.
     *
     * @param side team side
     * @return the other side
     */
    public static TeamSide opposite(TeamSide side) {
        Objects.requireNonNull(side, "side");
        return side == TeamSide.TEAM_A ? TeamSide.TEAM_B : TeamSide.TEAM_A;
    }

    /**
     * Kickoff placement on the centre spot.
     *
     * @param arena arena geometry
     * @param takingTeam team taking the kickoff
     * @param settings rules settings
     * @return restart plan
     */
    public static RestartPlan kickoff(Arena arena, TeamSide takingTeam, RulesSettings settings) {
        Objects.requireNonNull(arena, "arena");
        Objects.requireNonNull(settings, "settings");
        LocalFrame frame = new LocalFrame(arena.pitch());
        ArenaPoint local = frame.toLocal(arena.markings().centreSpot());
        PitchPoint spot = new PitchPoint(local.x(), PhysicsConstants.RADIUS_M, local.z());
        return new RestartPlan(
                RestartType.KICKOFF,
                takingTeam,
                spot,
                settings.opponentPushDistanceMetres(),
                RefereeCue.KICKOFF);
    }

    /**
     * Throw-in placement awarded to the opponents of the team that last touched
     * the ball before it crossed the touchline.
     *
     * @param arena arena geometry
     * @param lastTouchTeam team that last touched the ball
     * @param exitPoint local crossing point
     * @param settings rules settings
     * @return restart plan
     */
    public static RestartPlan fromTouchline(
            Arena arena, TeamSide lastTouchTeam, PitchPoint exitPoint, RulesSettings settings) {
        Objects.requireNonNull(arena, "arena");
        Objects.requireNonNull(lastTouchTeam, "lastTouchTeam");
        Objects.requireNonNull(exitPoint, "exitPoint");
        Objects.requireNonNull(settings, "settings");
        double halfWidth = arena.pitch().halfWidth();
        double halfLength = arena.pitch().halfLength();
        double x = exitPoint.x() >= 0.0 ? halfWidth : -halfWidth;
        double z = clamp(exitPoint.z(), -halfLength, halfLength);
        PitchPoint spot = new PitchPoint(x, THROW_IN_HEIGHT_METRES, z);
        return new RestartPlan(
                RestartType.THROW_IN,
                opposite(lastTouchTeam),
                spot,
                settings.opponentPushDistanceMetres(),
                RefereeCue.RESTART);
    }

    /**
     * Goal-line restart selection outside the goal mouth.
     *
     * <p>If the defending team last touched the ball the attacking team gets a
     * corner kick at the nearest corner arc. If the attacking team last touched
     * it the defending team gets a goal kick inside the goal area on the side
     * nearer the exit.
     *
     * @param arena arena geometry
     * @param end goal line that was crossed
     * @param lastTouchTeam team that last touched the ball
     * @param exitPoint local crossing point
     * @param defendingTeam team defending that goal line
     * @param settings rules settings
     * @return restart plan
     */
    public static RestartPlan fromGoalLine(
            Arena arena,
            GoalEnd end,
            TeamSide lastTouchTeam,
            PitchPoint exitPoint,
            TeamSide defendingTeam,
            RulesSettings settings) {
        Objects.requireNonNull(arena, "arena");
        Objects.requireNonNull(end, "end");
        Objects.requireNonNull(lastTouchTeam, "lastTouchTeam");
        Objects.requireNonNull(exitPoint, "exitPoint");
        Objects.requireNonNull(defendingTeam, "defendingTeam");
        Objects.requireNonNull(settings, "settings");
        if (lastTouchTeam == defendingTeam) {
            PitchPoint corner = nearestCorner(arena, exitPoint);
            PitchPoint spot = new PitchPoint(corner.x(), PhysicsConstants.RADIUS_M, corner.z());
            return new RestartPlan(
                    RestartType.CORNER_KICK,
                    opposite(defendingTeam),
                    spot,
                    settings.opponentPushDistanceMetres(),
                    RefereeCue.RESTART);
        }
        LocalFrame frame = new LocalFrame(arena.pitch());
        double goalLineZ = frame.goalLineZ(end);
        double inwardSign = -frame.outwardSign(end);
        LocalBox area = localBox(frame, goalArea(arena.markings(), end));
        double x = clamp(exitPoint.x(), area.minX, area.maxX);
        double desiredZ = goalLineZ + inwardSign * GOAL_KICK_INSET_METRES;
        double z = clamp(desiredZ, area.minZ, area.maxZ);
        PitchPoint spot = new PitchPoint(x, PhysicsConstants.RADIUS_M, z);
        return new RestartPlan(
                RestartType.GOAL_KICK,
                defendingTeam,
                spot,
                settings.opponentPushDistanceMetres(),
                RefereeCue.RESTART);
    }

    /**
     * Penalty kick placement on the penalty mark in front of the given goal.
     *
     * @param arena arena geometry
     * @param end goal end defended by the offending team
     * @param takingTeam team awarded the penalty
     * @param settings rules settings
     * @return restart plan
     */
    public static RestartPlan penalty(Arena arena, GoalEnd end, TeamSide takingTeam, RulesSettings settings) {
        Objects.requireNonNull(arena, "arena");
        Objects.requireNonNull(end, "end");
        Objects.requireNonNull(settings, "settings");
        ArenaPoint mark = end == GoalEnd.NEGATIVE_Z
                ? arena.markings().negativeZPenaltyMark()
                : arena.markings().positiveZPenaltyMark();
        LocalFrame frame = new LocalFrame(arena.pitch());
        ArenaPoint local = frame.toLocal(mark);
        PitchPoint spot = new PitchPoint(local.x(), PhysicsConstants.RADIUS_M, local.z());
        return new RestartPlan(
                RestartType.PENALTY_KICK,
                takingTeam,
                spot,
                settings.opponentPushDistanceMetres(),
                RefereeCue.RESTART);
    }

    /**
     * Free kick at a local spot clamped inside the pitch rectangle.
     *
     * @param arena arena geometry
     * @param spot local offence spot
     * @param takingTeam team awarded the free kick
     * @param settings rules settings
     * @param indirect {@code true} for an indirect free kick
     * @return restart plan
     */
    public static RestartPlan freeKick(
            Arena arena, PitchPoint spot, TeamSide takingTeam, RulesSettings settings, boolean indirect) {
        Objects.requireNonNull(arena, "arena");
        Objects.requireNonNull(spot, "spot");
        Objects.requireNonNull(settings, "settings");
        double halfWidth = arena.pitch().halfWidth();
        double halfLength = arena.pitch().halfLength();
        PitchPoint placed = new PitchPoint(
                clamp(spot.x(), -halfWidth, halfWidth),
                PhysicsConstants.RADIUS_M,
                clamp(spot.z(), -halfLength, halfLength));
        return new RestartPlan(
                indirect ? RestartType.INDIRECT_FREE_KICK : RestartType.DIRECT_FREE_KICK,
                takingTeam,
                placed,
                settings.opponentPushDistanceMetres(),
                RefereeCue.RESTART);
    }

    /**
     * Pushes opponents who stand too close to the ball back to the legal
     * distance along the horizontal vector from the ball.
     *
     * @param ballSpot local ball position
     * @param opponents local opponent positions
     * @param requiredDistance minimum distance in metres
     * @return adjusted opponent positions in input order
     */
    public static List<PitchPoint> pushBack(PitchPoint ballSpot, List<PitchPoint> opponents, double requiredDistance) {
        Objects.requireNonNull(ballSpot, "ballSpot");
        Objects.requireNonNull(opponents, "opponents");
        if (!Double.isFinite(requiredDistance) || requiredDistance < 0.0) {
            throw new IllegalArgumentException("requiredDistance must be finite and not negative");
        }
        List<PitchPoint> adjusted = new ArrayList<>(opponents.size());
        for (PitchPoint opponent : opponents) {
            Objects.requireNonNull(opponent, "opponent");
            double dx = opponent.x() - ballSpot.x();
            double dz = opponent.z() - ballSpot.z();
            double distance = Math.hypot(dx, dz);
            if (distance >= requiredDistance - EPSILON) {
                adjusted.add(opponent);
                continue;
            }
            double unitX;
            double unitZ;
            if (distance < EPSILON) {
                // A player standing on the ball spot is pushed toward +Z, away from the ball.
                unitX = 0.0;
                unitZ = 1.0;
            } else {
                unitX = dx / distance;
                unitZ = dz / distance;
            }
            adjusted.add(new PitchPoint(
                    ballSpot.x() + unitX * requiredDistance,
                    opponent.y(),
                    ballSpot.z() + unitZ * requiredDistance));
        }
        return List.copyOf(adjusted);
    }

    private static PitchPoint nearestCorner(Arena arena, PitchPoint exitPoint) {
        LocalFrame frame = new LocalFrame(arena.pitch());
        PitchPoint best = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (ArenaPoint cornerArc : arena.markings().cornerArcs()) {
            ArenaPoint local = frame.toLocal(cornerArc);
            PitchPoint candidate = new PitchPoint(local.x(), 0.0, local.z());
            double distance = candidate.horizontalDistanceTo(exitPoint);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }
        if (best != null) {
            return best;
        }
        double halfWidth = arena.pitch().halfWidth();
        double halfLength = arena.pitch().halfLength();
        double x = exitPoint.x() >= 0.0 ? halfWidth : -halfWidth;
        double z = exitPoint.z() >= 0.0 ? halfLength : -halfLength;
        return new PitchPoint(x, 0.0, z);
    }

    private static AxisBox goalArea(ArenaMarkings markings, GoalEnd end) {
        return (end == GoalEnd.NEGATIVE_Z ? markings.negativeZGoalArea() : markings.positiveZGoalArea()).ordered();
    }

    private static LocalBox localBox(LocalFrame frame, AxisBox box) {
        double[] worldX = {box.min().x(), box.max().x()};
        double[] worldZ = {box.min().z(), box.max().z()};
        double minX = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double minZ = Double.POSITIVE_INFINITY;
        double maxZ = Double.NEGATIVE_INFINITY;
        for (double x : worldX) {
            for (double z : worldZ) {
                ArenaPoint local = frame.toLocal(new ArenaPoint(x, box.min().y(), z));
                minX = Math.min(minX, local.x());
                maxX = Math.max(maxX, local.x());
                minZ = Math.min(minZ, local.z());
                maxZ = Math.max(maxZ, local.z());
            }
        }
        return new LocalBox(minX, maxX, minZ, maxZ);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private record LocalBox(double minX, double maxX, double minZ, double maxZ) {
    }
}
