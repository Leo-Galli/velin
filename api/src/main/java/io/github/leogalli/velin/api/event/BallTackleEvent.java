package io.github.leogalli.velin.api.event;

import io.github.leogalli.velin.api.ball.BallSnapshot;
import io.github.leogalli.velin.api.match.MatchId;
import java.util.Objects;
import java.util.Optional;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Fired when a standing or sliding tackle wins or contests the ball.
 *
 * <p>This event is cancellable. Cancelling it prevents the tackle from taking
 * the ball. Listeners receive an immutable ball snapshot and must not retain
 * live internal match objects.
 */
public final class BallTackleEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player tackler;
    private final Optional<Player> victim;
    private final MatchId matchId;
    private final TackleType tackleType;
    private final BallSnapshot ball;
    private boolean cancelled;

    /**
     * Creates a ball-tackle event.
     *
     * @param tackler tackling player
     * @param victim player being tackled, if one is identified
     * @param matchId match identity
     * @param tackleType standing or sliding
     * @param ball ball snapshot at the tackle
     */
    public BallTackleEvent(
            Player tackler,
            Optional<Player> victim,
            MatchId matchId,
            TackleType tackleType,
            BallSnapshot ball) {
        this.tackler = Objects.requireNonNull(tackler, "tackler");
        this.victim = Objects.requireNonNull(victim, "victim");
        this.matchId = Objects.requireNonNull(matchId, "matchId");
        this.tackleType = Objects.requireNonNull(tackleType, "tackleType");
        this.ball = Objects.requireNonNull(ball, "ball");
    }

    /**
     * Player attempting the tackle.
     *
     * @return the tackler
     */
    public Player tackler() {
        return tackler;
    }

    /**
     * Player being tackled, if identified.
     *
     * @return the victim
     */
    public Optional<Player> victim() {
        return victim;
    }

    /**
     * Match in which the tackle occurs.
     *
     * @return the match identity
     */
    public MatchId matchId() {
        return matchId;
    }

    /**
     * Standing or sliding tackle.
     *
     * @return the tackle type
     */
    public TackleType tackleType() {
        return tackleType;
    }

    /**
     * Ball snapshot at the tackle.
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
