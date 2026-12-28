package nl.kmc.zonezero;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Which of the defined zones are open: with {@code game.rotation} only some of the zones are active at a time and every now and then one of them
 * moves to a spot that was closed (the zone closes, another one opens). Pure choice logic, no Minecraft types.
 */
public final class ZoneRotation {

    /** One step: {@code leaving} closes, {@code arriving} opens. */
    public record Move(String leaving, String arriving) {}

    private ZoneRotation() { }

    /** How many zones are open: {@code want} (0 or more than there are = all of them), but never fewer than 1. */
    public static int activeCount(int total, int want) {
        if (total <= 0) return 0;
        if (want <= 0 || want >= total) return total;
        return Math.max(1, want);
    }

    /** The zones that are open at the start: a random choice of {@code activeCount} ids. */
    public static Set<String> initial(List<String> all, int want, Random rnd) {
        List<String> pool = new ArrayList<>(all);
        java.util.Collections.shuffle(pool, rnd);
        return new LinkedHashSet<>(pool.subList(0, activeCount(all.size(), want)));
    }

    /**
     * The next move: a random open zone (not {@code justOpened}, unless it is the only one open) closes and a random closed zone (not
     * {@code justClosed}, unless nothing else is closed) opens. Null when every zone is open already, so there is nowhere to move to.
     */
    public static Move next(List<String> all, Set<String> active, String justOpened, String justClosed, Random rnd) {
        List<String> closed = new ArrayList<>();
        for (String id : all) if (!active.contains(id) && !id.equals(justClosed)) closed.add(id);
        if (closed.isEmpty()) for (String id : all) if (!active.contains(id)) closed.add(id);
        if (closed.isEmpty() || active.isEmpty()) return null;
        List<String> open = new ArrayList<>();
        for (String id : active) if (!id.equals(justOpened)) open.add(id);
        if (open.isEmpty()) open.addAll(active);
        return new Move(open.get(rnd.nextInt(open.size())), closed.get(rnd.nextInt(closed.size())));
    }
}
