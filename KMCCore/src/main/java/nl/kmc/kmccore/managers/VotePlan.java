package nl.kmc.kmccore.managers;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The rules for which games are offered in a vote and who may vote, without any server: a handful of random games at every choice moment,
 * all games for the very last choice, and in some rounds only the weakest team picks. Unit-testable.
 */
public final class VotePlan {

    private VotePlan() { }

    /**
     * The games to vote on: all of {@code available} when {@code all} is set or when there are not more than {@code count}; else {@code count}
     * different ones at random (every choice moment draws again, so the options differ).
     */
    public static <T> List<T> options(List<T> available, int count, boolean all, Random rnd) {
        List<T> out = new ArrayList<>(available);
        if (all || count <= 0 || out.size() <= count) {
            java.util.Collections.shuffle(out, rnd);
            return out;
        }
        java.util.Collections.shuffle(out, rnd);
        return new ArrayList<>(out.subList(0, count));
    }

    /**
     * The games that can come next: the unplayed ones with a finished arena; when there are none, any game with a finished arena (it is
     * played again). Only when no game at all is ready does the list ignore the arenas, so that the usual "nothing is set up" message follows.
     */
    public static <T> List<T> playable(List<T> unplayed, List<T> enabled, java.util.function.Predicate<T> ready) {
        List<T> out = unplayed.stream().filter(ready).toList();
        if (out.isEmpty()) out = enabled.stream().filter(ready).toList();
        if (out.isEmpty()) out = unplayed.isEmpty() ? enabled : unplayed;
        return new ArrayList<>(out);
    }

    /** True when {@code round} (1-based) is one of the rounds in which the weakest team picks the next game. */
    public static boolean weakestPicks(int round, List<Integer> rounds) {
        return rounds != null && rounds.contains(round);
    }

    /**
     * The team that picks: the last team in the standings that has at least one player online; null when fewer than two teams are in the
     * standings or nobody of the last teams is online (then everybody votes as usual).
     *
     * @param standingsBestFirst team ids, best first
     * @param online             team ids that have at least one player online
     */
    public static String weakestOnlineTeam(List<String> standingsBestFirst, java.util.Set<String> online) {
        if (standingsBestFirst == null || standingsBestFirst.size() < 2) return null;
        for (int i = standingsBestFirst.size() - 1; i >= 0; i--) {
            String t = standingsBestFirst.get(i);
            if (online.contains(t)) return t;
        }
        return null;
    }

    /** The choice for game number {@code gamesPlayed + 1} is the last one of the regular part when that game is the last of {@code totalGames}. */
    public static boolean isLastChoice(int gamesPlayed, int totalGames) {
        return totalGames > 0 && gamesPlayed + 1 >= totalGames;
    }
}
