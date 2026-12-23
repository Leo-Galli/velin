package io.github.leogalli.velin.api.event;

import io.github.leogalli.velin.api.match.MatchSnapshot;
import java.util.Objects;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Fired when a match leaves countdown and is about to start.
 *
 * <p>This event is cancellable. Cancelling it keeps the match from locking
 * kickoff. Listeners receive an immutable {@link MatchSnapshot} and must not
 * retain live internal match objects.
 */
public final class MatchStartEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final MatchSnapshot match;
    private boolean cancelled;

    /**
     * Creates a match-start event.
     *
     * @param match immutable match snapshot
     */
    public MatchStartEvent(MatchSnapshot match) {
        this.match = Objects.requireNonNull(match, "match");
    }

    /**
     * Match snapshot captured before kickoff lock.
     *
     * @return the match snapshot
     */
    public MatchSnapshot match() {
        return match;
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
