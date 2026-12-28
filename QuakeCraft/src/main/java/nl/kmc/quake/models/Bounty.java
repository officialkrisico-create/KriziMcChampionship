package nl.kmc.quake.models;

/**
 * The bounty on a player who is on a killstreak: from {@code minStreak} kills in a row everybody else may claim a reward by killing him or her.
 * The reward grows with the streak. Pure maths, see {@code bounty.*} in config.yml.
 */
public final class Bounty {

    private Bounty() { }

    /** Whether a streak puts a bounty on a player. */
    public static boolean active(int streak, int minStreak) {
        return minStreak > 0 && streak >= minStreak;
    }

    /** The reward for killing a player with this streak: {@code base} at the minimum streak plus {@code perStreak} for every kill above it, at most {@code max}; 0 without a bounty. */
    public static int reward(int streak, int minStreak, int base, int perStreak, int max) {
        if (!active(streak, minStreak)) return 0;
        long r = (long) Math.max(0, base) + (long) Math.max(0, perStreak) * (streak - minStreak);
        return (int) Math.min(Math.max(0, max), r);
    }
}
