package nl.kmc.pyropanic;

import java.util.BitSet;
import java.util.Random;

/**
 * Which tiles an attack hits. Every pattern is worked out on the roof as it is at that moment. {@code density} is 1 for
 * a normal attack and higher for a harder one. Nothing here knows about particles.
 */
public enum Pattern {

    /** Ring (and Double Ring on a big roof): every tile within one tile of a circle around a point near the middle. */
    RING {
        @Override void fill(Shape s, Random r, double density) {
            s.at(r.nextInt(3) - 1, r.nextInt(3) - 1);
            if (s.half < 5) { s.circle(1 + r.nextInt(s.half), 0.55); s.size = s.half; return; }
            double inner = 1.5 + r.nextDouble() * (s.half * 0.45 - 1.5), wide = 0.8 * density;
            s.circle(inner, wide);
            s.circle(inner + s.half * 0.5, wide);
            s.size = inner + s.half * 0.5;
        }
    },
    /** Fan: straight blades from a launcher at the edge, spread over the roof; between the blades it is safe. */
    FAN {
        @Override void fill(Shape s, Random r, double density) {
            double a = Math.PI / 2 * s.side, ex = -Math.sin(a) * (s.half + 1.5), ez = Math.cos(a) * (s.half + 1.5);
            int blades = s.half < 4 ? 3 : (int) Math.round(5 * density) + r.nextInt(2);
            double wide = Math.toRadians(75), turn = (r.nextDouble() - 0.5) * 0.5;
            for (int i = 0; i < blades; i++) {
                double b = turn + wide * ((double) i / (blades - 1) - 0.5);
                double dx = Math.sin(a) * Math.cos(b) - Math.cos(a) * Math.sin(b), dz = -Math.cos(a) * Math.cos(b) - Math.sin(a) * Math.sin(b);
                s.ray(ex, ez, dx, dz, s.half < 4 ? 0.6 : 0.75);
            }
            s.size = s.half;
        }
    },
    /** Rain: separate impacts of 3 by 3 tiles, spread at random. */
    RAIN {
        @Override void fill(Shape s, Random r, double density) {
            int side = 2 * s.half + 1, drops = Math.max(1, (int) Math.round(side * side * 0.45 * density / 9));
            for (int i = 0; i < drops; i++) s.disc(r.nextInt(side) - s.half, r.nextInt(side) - s.half, s.half < 4 ? 1 : 1.5);
            s.size = s.half;
        }
    },
    /** Crossette: an impact of 3 by 3 tiles that splits into four arms, straight or diagonal. */
    CROSSETTE {
        @Override void fill(Shape s, Random r, double density) {
            int n = s.half < 5 ? 1 : (int) Math.round(3 * density);
            for (int i = 0; i < n; i++) {
                int x = r.nextInt(s.half * 2 + 1) - s.half, z = r.nextInt(s.half * 2 + 1) - s.half, arm = Math.max(2, s.half);
                boolean diagonal = r.nextBoolean();
                if (i == 0) s.at(x, z);
                if (s.half >= 4) s.disc(x, z, 1.5);
                for (int k = -arm; k <= arm; k++) if (diagonal) { s.tile(x + k, z + k); s.tile(x + k, z - k); } else { s.tile(x + k, z); s.tile(x, z + k); }
            }
            s.size = s.half * 0.7;
        }
    },
    /** Flying Fish: waving paths from one edge to the other, two to three tiles wide. */
    FISH {
        @Override void fill(Shape s, Random r, double density) {
            int n = s.half < 4 ? 1 : (int) Math.round((s.half * 0.35 + 1) * density);
            for (int i = 0; i < n; i++) {
                double start = r.nextDouble() * 2 * s.half - s.half, phase = r.nextDouble() * 6.28, wave = 0.8 + r.nextDouble() * 1.8, length = 4 + r.nextDouble() * 4;
                for (double t = -s.half; t <= s.half; t += 0.5) {
                    double off = start + Math.sin(phase + t / length * 6.28) * Math.min(wave, s.half * 0.4);
                    if (s.side % 2 == 0) s.disc(off, t, 0.9); else s.disc(t, off, 0.9);
                }
            }
            s.size = s.half * 0.6;
        }
    },
    /** Mine: a full disc around one point. */
    MINE {
        @Override void fill(Shape s, Random r, double density) {
            int off = Math.max(1, s.half / 2);
            s.at(r.nextInt(2 * off + 1) - off, r.nextInt(2 * off + 1) - off);
            s.size = Math.max(1, s.half * (0.55 + 0.25 * r.nextDouble()) * Math.min(1.25, density));
            s.disc(s.cx, s.cz, s.size);
        }
    },
    /** Curtain (Waterfall): strips over the whole width, with safe strips in between. */
    CURTAIN {
        @Override void fill(Shape s, Random r, double density) {
            int hit = s.half < 4 ? 1 : 2 + r.nextInt(density > 1.1 ? 3 : 2), safe = s.half < 4 ? 1 : 2, from = r.nextInt(hit + safe);
            for (int a = -s.half; a <= s.half; a++) if (Math.floorMod(a + from, hit + safe) < hit) for (int b = -s.half; b <= s.half; b++) if (s.side % 2 == 0) s.tile(a, b); else s.tile(b, a);
            s.size = s.half;
        }
    };

    abstract void fill(Shape s, Random r, double density);

    /** What is hit, seen from where, and where the middle of the shell is. */
    public static final class Shape {
        public final int half, side;
        public final BitSet tiles = new BitSet();
        public double cx, cz, size;

        Shape(int half, int side) { this.half = half; this.side = side; }

        void at(int x, int z) { cx = x; cz = z; }
        void tile(int x, int z) { if (Math.abs(x) <= half && Math.abs(z) <= half) tiles.set(Roof.index(x, z)); }

        private interface In { boolean hit(int x, int z); }
        private void where(In in) { for (int x = -half; x <= half; x++) for (int z = -half; z <= half; z++) if (in.hit(x, z)) tile(x, z); }
        void circle(double radius, double wide) { where((x, z) -> Math.abs(Math.hypot(x - cx, z - cz) - radius) <= wide); }
        void disc(double px, double pz, double radius) { where((x, z) -> Math.hypot(x - px, z - pz) <= radius); }
        void ray(double px, double pz, double dx, double dz, double wide) {
            where((x, z) -> (x - px) * dx + (z - pz) * dz > 0 && Math.abs((x - px) * dz - (z - pz) * dx) <= wide);
        }
    }

    /** @param half tiles on each side of the middle, side 0..3 = where the launcher is (0 = +z, 1 = -x, 2 = -z, 3 = +x) */
    public Shape make(int half, int side, double density, Random r) {
        Shape s = new Shape(half, side);
        fill(s, r, density);
        return s;
    }
}
