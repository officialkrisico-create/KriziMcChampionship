package nl.kmc.skywars.models;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A supply contract: the same task for every team at the same moment. The first team to finish gets the big delivery,
 * the others that finish before the time is up a small one.
 */
public final class Contract {

    public enum Type {
        /** Eliminate players. */ KILL,
        /** Open chests that are not on a team island. */ LOOT,
        /** Seconds with somebody of the team on the middle island. */ HOLD,
        /** Set foot on islands of other teams. */ VISIT,
        /** Place blocks. */ BUILD;

        public static Type parse(String s) {
            for (Type t : values()) if (t.name().equalsIgnoreCase(s)) return t;
            return null;
        }
    }

    private final Type type;
    private final int target;
    private int secondsLeft;
    private final Map<String, Integer> progress = new HashMap<>();
    private final Set<String> counted = new HashSet<>();
    private final List<String> finished = new ArrayList<>();

    public Contract(Type type, int target, int seconds) {
        this.type = type;
        this.target = Math.max(1, target);
        this.secondsLeft = seconds;
    }

    public Type type() { return type; }
    public int target() { return target; }
    public int secondsLeft() { return secondsLeft; }
    public int progress(String team) { return Math.min(target, progress.getOrDefault(team, 0)); }
    public boolean finished(String team) { return finished.contains(team); }

    /** One second passes. @return false when the time is up */
    public boolean second() { return --secondsLeft > 0; }

    /**
     * Counts one step for a team.
     *
     * @param unique what was done (a chest, an island); the same thing counts once per team. Null = always counts
     * @return the place of the team when this step finishes the contract (1 = first), otherwise 0
     */
    public int step(String team, String unique) {
        if (secondsLeft <= 0 || finished.contains(team)) return 0;
        if (unique != null && !counted.add(team + "|" + unique)) return 0;
        if (progress.merge(team, 1, Integer::sum) < target) return 0;
        finished.add(team);
        return finished.size();
    }
}
