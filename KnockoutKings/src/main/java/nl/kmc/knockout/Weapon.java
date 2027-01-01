package nl.kmc.knockout;

import org.bukkit.Material;

import java.util.*;

/** What everybody holds in a round: how hard it knocks, how high, how many percent it adds, and how long you wait before the next blow. */
enum Weapon {

    STICK(Material.STICK, 1, 1, 10, 0),
    /** Hits softly, but the hook pulls somebody towards you. */
    ROD(Material.FISHING_ROD, 0.8, 1, 9, 0),
    /** Scoops you up. */
    PAN(Material.IRON_SHOVEL, 1.05, 1.5, 13, 12),
    /** Slow and terrible. */
    HAMMER(Material.MACE, 1.6, 1.15, 22, 26),
    /** Soft, but it goes on and on. */
    PILLOW(Material.WHITE_WOOL, 0.75, 1.25, 14, 0),
    /** Not for a round: it lies on the platform now and then. */
    FISH(Material.COD, 1.75, 1.05, 18, 10);

    final Material item;
    final double power, lift;
    final int percent, wait;

    Weapon(Material item, double power, double lift, int percent, int wait) { this.item = item; this.power = power; this.lift = lift; this.percent = percent; this.wait = wait; }

    String id() { return name().toLowerCase(Locale.ROOT); }

    /** The weapons of the rounds: the first of the list in round 1, then the others in a random order, over and over. */
    static List<Weapon> plan(List<String> names, int rounds, Random rnd) {
        List<Weapon> pool = new ArrayList<>();
        for (String s : names) try { Weapon w = valueOf(s.trim().toUpperCase(Locale.ROOT)); if (!pool.contains(w)) pool.add(w); } catch (IllegalArgumentException ignored) { }
        if (pool.isEmpty()) pool.add(STICK);
        return KingMath.plan(pool, rounds, rnd);
    }
}
