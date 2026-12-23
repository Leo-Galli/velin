package io.github.leogalli.velin.api.event;

import io.github.leogalli.velin.api.ball.BallSnapshot;
import io.github.leogalli.velin.api.match.MatchSnapshot;
import io.github.leogalli.velin.api.match.TeamSide;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Fired after the full ball has crossed the goal line in the goal mouth and
 * before the score is incremented.
 *
 * <p>This event is cancellable. Cancelling it prevents the score increment.
 * Listeners receive immutable snapshots and must not retain live internal match
 * objects.
 */
public final class GoalScoredEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final MatchSnapshot match;
    private final TeamSide scoringTeam;
    private final UUID scorerId;
    private final Optional<UUID> assisterId;
    private final BallSnapshot ball;
    private boolean cancelled;

    /**
     * Creates a goal-scored event.
     *
     * @param match immutable match snapshot
     * @param scoringTeam team awarded the goal
     * @param scorerId last attacking touch, or the own-goal player
     * @param assisterId assisting player, if any
     * @param ball ball snapshot at the goal-line crossing
     */
    public GoalScoredEvent(
            MatchSnapshot match,
            TeamSide scoringTeam,
            UUID scorerId,
            Optional<UUID> assisterId,
            BallSnapshot ball) {
        this.match = Objects.requireNonNull(match, "match");
        this.scoringTeam = Objects.requireNonNull(scoringTeam, "scoringTeam");
        this.scorerId = Objects.requireNonNull(scorerId, "scorerId");
        this.assisterId = Objects.requireNonNull(assisterId, "assisterId");
        this.ball = Objects.requireNonNull(ball, "ball");
    }

    /**
     * Match snapshot captured at the goal.
     *
     * @return the match snapshot
     */
    public MatchSnapshot match() {
        return match;
    }

    /**
     * Team awarded the goal.
     *
     * @return the scoring team
     */
    public TeamSide scoringTeam() {
        return scoringTeam;
    }

    /**
     * Player credited with the goal.
     *
     * @return the scorer UUID
     */
    public UUID scorerId() {
        return scorerId;
    }

    /**
     * Assisting player, if one exists.
     *
     * @return the assister UUID
     */
    public Optional<UUID> assisterId() {
        return assisterId;
    }

    /**
     * Ball snapshot at the moment the whole ball crossed the line.
     *
     * @return the ball snapshot
     */
    public BallSnapshot ball() {
        return ball;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    /**
     * Bukkit handler list for this event type.
     *
     * @return the shared handler list
     */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
