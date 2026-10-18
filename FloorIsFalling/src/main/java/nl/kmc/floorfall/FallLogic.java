package nl.kmc.floorfall;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.UUID;

/**
 * The arithmetic of Floor Is Falling without any Bukkit: which floor sections collapse together and in what
 * order, when, which level a height belongs to, and who wins a last-survivors round.
 */
public final class FallLogic {

    private FallLogic() { }

    /** A collapsible section as configured: {@code order <= 0} means it never collapses. */
    public record SectionSpec(String id, int order, int level, double extraSeconds) { }

    /** Sections that collapse at the same moment. */
    public record Group(int order, int level, List<String> ids, double extraSeconds) { }

    public enum Pattern { SEQUENCE, RANDOM;
        public static Pattern parse(String s) {
            try { return valueOf(s.trim().toUpperCase(java.util.Locale.ROOT)); } catch (Exception e) { return SEQUENCE; }
        }
    }

    /**
     * The collapse plan: sections with the same {@code order} collapse together; groups go in ascending order.
     * With {@link Pattern#RANDOM} the groups of one level are shuffled among themselves, but a level never collapses
     * before the levels above it (so the top is always first and nobody is cut off from a lower level too early).
     */
    public static List<Group> plan(List<SectionSpec> specs, Pattern pattern, Random rnd) {
        TreeMap<Integer, List<SectionSpec>> byOrder = new TreeMap<>();
        for (SectionSpec s : specs) if (s.order() > 0) byOrder.computeIfAbsent(s.order(), k -> new ArrayList<>()).add(s);
        List<Group> groups = new ArrayList<>();
        for (var en : byOrder.entrySet()) {
            List<String> ids = new ArrayList<>();
            int level = Integer.MAX_VALUE;
            double extra = 0;
            for (SectionSpec s : en.getValue()) {
                ids.add(s.id());
                level = Math.min(level, s.level());
                extra = Math.max(extra, s.extraSeconds());
            }
            Collections.sort(ids);
            groups.add(new Group(en.getKey(), level, ids, extra));
        }
        if (pattern == Pattern.RANDOM) {
            Map<Integer, List<Group>> perLevel = new TreeMap<>();
            for (Group g : groups) perLevel.computeIfAbsent(g.level(), k -> new ArrayList<>()).add(g);
            List<Group> shuffled = new ArrayList<>();
            for (List<Group> lvl : perLevel.values()) {
                // keep the same slots of the order, but give them to the groups in a random order
                List<Group> copy = new ArrayList<>(lvl);
                Collections.shuffle(copy, rnd);
                shuffled.addAll(copy);
            }
            return shuffled;
        }
        return groups;
    }

    /**
     * When each group collapses (game ticks): the first after {@code startSeconds}, then every {@code base} seconds,
     * {@code speedup} seconds shorter each time but never below {@code min}, plus the group's own extra pause.
     */
    public static long[] schedule(List<Group> groups, double startSeconds, double base, double speedup, double min) {
        long[] out = new long[groups.size()];
        double t = Math.max(0, startSeconds);
        for (int i = 0; i < out.length; i++) {
            if (i > 0) {
                double interval = Math.max(Math.max(0.5, min), base - speedup * (i - 1));
                t += interval + groups.get(i - 1).extraSeconds();
            }
            out[i] = Math.round(t * 20);
        }
        return out;
    }

    /**
     * The level (1 = the top floor) of a height. {@code floors} are the heights of the floors, top first. A player
     * who stands on a floor (a block above its surface) is on that level; below a floor means deeper.
     */
    public static int levelOf(double y, List<Double> floors) {
        int deeper = 0;
        for (double f : floors) if (y < f - 1.0) deeper++;
        return 1 + deeper;
    }

    /**
     * Last Survivors ranking, best first: whoever is still alive (the deepest first), then the eliminated in reverse
     * order of elimination (the last one out is best).
     */
    public static List<UUID> survivorRanking(List<UUID> alive, List<UUID> eliminationOrder, Map<UUID, Integer> levelOf) {
        List<UUID> out = new ArrayList<>(alive);
        out.sort(Comparator.<UUID>comparingInt(id -> -levelOf.getOrDefault(id, 1)).thenComparing(id -> id));
        List<UUID> gone = new ArrayList<>(eliminationOrder);
        Collections.reverse(gone);
        for (UUID id : gone) if (!out.contains(id)) out.add(id);
        return out;
    }

    /** The groups' collapse times as a short list, for the admin's validation message. */
    public static String describe(List<Group> groups, long[] at) {
        Map<Integer, Integer> perLevel = new LinkedHashMap<>();
        for (Group g : groups) perLevel.merge(g.level(), 1, Integer::sum);
        StringBuilder sb = new StringBuilder();
        perLevel.forEach((lvl, n) -> sb.append("niveau ").append(lvl).append(": ").append(n).append(" stappen; "));
        if (at.length > 0) sb.append("laatste instorting na ").append(at[at.length - 1] / 20).append(" s");
        return sb.toString();
    }
}
