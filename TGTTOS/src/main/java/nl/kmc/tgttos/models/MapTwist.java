package nl.kmc.tgttos.models;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** A twist a map can roll for variation: an effect on everybody who is still racing (on top of Fog of War). No Bukkit. */
public enum MapTwist {
    /** Speed I for everybody. */
    SPEED("speed"),
    /** Jump Boost I: the jumps are a bit higher. */
    LEAP("leap"),
    /** Slow Falling: falling is gentle, gaps are easier. */
    FEATHER("feather"),
    /** Darkness pulses in and out. */
    DARK("dark"),
    /** Slowness I for everybody: a heavy, careful map. */
    HEAVY("heavy");

    public final String id;

    MapTwist(String id) { this.id = id; }

    public static MapTwist parse(String s) {
        if (s == null) return null;
        String t = s.trim().toLowerCase(Locale.ROOT);
        for (MapTwist m : values()) if (m.id.equals(t)) return m;
        return null;
    }

    /**
     * Rolls the twist of a map: with probability {@code chance} one of the {@code enabled} twists (unknown names are ignored), else none.
     */
    public static MapTwist pick(double chance, List<String> enabled, Random rnd) {
        if (chance <= 0 || enabled == null || rnd.nextDouble() >= chance) return null;
        List<MapTwist> pool = new ArrayList<>();
        for (String s : enabled) {
            MapTwist m = parse(s);
            if (m != null && !pool.contains(m)) pool.add(m);
        }
        return pool.isEmpty() ? null : pool.get(rnd.nextInt(pool.size()));
    }
}
