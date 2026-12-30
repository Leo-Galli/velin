package io.github.leogalli.velin.core.rules;

import io.github.leogalli.velin.api.match.TeamSide;
import io.github.leogalli.velin.core.arena.Arena;
import io.github.leogalli.velin.core.arena.ArenaPoint;
import java.util.Objects;

/**
 * Legal placement for one restart.
 *
 * @param type restart kind
 * @param takingTeam team awarded the restart
 * @param spot ball centre position in the local pitch frame
 * @param opponentPushDistanceMetres minimum opponent distance in metres
 * @param cue referee cue for the restart
 */
public record RestartPlan(
        RestartType type,
        TeamSide takingTeam,
        PitchPoint spot,
        double opponentPushDistanceMetres,
        RefereeCue cue) {

    /**
     * Validates fields.
     */
    public RestartPlan {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(takingTeam, "takingTeam");
        Objects.requireNonNull(spot, "spot");
        Objects.requireNonNull(cue, "cue");
        if (!Double.isFinite(opponentPushDistanceMetres) || opponentPushDistanceMetres < 0.0) {
            throw new IllegalArgumentException("opponentPushDistanceMetres must be finite and not negative");
        }
    }

    /**
     * Ball spot converted to arena world space.
     *
     * @param arena arena owning the pitch frame
     * @return world point
     */
    public ArenaPoint worldSpot(Arena arena) {
        return spot.toWorld(arena);
    }
}
