package nl.kmc.formula.boat;

import java.util.*;

/** Sees who drives past whom, from how far everybody has come (in blocks since the start). */
public final class Overtakes {

    /** @param place the place of {@code who} now */
    public record Pass(UUID who, UUID whom, int place) { }

    /** So much somebody has to be in front before it counts: two boats side by side do not pass each other ten times. */
    private static final double CLEAR = 2.5, NEAR = 25;

    private record Pair(UUID a, UUID b) { }
    private final Map<Pair, Boolean> front = new HashMap<>();

    public void clear() { front.clear(); }

    /** How far somebody has come. Right at the line his lap is counted a moment earlier or later than his place on the road says. */
    public static double total(int laps, int next, int checks, double driven, double length) {
        double part = driven / length;
        if (next == 0 && part > 0.7) laps--;
        if (next >= checks && checks > 0 && part < 0.3) laps++;
        return laps * length + driven;
    }

    public List<Pass> update(Map<UUID, Double> far) {
        List<UUID> order = new ArrayList<>(far.keySet());
        order.sort(Comparator.comparingDouble((UUID i) -> -far.get(i)));
        List<Pass> out = new ArrayList<>();
        for (int i = 0; i < order.size(); i++) for (int k = i + 1; k < order.size(); k++) {
            UUID a = order.get(i), b = order.get(k);
            double gap = far.get(a) - far.get(b);
            if (gap < CLEAR) continue;
            boolean first = a.compareTo(b) < 0;                            // one entry for two people
            Boolean was = front.put(first ? new Pair(a, b) : new Pair(b, a), first);
            if (was != null && was != first && gap < NEAR) out.add(new Pass(a, b, i + 1));       // a bigger gap: put back on the track
        }
        front.keySet().removeIf(p -> !far.containsKey(p.a) || !far.containsKey(p.b));
        return out;
    }
}
