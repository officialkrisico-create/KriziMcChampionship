package nl.kmc.kmccore.scoring;

import java.util.List;
import java.util.UUID;

/**
 * The arithmetic of the points, without a server or a database: what an award is worth after every factor. {@code PointsManager} is the
 * only one that books points, and it asks here how many. The order is fixed: round multiplier, share of the series, game scale, comeback.
 */
public final class PointRules {

    private PointRules() { }

    /** What one award comes to: {@code scaled} before and {@code credited} after the comeback bonus. */
    public record Sum(int scaled, int credited) {
        public int comeback() { return credited - scaled; }
    }

    /**
     * @param base        the plain points
     * @param multiplier  of the round (1 for a flat award)
     * @param seriesShare 1 / rounds when the game is played as a series
     * @param gameScale   the balance factor of the game
     * @param comeback    the bonus factor of the last team, 1 for everybody else
     */
    public static Sum award(int base, double multiplier, double seriesShare, double gameScale, double comeback) {
        if (base <= 0) return new Sum(0, 0);
        int n = (int) Math.round(base * multiplier);
        if (n <= 0) return new Sum(0, 0);
        n = factor(n, seriesShare);
        n = factor(n, gameScale);
        return new Sum(n, factor(n, comeback));
    }

    /** A factor never makes an award disappear; a factor of 0 or less means "not set". */
    private static int factor(int n, double f) {
        return f <= 0 || f == 1.0 ? n : Math.max(1, (int) Math.round(n * f));
    }

    /** The comeback factor for a team: only the last team, and only when the leader is at least {@code minGap} ahead. */
    public static double comeback(String team, List<String> bestFirst, int leaderPoints, int lastPoints, int minGap, double bonus) {
        if (team == null || bestFirst.size() < 2 || !team.equals(bestFirst.get(bestFirst.size() - 1))) return 1.0;
        return leaderPoints - lastPoints < minGap ? 1.0 : bonus;
    }

    /** What really comes off when {@code amount} is taken away from {@code have}: a total never drops below zero. */
    public static int removable(int have, int amount) { return Math.max(0, Math.min(have, amount)); }

    // ── Keys for the guard against double awards ──────────────────────────────

    public static String placementKey(String gameId, int seriesRound, UUID player) { return "place/" + gameId + "/" + seriesRound + "/" + player; }

    public static String teamPlacementKey(String gameId, int seriesRound, String team) { return "team/" + gameId + "/" + seriesRound + "/" + team; }

    public static String killKey(UUID killer, UUID victim) { return "kill/" + killer + "/" + victim; }
}
