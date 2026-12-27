package nl.kmc.crown;

import java.util.Random;

/** Where a crown that moves goes: a random spot in the crown zone, kept away from the edge, and not on top of where it was. */
public final class CrownSpots {

    private CrownSpots() { }

    /**
     * A random (x, z) inside the box, at least {@code inset} from every edge (a zone smaller than twice the inset gives its middle),
     * and at least {@code minMove} blocks away from (fromX, fromZ) when the zone is big enough for that (tried a few times).
     */
    public static double[] random(double minX, double maxX, double minZ, double maxZ, double inset,
                                  double fromX, double fromZ, double minMove, Random rnd) {
        double lx = minX + inset, hx = maxX - inset, lz = minZ + inset, hz = maxZ - inset;
        if (hx <= lx || hz <= lz) return new double[]{(minX + maxX) / 2, (minZ + maxZ) / 2};
        double[] best = null;
        double bestD = -1;
        for (int i = 0; i < 12; i++) {
            double x = lx + rnd.nextDouble() * (hx - lx), z = lz + rnd.nextDouble() * (hz - lz);
            double d = Math.hypot(x - fromX, z - fromZ);
            if (d >= minMove) return new double[]{x, z};
            if (d > bestD) { bestD = d; best = new double[]{x, z}; }
        }
        return best;
    }
}
