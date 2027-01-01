package nl.kmc.knockout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** The sums of Knockout Kings, without a server. */
final class KingMath {

    private KingMath() { }

    /** How much further you fly with this many percent: 0% is less than a normal knock, 100% is well over it. */
    static double far(int percent, double at0, double per100) { return at0 + per100 * Math.max(0, percent) / 100.0; }

    /** The horizontal speed after a wall: a side that is blocked goes back; {@code left} is what remains of the speed. */
    static double[] bounce(double vx, double vz, boolean wallX, boolean wallZ, double left) {
        if (!wallX && !wallZ) { wallX = Math.abs(vx) >= Math.abs(vz); wallZ = !wallX; }        // straight into a corner
        return new double[]{(wallX ? -vx : vx) * left, (wallZ ? -vz : vz) * left};
    }

    /** The first of the list, then the others in a random order; when they are finished it starts again, never twice the same in a row. */
    static <T> List<T> plan(List<T> pool, int rounds, Random rnd) {
        List<T> out = new ArrayList<>(), rest = new ArrayList<>(pool.subList(1, pool.size()));
        out.add(pool.getFirst());
        Collections.shuffle(rest, rnd);
        while (out.size() < rounds) {
            if (rest.isEmpty()) {
                rest.addAll(pool);
                Collections.shuffle(rest, rnd);
                if (rest.size() > 1 && rest.getFirst().equals(out.getLast())) Collections.swap(rest, 0, 1);
            }
            out.add(rest.removeFirst());
        }
        return out;
    }

    /** The colour of the percentage above somebody's head. */
    static String colour(int percent) { return percent < 40 ? "§f" : percent < 80 ? "§e" : percent < 120 ? "§6" : percent < 160 ? "§c" : "§4"; }
}
