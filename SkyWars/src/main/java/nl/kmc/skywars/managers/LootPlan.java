package nl.kmc.skywars.managers;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Decides what is in the chests, from a seed: the same seed always gives the same loot. One package is made per kind
 * of island and dealt over the chests of every island of that kind, so each team finds exactly the same things, also
 * when one island has more chests than another.
 */
public final class LootPlan {

    /** One thing in the loot table, as far as the plan cares about it. */
    public record Option(double chance, int min, int max) { }

    /** {@code entry} = index in the loot table. */
    public record Drop(int entry, int amount) { }

    private LootPlan() { }

    /** The package for an island of which the best filled one has {@code chests} chests. */
    public static List<Drop> make(List<Option> table, int chests, int minPerChest, int maxPerChest, long seed) {
        List<Drop> out = new ArrayList<>();
        if (table.isEmpty()) return out;
        Random rnd = new Random(seed);
        for (int c = 0; c < chests; c++) {
            int want = minPerChest + rnd.nextInt(Math.max(1, maxPerChest - minPerChest + 1));
            List<Integer> pool = new ArrayList<>();
            for (int i = 0; i < table.size(); i++) if (rnd.nextDouble() < table.get(i).chance()) pool.add(i);
            java.util.Collections.shuffle(pool, rnd);
            for (int i = 0; i < Math.min(want, pool.size()); i++) {
                Option o = table.get(pool.get(i));
                out.add(new Drop(pool.get(i), o.min() + rnd.nextInt(Math.max(1, o.max() - o.min() + 1))));
            }
        }
        return out;
    }
}
