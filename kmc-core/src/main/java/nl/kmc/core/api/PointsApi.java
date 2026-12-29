package nl.kmc.core.api;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Points and placement award surface for game modules. */
public interface PointsApi {

    /**
     * A player did something that pays, see {@link nl.kmc.core.points.PointActions}. During the game this is only collected (and shown); at the end
     * all actions together are converted to a fixed pot, so every game is worth the same.
     *
     * @return the plain points of the action, 0 when it pays nothing
     */
    int action(String gameId, UUID player, String key, int times);

    default int action(String gameId, UUID player, String key) { return action(gameId, player, key, 1); }

    /** A team did something: the points are split over {@code who}. @return the plain points for the whole team */
    int teamAction(String gameId, Collection<UUID> who, String key, int times);

    /** What an action pays, for texts. */
    int worth(String gameId, String key);

    /** What a player earned with actions in the game that is being played. */
    int earnedNow(UUID player);

    /** A new game starts (not a next round of the same one). */
    void beginGame(String gameId);

    /** The order of a round, best first. Not for team games. Every round of the game counts the same. */
    void rankRound(String gameId, List<UUID> bestFirst);

    /** The end order of a team game, best first. */
    void rankTeams(String gameId, List<String> bestFirst);

    /** The game is over: places and actions become points. */
    void settle(String gameId);

    /** Returns the active round multiplier. */
    double getCurrentMultiplier();

    /** Admin: directly set a player's points. */
    void setPoints(UUID uuid, int points);

    /** Admin: directly set a team's points. */
    void setTeamPoints(String teamId, int points);

    /** Admin: adjust points by delta (can be negative). */
    void adjustPoints(UUID uuid, int delta, String reason);

    void adjustTeamPoints(String teamId, int delta, String reason);
}
