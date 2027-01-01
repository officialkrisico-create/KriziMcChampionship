package nl.kmc.tnttag.managers;

/** Where the blocks of a mushroom cloud are. No Bukkit: {@code t} runs from 0 (the bang) to 1 (gone). */
final class Mushroom {

    static final int STEM = 12, CAP = 26, PARTS = STEM + CAP;
    /** How high the middle of the cap comes. */
    static final double HIGH = 12;

    private Mushroom() { }

    static double grow(double t) { double k = 1 - Math.max(0, Math.min(1, t * 1.25)); return 1 - k * k * k; }

    /** {x, y, z, size} of a block, from the spot of the bang. */
    static double[] part(int i, double t) {
        double g = grow(t), h = HIGH * g, fade = t < 0.75 ? 1 : Math.max(0.01, (1 - t) * 4), a = i * 2.399963;
        if (i < STEM) {
            double f = (double) i / STEM, flare = 1.3 * (1 - f) * (1 - f) + 0.45;
            return new double[]{Math.cos(a) * flare * g, 0.5 + f * h, Math.sin(a) * flare * g, (1.9 - 0.7 * f) * Math.min(1, t * 10 + 0.1) * fade};
        }
        int k = i - STEM;
        double roll = k * 1.9 + t * 7, wide = 3.6 * g + 0.3, thick = 1.7 * g;              // the cap rolls outwards over itself
        return new double[]{Math.cos(a) * (wide + Math.cos(roll) * thick), h + 1 + Math.sin(roll) * thick, Math.sin(a) * (wide + Math.cos(roll) * thick), (1.5 + k % 4 * 0.45) * (0.3 + 0.7 * g) * fade};
    }

    /** From which moment a block is smoke instead of fire. */
    static double cools(int i) { return 0.16 + (i * 7 % 10) * 0.025; }
}
