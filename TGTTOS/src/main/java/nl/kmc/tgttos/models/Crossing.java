package nl.kmc.tgttos.models;

/** Checks the whole step a player took instead of only where it ended, so a fast player never jumps over a line. No Bukkit. */
public final class Crossing {

    private Crossing() { }

    /**
     * How far along the step from a to b (0 = at a, 1 = at b) the box is entered, or -1 when it is not touched.
     * Points are {x, y, z}.
     */
    public static double enters(double[] a, double[] b, double[] min, double[] max) {
        double from = 0, to = 1;
        for (int i = 0; i < 3; i++) {
            double d = b[i] - a[i];
            if (Math.abs(d) < 1e-9) {
                if (a[i] < min[i] || a[i] > max[i]) return -1;
                continue;
            }
            double t1 = (min[i] - a[i]) / d, t2 = (max[i] - a[i]) / d;
            from = Math.max(from, Math.min(t1, t2));
            to = Math.min(to, Math.max(t1, t2));
            if (from > to) return -1;
        }
        return from;
    }

    /** The shortest distance between the step from a to b and point p. */
    public static double distance(double[] a, double[] b, double[] p) {
        double len = 0, dot = 0;
        for (int i = 0; i < 3; i++) { len += (b[i] - a[i]) * (b[i] - a[i]); dot += (p[i] - a[i]) * (b[i] - a[i]); }
        double t = len < 1e-9 ? 0 : Math.max(0, Math.min(1, dot / len)), sum = 0;
        for (int i = 0; i < 3; i++) { double q = a[i] + t * (b[i] - a[i]) - p[i]; sum += q * q; }
        return Math.sqrt(sum);
    }
}
