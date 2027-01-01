package nl.kmc.kmccore.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The sums behind {@link Effects}, without a server. Distances are blocks, times are ticks. */
public final class FxMath {

    /** How much a falling piece gains in speed every tick. */
    public static final double GRAVITY = 0.05;

    private FxMath() { }

    /** A piece of a crack: from (x1, z1) to (x2, z2), this wide, and it opens after {@code delay} (0 to 1 of the time a crack takes). */
    public record Segment(double x1, double z1, double x2, double z2, double width, double delay) {
        public double length() { return Math.hypot(x2 - x1, z2 - z1); }
    }

    /** Jagged cracks from the middle outwards: {@code arms} of them, each ending at about {@code radius}, thinner towards the end. */
    public static List<Segment> crack(Random rnd, int arms, double radius) {
        List<Segment> out = new ArrayList<>();
        int pieces = Math.max(2, Math.min(6, (int) Math.ceil(radius / 1.2)));
        double turn = rnd.nextDouble() * Math.PI * 2;
        for (int arm = 0; arm < arms; arm++) {
            double base = turn + arm * Math.PI * 2 / arms + (rnd.nextDouble() - 0.5) * 0.5, x = 0, z = 0;
            for (int i = 0; i < pieces; i++) {
                double r = radius * (i + 1) / pieces, a = base + (rnd.nextDouble() - 0.5) * 0.7;
                double nx = Math.cos(a) * r, nz = Math.sin(a) * r;
                out.add(new Segment(x, z, nx, nz, Math.max(0.06, 0.28 * (1 - i / (double) pieces)), i / (double) pieces));
                x = nx; z = nz;
            }
        }
        return out;
    }

    /** A rectangle of equal cells: from cell (x, z), {@code w} by {@code d} cells of kind {@code what}. */
    public record Slab(int x, int z, int w, int d, int what) {
        public int area() { return w * d; }
    }

    /** Cuts a grid ([x][z], below 0 is nothing) into few rectangles of equal cells that together cover it exactly. */
    public static List<Slab> merge(int[][] grid) {
        List<Slab> out = new ArrayList<>();
        int nx = grid.length, nz = nx == 0 ? 0 : grid[0].length;
        boolean[][] used = new boolean[nx][nz];
        for (int x = 0; x < nx; x++) for (int z = 0; z < nz; z++) {
            int k = grid[x][z];
            if (k < 0 || used[x][z]) continue;
            int d = 1, w = 1;
            while (z + d < nz && grid[x][z + d] == k && !used[x][z + d]) d++;
            grow:
            while (x + w < nx) {
                for (int i = 0; i < d; i++) if (grid[x + w][z + i] != k || used[x + w][z + i]) break grow;
                w++;
            }
            for (int a = 0; a < w; a++) for (int b = 0; b < d; b++) used[x + a][z + b] = true;
            out.add(new Slab(x, z, w, d, k));
        }
        return out;
    }

    /** The speed that throws a player over (dx, dy, dz) in {@code ticks}, with the gravity and the air his own client reckons with. */
    public static double[] throwTo(double dx, double dy, double dz, int ticks) {
        double far = (1 - Math.pow(0.91, ticks)) / 0.09, sum = 0, fallen = 0, k = 1, v = 0;
        for (int i = 0; i < ticks; i++) { sum += k; k *= 0.98; fallen += v; v = (v - 0.08) * 0.98; }
        return new double[]{dx / far, (dy - fallen) / sum, dz / far};
    }

    /** What must be added every tick to keep a player going at this speed, on the ground or in the air. */
    public static double keep(double speed, boolean ground) { return speed * (1 - (ground ? 0.6 * 0.91 : 0.91)); }

    /** A point on the way from a to b, {@code t} from 0 to 1, with a hump of this height halfway. */
    public static double[] arc(double[] a, double[] b, double height, double t) {
        double k = Math.max(0, Math.min(1, t));
        return new double[]{a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k + 4 * height * k * (1 - k), a[2] + (b[2] - a[2]) * k};
    }

    /** How high a thrown piece is after {@code t} ticks, never below the ground it came from. */
    public static double thrown(double up, double t) { return Math.max(0, up * t - GRAVITY * t * t / 2); }

    /** After how many ticks a thrown piece is back on the ground. */
    public static double airTime(double up) { return Math.max(0, 2 * up / GRAVITY); }

    /** How far down a dropped thing is, from 1 (up) to 0 (landed): it starts slow and lands hard. */
    public static double drop(double t) { double k = Math.max(0, Math.min(1, t)); return 1 - k * k; }

    /** From 0 to 1, fast at first and calm at the end. */
    public static double easeOut(double t) { double k = 1 - Math.max(0, Math.min(1, t)); return 1 - k * k * k; }

    /** 0 at the start, 1 in the middle part, 0 at the end; {@code edge} is the part of the time each side takes. */
    public static double swell(double t, double edge) {
        if (t <= 0 || t >= 1) return 0;
        return Math.min(1, Math.min(t, 1 - t) / edge);
    }

    /** How many pieces a ring of this size needs so that it looks round, between 8 and 28. */
    public static int ringPieces(double radius) { return Math.max(8, Math.min(28, (int) Math.round(radius * 4))); }
}
