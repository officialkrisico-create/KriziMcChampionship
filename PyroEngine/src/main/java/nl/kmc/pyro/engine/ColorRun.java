package nl.kmc.pyro.engine;

import java.util.Arrays;

/** The colour of one star during its life: one colour, a gradient over several, or with dark stretches ({@link #DARK}). */
public final class ColorRun {

    /** The star burns but cannot be seen (ghost effects). */
    public static final int DARK = -1;

    private final int[] stops;

    public ColorRun(int... stops) {
        if (stops.length == 0) throw new IllegalArgumentException("a colour needs at least one stop");
        this.stops = stops.clone();
    }

    /** The colour at moment {@code t} (0 = start of its life, 1 = end). */
    public int at(double t) {
        if (stops.length == 1) return stops[0];
        double p = Math.max(0, Math.min(1, t)) * (stops.length - 1);
        int i = Math.min(stops.length - 2, (int) p);
        return mix(stops[i], stops[i + 1], p - i);
    }

    public int first() { return stops[0] == DARK && stops.length > 1 ? stops[1] : stops[0]; }

    /** Mixes light, not numbers (gamma 2.2), so red to green goes through yellow instead of through brown. */
    public static int mix(int a, int b, double t) {
        if (a == DARK || b == DARK) return t < 0.5 ? a : b;
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            double x = Math.pow((a >> shift & 255) / 255.0, 2.2), y = Math.pow((b >> shift & 255) / 255.0, 2.2);
            out |= (int) Math.round(Math.pow(x + (y - x) * t, 1 / 2.2) * 255) << shift;
        }
        return out;
    }

    /** The same colour, darker: a star that burns out. */
    public static int dim(int rgb, double f) {
        if (rgb == DARK) return DARK;
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) out |= (int) Math.round((rgb >> shift & 255) * Math.max(0, Math.min(1, f))) << shift;
        return out;
    }

    @Override public boolean equals(Object o) { return o instanceof ColorRun c && Arrays.equals(stops, c.stops); }
    @Override public int hashCode() { return Arrays.hashCode(stops); }
}
