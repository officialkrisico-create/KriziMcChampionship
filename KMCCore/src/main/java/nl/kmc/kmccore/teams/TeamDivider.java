package nl.kmc.kmccore.teams;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Divides players over the teams as evenly as possible. No server needed, so it is unit-tested. */
public final class TeamDivider {

    /** Who goes where, and who does not fit because every team is full. */
    public record Division<P>(Map<P, String> team, List<P> left) { }

    private TeamDivider() { }

    /**
     * @param players in the order they get a place (shuffle first)
     * @param sizes   team id -> members it has now, in the order that decides between equally small teams
     */
    public static <P> Division<P> divide(List<P> players, Map<String, Integer> sizes, int max) {
        Map<String, Integer> now = new LinkedHashMap<>(sizes);
        Map<P, String> out = new LinkedHashMap<>();
        List<P> left = new ArrayList<>();
        for (P p : players) {
            String best = null;
            for (var e : now.entrySet())
                if (e.getValue() < max && (best == null || e.getValue() < now.get(best))) best = e.getKey();
            if (best == null) { left.add(p); continue; }
            now.merge(best, 1, Integer::sum);
            out.put(p, best);
        }
        return new Division<>(out, left);
    }
}
