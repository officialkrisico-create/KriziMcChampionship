package nl.kmc.knockout;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Pure rules for the power-ups that appear on the platform: which kinds exist, where one may appear and how hard a hit lands
 * for a player who has one active. See {@code powerups.*} in config.yml.
 */
public final class FieldPowerups {

    public enum Kind {
        SPEED("speed"), JUMP("jump"), HEAVY("heavy"), PUNCH("punch"), FISH("fish");

        public final String id;

        Kind(String id) { this.id = id; }

        public static Kind parse(String s) {
            if (s == null) return null;
            for (Kind k : values()) if (k.id.equalsIgnoreCase(s.trim())) return k;
            return null;
        }
    }

    private FieldPowerups() { }

    /** A random kind from the configured ids (unknown ids are ignored); null when none is valid. */
    public static Kind pickKind(List<String> ids, Random rnd) {
        List<Kind> pool = new ArrayList<>();
        for (String s : ids) { Kind k = Kind.parse(s); if (k != null && !pool.contains(k)) pool.add(k); }
        return pool.isEmpty() ? null : pool.get(rnd.nextInt(pool.size()));
    }

    /** A random spot {x, z} on the platform, at least {@code margin} from the edge (the middle when the platform is smaller than that). */
    public static double[] spot(double minX, double maxX, double minZ, double maxZ, double margin, Random rnd) {
        double loX = minX + margin, hiX = maxX - margin, loZ = minZ + margin, hiZ = maxZ - margin;
        double x = hiX > loX ? loX + rnd.nextDouble() * (hiX - loX) : (minX + maxX) / 2;
        double z = hiZ > loZ ? loZ + rnd.nextDouble() * (hiZ - loZ) : (minZ + maxZ) / 2;
        return new double[]{x, z};
    }

    /** Whether a player at (px,py,pz) picks up a power-up lying at (x,y,z): within {@code radius} horizontally and about a body high. */
    public static boolean inReach(double px, double py, double pz, double x, double y, double z, double radius) {
        double dx = px - x, dz = pz - z;
        return dx * dx + dz * dz <= radius * radius && py >= y - 1.0 && py <= y + 2.0;
    }

    /** The factor on the knockback of a hit: the attacker's punch makes it harder, the victim's heavy boots make it softer. */
    public static double knockbackFactor(boolean attackerPunch, boolean victimHeavy, double punch, double heavy) {
        double f = 1;
        if (attackerPunch) f *= punch;
        if (victimHeavy) f *= heavy;
        return f;
    }
}
