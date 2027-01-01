package nl.kmc.formula.models;

import java.util.ArrayList;
import java.util.List;

/**
 * The middle of the road as one closed line of points, measured in blocks from the finish line. No Bukkit: it only answers how far round the
 * lap a spot is, how far from the middle, and where you are so many blocks further on.
 */
public final class Route {

    /** A spot on the line and the way the road goes there ({@code dx, dz} has length 1). */
    public record Spot(double x, double y, double z, double dx, double dz) { }

    private final double[][] p;
    private final double[] at;
    private final double length;

    /** @param points x, y, z in driving order; the last one joins the first again */
    public Route(List<double[]> points) {
        if (points.size() < 3) throw new IllegalArgumentException("a route needs 3 points");
        p = points.toArray(new double[0][]);
        at = new double[p.length];
        double sum = 0;
        for (int i = 0; i < p.length; i++) {
            at[i] = sum;
            double[] b = p[(i + 1) % p.length];
            sum += Math.hypot(b[0] - p[i][0], b[2] - p[i][2]);
        }
        length = sum;
    }

    public double length() { return length; }
    public int size() { return p.length; }
    public List<double[]> points() { return List.of(p); }
    /** How many blocks after the first point this point lies. */
    public double at(int i) { return at[Math.floorMod(i, p.length)]; }

    /** The point nearest to this spot. */
    public int find(double x, double z) { return best(0, p.length, x, z); }

    /** The same, but only near the point where somebody was just now, so he never jumps to a road that runs beside it. */
    public int follow(int last, double x, double z) {
        int i = best(last - 12, 37, x, z);
        return far(i, x, z) < 14 ? i : find(x, z);
    }

    private int best(int from, int count, double x, double z) {
        int b = 0;
        double least = Double.MAX_VALUE;
        for (int k = from; k < from + count; k++) {
            int i = Math.floorMod(k, p.length);
            double d = (p[i][0] - x) * (p[i][0] - x) + (p[i][2] - z) * (p[i][2] - z);
            if (d < least) { least = d; b = i; }
        }
        return b;
    }

    private double far(int i, double x, double z) { return Math.hypot(p[i][0] - x, p[i][2] - z); }

    /** How far beside the middle of the road: more than 0 is right, less than 0 left. */
    public double beside(int i, double x, double z) {
        Spot s = spot(at[Math.floorMod(i, p.length)]);
        return (z - s.z) * s.dx - (x - s.x) * s.dz;
    }

    /** Blocks driven in this lap, between two points too. */
    public double driven(int i, double x, double z) {
        i = Math.floorMod(i, p.length);
        Spot s = spot(at[i]);
        return Math.floorMod((long) Math.round((at[i] + (x - s.x) * s.dx + (z - s.z) * s.dz) * 1000), Math.round(length * 1000)) / 1000.0;
    }

    /** The spot {@code blocks} after the first point; any number of laps, also backwards. */
    public Spot spot(double blocks) {
        double s = blocks % length;
        if (s < 0) s += length;
        int lo = 0, hi = p.length - 1;
        while (lo < hi) { int m = (lo + hi + 1) >>> 1; if (at[m] <= s) lo = m; else hi = m - 1; }
        double[] a = p[lo], b = p[(lo + 1) % p.length];
        double l = Math.max(1e-9, Math.hypot(b[0] - a[0], b[2] - a[2])), t = Math.min(1, (s - at[lo]) / l);
        return new Spot(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t, (b[0] - a[0]) / l, (b[2] - a[2]) / l);
    }

    /** A line somebody drove (a spot every few ticks), thinned out to one point every two blocks; null when it is not a closed lap. */
    public static Route driven(List<double[]> path) {
        List<double[]> out = new ArrayList<>();
        for (double[] q : path) {
            if (!out.isEmpty()) {
                double[] l = out.getLast();
                double d = Math.hypot(q[0] - l[0], q[2] - l[2]);
                if (d < 2) continue;
                if (d > 14) return null;                                              // put back on the track: not one line
            }
            out.add(q);
        }
        if (out.size() < 20) return null;
        double[] a = out.getFirst(), b = out.getLast();
        return Math.hypot(a[0] - b[0], a[2] - b[2]) > 14 ? null : new Route(out);
    }
}
