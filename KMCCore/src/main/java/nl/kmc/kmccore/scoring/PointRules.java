package nl.kmc.kmccore.scoring;

import java.util.List;
import java.util.UUID;

/**
 * Small rules around the points, without a server or a database. What a game pays is in {@link PointPlan} and {@link GamePot}.
 */
public final class PointRules {

    private PointRules() { }

    /** The comeback factor for a team: only the last team, and only when the leader is at least {@code minGap} ahead. */
    public static double comeback(String team, List<String> bestFirst, int leaderPoints, int lastPoints, int minGap, double bonus) {
        if (team == null || bestFirst.size() < 2 || !team.equals(bestFirst.get(bestFirst.size() - 1))) return 1.0;
        return leaderPoints - lastPoints < minGap ? 1.0 : bonus;
    }

    /** What really comes off when {@code amount} is taken away from {@code have}: a total never drops below zero. */
    public static int removable(int have, int amount) { return Math.max(0, Math.min(have, amount)); }

    // ── Keys for the guard against double awards ──────────────────────────────

    public static String killKey(UUID killer, UUID victim) { return "kill/" + killer + "/" + victim; }
}
