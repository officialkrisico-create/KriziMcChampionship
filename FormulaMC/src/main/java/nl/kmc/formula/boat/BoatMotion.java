package nl.kmc.formula.boat;

import org.bukkit.Location;
import org.bukkit.util.Vector;

/**
 * The real speed of a boat with a driver, measured from its positions: the server itself always reports 0,
 * because the driver's client moves the boat. Averaged over a few ticks, since position packets arrive unevenly.
 */
public final class BoatMotion {

    private static final int WINDOW = 5;
    /** More blocks than this in one tick is a teleport (blue ice tops out at about 3.6). */
    private static final double TELEPORT = 8.0;

    private final double[] x = new double[WINDOW], z = new double[WINDOW];
    private int count, next;

    /** Call once per tick with the position of the boat. */
    public void add(Location l) { add(l.getX(), l.getZ()); }

    public void add(double px, double pz) {
        if (count > 0) {
            int last = (next + WINDOW - 1) % WINDOW;
            if (Math.hypot(px - x[last], pz - z[last]) > TELEPORT) reset();
        }
        x[next] = px;
        z[next] = pz;
        next = (next + 1) % WINDOW;
        if (count < WINDOW) count++;
    }

    public void reset() { count = 0; next = 0; }

    /** Blocks per tick, horizontal; zero until there are two positions. */
    public Vector velocity() {
        if (count < 2) return new Vector();
        int last = (next + WINDOW - 1) % WINDOW, first = (next + WINDOW - count) % WINDOW;
        return new Vector((x[last] - x[first]) / (count - 1), 0, (z[last] - z[first]) / (count - 1));
    }

    public double speed() { Vector v = velocity(); return Math.hypot(v.getX(), v.getZ()); }
}
