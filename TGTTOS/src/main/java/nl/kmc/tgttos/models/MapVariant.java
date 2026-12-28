package nl.kmc.tgttos.models;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Another way to play the same map (the twists only add an effect). No Bukkit. */
public enum MapVariant {
    /** A fall costs you a checkpoint: back to the one before your last. */
    BACKSTEP("backstep"),
    /** Racers can push each other. */
    SHOVE("shove"),
    /** This map gives double map points. */
    GOLDEN("golden"),
    /** Every checkpoint has to be touched before the finish counts. */
    STRICT("strict");

    public final String id;

    MapVariant(String id) { this.id = id; }

    public static MapVariant parse(String s) {
        if (s == null) return null;
        String t = s.trim().toLowerCase(Locale.ROOT);
        for (MapVariant m : values()) if (m.id.equals(t)) return m;
        return null;
    }

    /** With probability {@code chance} one of the enabled variants that can be played with this many checkpoints. */
    public static MapVariant pick(double chance, List<String> enabled, int checkpoints, Random rnd) {
        if (enabled == null || rnd.nextDouble() >= chance) return null;
        List<MapVariant> pool = new ArrayList<>();
        for (String s : enabled) {
            MapVariant m = parse(s);
            if (m == null || pool.contains(m)) continue;
            if ((m == STRICT && checkpoints < 1) || (m == BACKSTEP && checkpoints < 2)) continue;
            pool.add(m);
        }
        return pool.isEmpty() ? null : pool.get(rnd.nextInt(pool.size()));
    }
}
