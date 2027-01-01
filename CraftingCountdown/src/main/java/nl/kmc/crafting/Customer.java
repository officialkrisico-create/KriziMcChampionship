package nl.kmc.crafting;

import java.util.*;

/** Who comes to order, how long he waits and what he wants of it. No server needed. */
public enum Customer {
    /** No demands, and the most patience. */
    VILLAGER("villager", 1.25),
    /** Her brew only works in the right order: the lines of the order one after the other. */
    WITCH("witch", 1.0),
    /** In a hurry, but a gold ingot in his hand calms him down. */
    PIGLIN("piglin", 0.8);

    public enum Mood { HAPPY, WAITING, ANNOYED, FURIOUS }

    public final String id;
    private final double patience;

    Customer(String id, double patience) { this.id = id; this.patience = patience; }

    /**
     * Ticks this customer waits. {@code base} and {@code perLine} are seconds, {@code tier} the rarest item of the order: a tier costs 10
     * seconds more. A team of one or two gets more time, as there is nobody to share the work with.
     */
    public long patienceTicks(double base, double perLine, int lines, int tier, int teamSize) {
        double small = teamSize <= 1 ? 1.5 : teamSize == 2 ? 1.2 : 1;
        return Math.max(20, Math.round((base + perLine * lines + 10 * Math.max(0, tier - 1)) * patience * small * 20));
    }

    public static Mood mood(double left) { return left > 0.6 ? Mood.HAPPY : left > 0.35 ? Mood.WAITING : left > 0.15 ? Mood.ANNOYED : Mood.FURIOUS; }

    /** How hard the machine rattles: nothing while there is time, up to 1 when the customer is about to leave. */
    public static double pressure(double left) { return Math.max(0, Math.min(1, (0.35 - left) / 0.35)); }

    /** Patience as ten blocks in the colour of the mood. */
    public static String bar(double left) {
        int n = left <= 0 ? 0 : Math.max(1, (int) Math.round(Math.min(1, left) * 10));
        String c = switch (mood(left)) { case HAPPY -> "§a"; case WAITING -> "§e"; case ANNOYED -> "§6"; case FURIOUS -> "§c"; };
        return c + "■".repeat(n) + "§8" + "■".repeat(10 - n);
    }

    /** The order in which they come, the same for every team: a villager first, and then all kinds equally often. */
    public static List<Customer> queue(Random rnd, int length) {
        List<Customer> out = new ArrayList<>(List.of(VILLAGER));
        while (out.size() < length) {
            List<Customer> round = new ArrayList<>(List.of(values()));
            Collections.shuffle(round, rnd);
            if (round.getFirst() == out.getLast()) Collections.reverse(round);
            out.addAll(round);
        }
        return out.subList(0, length);
    }

    /** May this line be delivered now? A witch only takes the first line that is not finished. */
    public boolean takes(int line, int[] delivered, List<OrderLogic.Line> lines) {
        if (this != WITCH) return true;
        for (int i = 0; i < line; i++) if (delivered[i] < lines.get(i).required()) return false;
        return true;
    }
}
