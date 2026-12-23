package io.github.leogalli.velin.api.event;

import io.github.leogalli.velin.api.ball.BallSnapshot;
import io.github.leogalli.velin.api.geom.Vector3;
import io.github.leogalli.velin.api.match.MatchId;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Fired when a player kick, header, volley, punt, or throw impulse is about to apply.
 *
 * <p>This event is cancellable. Cancelling it prevents the impulse. Listeners
 * receive an immutable ball snapshot and must not retain live internal match
 * objects.
 */
public final class BallKickEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final MatchId matchId;
    private final KickType kickType;
    private final Vector3 impulse;
    private final Vector3 spin;
    private final BallSnapshot ball;
    private boolean cancelled;

    /**
     * Creates a ball-kick event.
     *
     * @param player kicking player
     * @param matchId match identity
     * @param kickType contact type
     * @param impulse linear impulse about to apply
     * @param spin angular impulse about to apply
     * @param ball ball snapshot before the impulse
     */
    public BallKickEvent(
            Player player,
            MatchId matchId,
            KickType kickType,
            Vector3 impulse,
            Vector3 spin,
            BallSnapshot ball) {
        this.player = Objects.requireNonNull(player, "player");
        this.matchId = Objects.requireNonNull(matchId, "matchId");
        this.kickType = Objects.requireNonNull(kickType, "kickType");
        this.impulse = Objects.requireNonNull(impulse, "impulse");
        this.spin = Objects.requireNonNull(spin, "spin");
        this.ball = Objects.requireNonNull(ball, "ball");
    }

    /**
     * Player applying the contact.
     *
     * @return the player
     */
    public Player player() {
        return player;
    }

    /**
     * Match in which the contact occurs.
     *
     * @return the match identity
     */
    public MatchId matchId() {
        return matchId;
    }

    /**
     * Contact type.
     *
     * @return the kick type
     */
    public KickType kickType() {
        return kickType;
    }

    /**
     * Linear impulse about to apply.
     *
     * @return the impulse
     */
    public Vector3 impulse() {
        return impulse;
    }

    /**
     * Angular impulse about to apply.
     *
     * @return the spin
     */
    public Vector3 spin() {
        return spin;
    }

    /**
     * Ball snapshot before the impulse.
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
