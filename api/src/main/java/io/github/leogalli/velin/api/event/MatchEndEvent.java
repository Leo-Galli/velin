package io.github.leogalli.velin.api.event;

import io.github.leogalli.velin.api.match.MatchEndReason;
import io.github.leogalli.velin.api.match.MatchSnapshot;
import java.util.Objects;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Fired when a match reaches full time or abandonment.
 *
 * <p>This event is not cancellable. Listeners receive an immutable
 * {@link MatchSnapshot} and must not retain live internal match objects.
 */
public final class MatchEndEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final MatchSnapshot match;
    private final MatchEndReason reason;

    /**
     * Creates a match-end event.
     *
     * @param match immutable match snapshot
     * @param reason why the match ended
     */
    public MatchEndEvent(MatchSnapshot match, MatchEndReason reason) {
        this.match = Objects.requireNonNull(match, "match");
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    /**
     * Match snapshot captured at the end of the match.
     *
     * @return the match snapshot
     */
    public MatchSnapshot match() {
        return match;
    }

    /**
     * Why the match ended.
     *
     * @return the end reason
     */
    public MatchEndReason reason() {
        return reason;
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
