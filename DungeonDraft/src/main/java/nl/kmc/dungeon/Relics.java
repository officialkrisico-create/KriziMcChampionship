package nl.kmc.dungeon;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/**
 * Relics: after every cleared room (from the second draft on) the team may take ONE of three offered relics, each a passive bonus that stays
 * for the rest of the run. A team can never take the same relic twice. Pure rules, no Minecraft types; see {@code relics.*} in config.yml.
 */
public final class Relics {

    private Relics() { }

    public enum Relic {
        IRON_HEART("iron_heart"),       // +25 team health (and healed by that much)
        THICK_SKIN("thick_skin"),       // 15% less team damage
        SECOND_WIND("second_wind"),     // one extra revive
        LUCKY_COIN("lucky_coin"),       // twice the coins from chests
        HOURGLASS("hourglass"),         // 20% more time in every room
        FEATHER("feather"),             // falls and the void cost half
        GREEDY_HANDS("greedy_hands");   // twice the coins from rooms

        public final String id;

        Relic(String id) { this.id = id; }

        public static Relic parse(String s) {
            if (s == null) return null;
            for (Relic r : values()) if (r.id.equalsIgnoreCase(s.trim())) return r;
            return null;
        }
    }

    public static final double IRON_HEART_HEALTH = 25;
    public static final double THICK_SKIN_FACTOR = 0.85;
    public static final double LUCKY_COIN_FACTOR = 2.0;
    public static final double HOURGLASS_FACTOR = 1.2;
    public static final double FEATHER_FACTOR = 0.5;
    public static final double GREEDY_FACTOR = 2.0;

    /** Up to {@code count} different relics the team does not have yet, in random order. */
    public static List<Relic> offer(Set<Relic> owned, int count, Random rnd) {
        List<Relic> pool = new ArrayList<>();
        for (Relic r : Relic.values()) if (!owned.contains(r)) pool.add(r);
        java.util.Collections.shuffle(pool, rnd);
        return new ArrayList<>(pool.subList(0, Math.max(0, Math.min(count, pool.size()))));
    }

    /** Whether the draft of room number {@code roomNumber} offers relics: not before the first room has been cleared. */
    public static boolean offersAt(int roomNumber, int fromRoom) { return roomNumber >= Math.max(2, fromRoom); }

    public static double damageFactor(Collection<Relic> have) { return have.contains(Relic.THICK_SKIN) ? THICK_SKIN_FACTOR : 1.0; }

    public static double chestFactor(Collection<Relic> have) { return have.contains(Relic.LUCKY_COIN) ? LUCKY_COIN_FACTOR : 1.0; }

    public static double timeFactor(Collection<Relic> have) { return have.contains(Relic.HOURGLASS) ? HOURGLASS_FACTOR : 1.0; }

    public static double fallFactor(Collection<Relic> have) { return have.contains(Relic.FEATHER) ? FEATHER_FACTOR : 1.0; }

    public static double coinFactor(Collection<Relic> have) { return have.contains(Relic.GREEDY_HANDS) ? GREEDY_FACTOR : 1.0; }

    public static int extraRevives(Relic taken) { return taken == Relic.SECOND_WIND ? 1 : 0; }

    public static double extraHealth(Relic taken) { return taken == Relic.IRON_HEART ? IRON_HEART_HEALTH : 0; }

    /** "iron_heart" as a readable fallback name: "Iron Heart". */
    public static String pretty(Relic r) {
        StringBuilder sb = new StringBuilder();
        for (String part : r.id.split("_")) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(part.substring(0, 1).toUpperCase(Locale.ROOT)).append(part.substring(1));
        }
        return sb.toString();
    }
}
