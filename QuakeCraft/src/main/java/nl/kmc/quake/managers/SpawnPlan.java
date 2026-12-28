package nl.kmc.quake.managers;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Divides the power-ups fairly over the places. In every cycle each place gets its turn exactly once, evenly spread
 * over the time and never close to the one before it. What a cycle hands out is drawn by weight for all places at
 * once; the best of it goes to the places that have had the least so far, so no corner is the lucky one all game.
 */
public final class SpawnPlan<T> {

    public record Place(String id, double x, double y, double z) { }

    /** {@code value}: how strong it is (used for dividing), {@code early}: may be given in the first cycles. */
    public record Kind<T>(T type, int weight, int value, boolean early) { }

    public record Turn<T>(String place, T type) { }

    private final List<Place> order;
    private final List<Kind<T>> kinds;
    private final Random rnd;
    private final Map<String, Integer> received = new HashMap<>();
    private final Deque<Turn<T>> turns = new ArrayDeque<>();

    public SpawnPlan(List<Place> places, List<Kind<T>> kinds, Random rnd) {
        this.rnd = rnd;
        this.kinds = kinds.stream().filter(k -> k.weight() > 0).toList();
        this.order = spread(places, rnd);
        for (Place p : order) received.put(p.id(), 0);
    }

    /** An order in which every next place is the one farthest from the last ones used. */
    static List<Place> spread(List<Place> places, Random rnd) {
        List<Place> left = new ArrayList<>(places), out = new ArrayList<>();
        Collections.shuffle(left, rnd);
        while (!left.isEmpty()) {
            Place best = left.get(0);
            double bestScore = -1;
            for (Place p : left) {
                double near = Double.MAX_VALUE;
                for (int i = Math.max(0, out.size() - 2); i < out.size(); i++) {
                    Place o = out.get(i);
                    near = Math.min(near, Math.hypot(Math.hypot(p.x() - o.x(), p.z() - o.z()), p.y() - o.y()));
                }
                if (near > bestScore) { bestScore = near; best = p; }
            }
            left.remove(best);
            out.add(best);
        }
        return out;
    }

    /** The next place and what appears there, or null when there is nothing to give. */
    public Turn<T> next(boolean early) {
        if (turns.isEmpty()) deal(early);
        return turns.poll();
    }

    public int received(String place) { return received.getOrDefault(place, 0); }

    private void deal(boolean early) {
        List<Kind<T>> pool = early ? kinds.stream().filter(Kind::early).toList() : kinds;
        if (pool.isEmpty()) pool = kinds;
        int total = pool.stream().mapToInt(Kind::weight).sum();
        if (total <= 0 || order.isEmpty()) return;
        List<Kind<T>> drawn = new ArrayList<>();
        for (int i = 0; i < order.size(); i++) {
            int roll = rnd.nextInt(total);
            for (Kind<T> k : pool) if ((roll -= k.weight()) < 0) { drawn.add(k); break; }
        }
        drawn.sort(Comparator.comparingInt((Kind<T> k) -> k.value()).reversed());
        List<Place> poorest = new ArrayList<>(order);
        Collections.shuffle(poorest, rnd);
        poorest.sort(Comparator.comparingInt(p -> received.get(p.id())));
        Map<String, T> gets = new HashMap<>();
        for (int i = 0; i < poorest.size(); i++) {
            gets.put(poorest.get(i).id(), drawn.get(i).type());
            received.merge(poorest.get(i).id(), drawn.get(i).value(), Integer::sum);
        }
        for (Place p : order) turns.add(new Turn<>(p.id(), gets.get(p.id())));
    }
}
