package io.github.leogalli.velin.core.match;

import io.github.leogalli.velin.api.match.MatchEndReason;
import io.github.leogalli.velin.api.match.MatchSnapshot;

/**
 * Sink for match lifecycle callbacks handled by the runtime.
 */
public interface MatchEventSink {

    /**
     * Called when a match is about to leave countdown for kickoff.
     *
     * @param match live match
     * @param snapshot immutable snapshot captured before kickoff
     * @return {@code true} when kickoff is allowed; {@code false} keeps the match from locking kickoff
     */
    boolean onMatchStart(ArenaMatch match, MatchSnapshot snapshot);

    /**
     * Called when a match ends or is abandoned.
     *
     * @param match match that ended
     * @param snapshot immutable snapshot captured at the end
     * @param reason why the match ended
     */
    void onMatchEnd(ArenaMatch match, MatchSnapshot snapshot, MatchEndReason reason);

    /**
     * Sink that accepts every start and ignores ends.
     *
     * @return no-op sink
     */
    static MatchEventSink noop() {
        return new MatchEventSink() {
            @Override
            public boolean onMatchStart(ArenaMatch match, MatchSnapshot snapshot) {
                return true;
            }

            @Override
            public void onMatchEnd(ArenaMatch match, MatchSnapshot snapshot, MatchEndReason reason) {
            }
        };
    }
}
