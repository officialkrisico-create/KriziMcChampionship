package nl.kmc.pyropanic;

import java.util.BitSet;
import java.util.List;
import java.util.TreeMap;

/** Can everybody survive this wave? Worked out from the last impact back to the first. */
public final class Fairness {

    /** @param perTick blocks a player moves per tick, @param reaction ticks before somebody starts to move */
    public record Rules(double perTick, int reaction, double minSafe, double minDanger) { }

    private Fairness() { }

    /**
     * Fair means: from every tile of the roof you can reach a tile that is safe at the first impact, from where you can
     * reach one that is safe at the next, and so on. A fake attack counts as a real one: nobody has to gamble. There must
     * also be room: a share of the roof, and a tile for every two players.
     */
    public static boolean fair(List<Impact> wave, int half, int players, Rules r) {
        BitSet roof = Roof.all(half), goal = null;
        int room = Math.max((int) Math.ceil(roof.cardinality() * r.minSafe), Math.min(roof.cardinality() / 3, (players + 1) / 2));
        TreeMap<Integer, BitSet> hits = new TreeMap<>();
        TreeMap<Integer, Integer> shown = new TreeMap<>();
        for (Impact i : wave) {
            hits.computeIfAbsent(i.hit(), k -> new BitSet()).or(i.tiles());
            shown.merge(i.hit(), i.known(), Math::max);
        }
        int next = 0;
        for (int hit : hits.descendingKeySet()) {
            BitSet safe = Roof.minus(roof, hits.get(hit));
            if (goal != null) safe.and(near(goal, half, reach(hit, next, shown.get(next), r)));
            if (safe.cardinality() < room) return false;
            goal = safe;
            next = hit;
        }
        return goal != null && near(goal, half, reach(0, next, shown.get(next), r)).cardinality() == roof.cardinality();
    }

    /** How far somebody gets between two impacts: he can only start when he has seen the next one, and is on his feet since the last. */
    private static double reach(int from, int hit, int shown, Rules r) { return (hit - Math.max(from, shown + r.reaction)) * r.perTick; }

    /** All tiles from where some goal tile can be walked to; half a tile extra because you may stand on the far side of a tile. */
    private static BitSet near(BitSet goal, int half, double reach) {
        BitSet out = (BitSet) goal.clone();
        double d = reach - 0.5;
        if (d < 1) return out;
        int n = (int) d;
        for (int g = goal.nextSetBit(0); g >= 0; g = goal.nextSetBit(g + 1))
            for (int x = Math.max(-half, Roof.x(g) - n); x <= Math.min(half, Roof.x(g) + n); x++)
                for (int z = Math.max(-half, Roof.z(g) - n); z <= Math.min(half, Roof.z(g) + n); z++)
                    if (Math.hypot(x - Roof.x(g), z - Roof.z(g)) <= d) out.set(Roof.index(x, z));
        return out;
    }

    /** The share of the roof that is really hit at some moment. */
    public static double danger(List<Impact> wave, int half) {
        BitSet b = new BitSet();
        for (Impact i : wave) if (!i.fake()) b.or(i.tiles());
        return (double) b.cardinality() / Roof.all(half).cardinality();
    }
}
