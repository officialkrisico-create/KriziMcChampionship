package nl.kmc.game.api.arcade;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The rules of a time-trial race without any Bukkit (Skybound Sprint): how a runner progresses through the mandatory checkpoints,
 * when he may finish, how runners are ranked and what a placement is worth. Everything the world does (regions,
 * launch pads, respawns) sits in the game managers; this class decides what counts.
 */
public final class RaceLogic {

    private RaceLogic() { }

    public enum Reach { OK, ALREADY, OUT_OF_ORDER }

    /** One runner's progress. Time is in game ticks (the game clock stops while the tournament is paused). */
    public static final class Progress {
        public final UUID id;
        private int reached;
        private long lastReachTick;
        private long penaltyTicks;
        private long finishTick = -1;
        private int falls;
        private final Set<String> bonuses = new HashSet<>();
        private final Set<String> shortcuts = new HashSet<>();

        public Progress(UUID id) { this.id = id; }

        /** Mandatory checkpoints are numbered 1..N and have to be reached in that order, each exactly once. */
        public Reach reach(int index, long tick) {
            if (finishTick >= 0) return Reach.ALREADY;
            if (index <= reached) return Reach.ALREADY;
            if (index != reached + 1) return Reach.OUT_OF_ORDER;
            reached = index;
            lastReachTick = tick;
            return Reach.OK;
        }

        public boolean canFinish(int total) { return reached >= total; }

        /** Finishing needs every mandatory checkpoint; a runner finishes once. */
        public boolean finish(long tick, int total) {
            if (finishTick >= 0 || !canFinish(total)) return false;
            finishTick = tick;
            return true;
        }

        public void addPenalty(long ticks) { penaltyTicks += Math.max(0, ticks); }

        public void fell() { falls++; }

        /** Optional bonuses and shortcuts pay only once per runner. */
        public boolean takeBonus(String id) { return bonuses.add(id); }

        public boolean takeShortcut(String id) { return shortcuts.add(id); }

        public int reached() { return reached; }
        public int falls() { return falls; }
        public long penaltyTicks() { return penaltyTicks; }
        public long lastReachTick() { return lastReachTick; }
        public boolean finished() { return finishTick >= 0; }
        public long finishTick() { return finishTick; }
        /** The time that counts: the real time plus the penalties. */
        public long finalTicks() { return finishTick + penaltyTicks; }
        public int bonusCount() { return bonuses.size(); }
        public int shortcutCount() { return shortcuts.size(); }
    }

    /**
     * Finishers first, fastest final time (penalties included) first; then the ones who got furthest, the one who
     * got there first ahead; ties are settled by id so the order never changes between two calls.
     */
    public static List<Progress> rank(List<Progress> all) {
        List<Progress> out = new ArrayList<>(all);
        out.sort(Comparator
                .comparing((Progress p) -> !p.finished())
                .thenComparingLong(p -> p.finished() ? p.finalTicks() : 0L)
                .thenComparing((Progress p) -> -p.reached())
                .thenComparingLong(Progress::lastReachTick)
                .thenComparing(p -> p.id));
        return out;
    }

    /** The place (from 1) of number {@code index} in {@link #rank}: who finished in the same tick shares the place. */
    public static int place(List<Progress> ranked, int index) {
        Progress p = ranked.get(index);
        int i = index;
        while (p.finished() && i > 0 && ranked.get(i - 1).finished() && ranked.get(i - 1).finalTicks() == p.finalTicks()) i--;
        return i + 1;
    }

    /** 320 for first, 10 less per place, never below 0. */
    public static int placementPoints(int place, int first, int step) {
        return Math.max(0, first - Math.max(0, place - 1) * Math.max(0, step));
    }

    /** "m:ss.t" for a time in ticks. */
    public static String clock(long ticks) {
        long t = Math.max(0, ticks);
        long totalSeconds = t / 20;
        return String.format("%d:%02d.%d", totalSeconds / 60, totalSeconds % 60, (t % 20) / 2);
    }
}
