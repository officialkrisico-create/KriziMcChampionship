package nl.kmc.game.api;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Who passed which gate of a race first. A gate has a number that keeps counting over the laps, so the
 * order at two gates in a row tells how many places somebody won between them.
 */
public final class RaceOrder {

    private final Map<Integer, List<UUID>> gates = new HashMap<>();
    private final Map<UUID, Integer> lastPlace = new HashMap<>();

    public void clear() { gates.clear(); lastPlace.clear(); }

    /** The order before the first gate, such as a starting grid. */
    public void start(List<UUID> order) {
        clear();
        for (int i = 0; i < order.size(); i++) lastPlace.put(order.get(i), i + 1);
    }

    /** @param place this racer's place at the gate, @param gained places won since the gate before (0 when none or unknown) */
    public record Pass(int place, int gained) { }

    /** Somebody passes a gate; null when that racer was already there. */
    public Pass pass(UUID who, int gate) {
        List<UUID> order = gates.computeIfAbsent(gate, k -> new ArrayList<>());
        if (order.contains(who)) return null;
        order.add(who);
        int place = order.size();
        Integer before = lastPlace.put(who, place);
        return new Pass(place, before == null ? 0 : Math.max(0, before - place));
    }

    /** The place of somebody at the last gate he passed, or 0. */
    public int place(UUID who) { return lastPlace.getOrDefault(who, 0); }
}
