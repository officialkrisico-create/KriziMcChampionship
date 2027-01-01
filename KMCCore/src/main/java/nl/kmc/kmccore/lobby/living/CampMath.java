package nl.kmc.kmccore.lobby.living;

/** How far a camp has come and how high a flag hangs, without a server. */
public final class CampMath {

    /** From a fire on the grass (0) to a hut with a watchtower and a golden roof. */
    public static final int TOP = 4;

    private CampMath() { }

    /**
     * Every camp grows along with the tournament and with its own points: the best team has the whole camp around the last game, somebody with
     * half its points gets half as far. {@code best} = the points of the best team now.
     */
    public static int level(int points, int best, int played, int total) {
        if (points <= 0 || best <= 0 || played <= 0) return 0;
        double end = best / (double) played * Math.max(played, total);
        return Math.max(0, Math.min(TOP, (int) Math.floor(points / (end * 0.95) * (TOP + 1))));
    }

    /** How high the flag of number {@code rank} (1 = first) hangs; without points all flags are equally high. */
    public static double flag(int rank, int teams, boolean anyPoints) {
        if (!anyPoints || rank < 1) return 7;
        return 6 + Math.max(0, teams - rank) * 0.9;
    }
}
