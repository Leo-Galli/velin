package io.github.leogalli.velin.api.event;

import io.github.leogalli.velin.api.ball.BallSnapshot;
import io.github.leogalli.velin.api.match.MatchId;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Fired when a goalkeeper catch, parry, or dive contact prevents a goal-bound ball.
 *
 * <p>This event is not cancellable. Listeners receive an immutable ball snapshot
 * and must not retain live internal match objects.
 */
public final class GoalkeeperSaveEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player goalkeeper;
    private final MatchId matchId;
    private final SaveType saveType;
    private final BallSnapshot ball;

    /**
     * Creates a goalkeeper-save event.
     *
     * @param goalkeeper saving goalkeeper
     * @param matchId match identity
     * @param saveType catch, parry, or dive
     * @param ball ball snapshot at the save
     */
    public GoalkeeperSaveEvent(Player goalkeeper, MatchId matchId, SaveType saveType, BallSnapshot ball) {
        this.goalkeeper = Objects.requireNonNull(goalkeeper, "goalkeeper");
        this.matchId = Objects.requireNonNull(matchId, "matchId");
        this.saveType = Objects.requireNonNull(saveType, "saveType");
        this.ball = Objects.requireNonNull(ball, "ball");
    }

    /**
     * Goalkeeper who made the save.
     *
     * @return the goalkeeper
     */
    public Player goalkeeper() {
        return goalkeeper;
    }

    /**
     * Match in which the save occurs.
     *
     * @return the match identity
     */
    public MatchId matchId() {
        return matchId;
    }

    /**
     * Catch, parry, or dive.
     *
     * @return the save type
     */
    public SaveType saveType() {
        return saveType;
    }

    /**
     * Ball snapshot at the save.
     *
     * @return the ball snapshot
     */
    public BallSnapshot ball() {
        return ball;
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
