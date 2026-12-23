package io.github.leogalli.velin.api.match;

/**
 * Match format and required players per team.
 */
public enum MatchFormat {
    /** One player per team. */
    ONE_V_ONE("1v1", 1),
    /** Two players per team. */
    TWO_V_TWO("2v2", 2),
    /** Three players per team. */
    THREE_V_THREE("3v3", 3),
    /** Five players per team. */
    FIVE_V_FIVE("5v5", 5),
    /** Seven players per team. */
    SEVEN_V_SEVEN("7v7", 7),
    /** Eleven players per team. */
    ELEVEN_V_ELEVEN("11v11", 11),
    /** Instant solo or group training with no clock win condition. */
    FREE_PLAY("free_play", 1);

    private final String id;
    private final int playersPerTeam;

    MatchFormat(String id, int playersPerTeam) {
        this.id = id;
        this.playersPerTeam = playersPerTeam;
    }

    /**
     * Config and command identifier.
     *
     * @return the format id
     */
    public String id() {
        return id;
    }

    /**
     * Minimum players per team. Free-Play reports {@code 1}.
     *
     * @return players per team
     */
    public int playersPerTeam() {
        return playersPerTeam;
    }
}
