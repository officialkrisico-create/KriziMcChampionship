package nl.kmc.pyropanic;

import java.util.*;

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
    },

    // ── These run over the roof and hit one part after the other ──

    /** A dragon of fireworks low over the roof: one broad waving path from edge to edge. */
    DRAGON {
        @Override void fill(Shape s, Random r, double density) {
            double start = (r.nextDouble() - 0.5) * s.half, phase = r.nextDouble() * 6.28, length = 1.2 + r.nextDouble(), wide = Math.max(0.9, (s.half * 0.24 + 0.4) * density);
            for (double t = -s.half; t <= s.half; t += 0.5) {
                double off = start + Math.sin(phase + (t + s.half) / (2 * s.half) * length * 6.28) * s.half * 0.45, a = s.side >= 2 ? -t : t;
                s.now = (t + s.half) / (2 * s.half);
                double x = s.side % 2 == 0 ? off : a, z = s.side % 2 == 0 ? a : off;
                s.disc(x, z, wide);
                s.path.add(new double[]{x, z, s.now});
            }
            s.size = s.half;
        }
    },
    /** A screamer that bounces off the edges. */
    SCREAMER {
        @Override void fill(Shape s, Random r, double density) {
            double a = Math.PI / 2 * s.side + Math.toRadians(25 + r.nextInt(40)) * (r.nextBoolean() ? 1 : -1), x = -Math.cos(a) * s.half, z = -Math.sin(a) * s.half, dx = Math.cos(a) * 0.5, dz = Math.sin(a) * 0.5;
            int n = (int) Math.round(s.half * 2 * (s.half < 4 ? 2 : 7) * density);
            for (int i = 0; i <= n; i++) {
                s.now = (double) i / n;
                s.disc(x, z, Math.max(0.6, s.half * 0.08 + 0.3));
                s.path.add(new double[]{x, z, s.now});
                if (Math.abs(x + dx) > s.half) dx = -dx;
                if (Math.abs(z + dz) > s.half) dz = -dz;
                x += dx;
                z += dz;
            }
            s.size = s.half;
        }
    },
    /** Bundles of firecrackers joined by a fuse: a chain reaction. */
    CRACKERS {
        @Override void fill(Shape s, Random r, double density) {
            int n = s.half < 4 ? 3 : (int) Math.round(9 * density);
            for (int i = 0; i < n; i++) {
                int x = r.nextInt(2 * s.half + 1) - s.half, z = r.nextInt(2 * s.half + 1) - s.half;
                s.now = i / (n - 1.0);
                s.disc(x, z, Math.max(1, s.half * 0.24));
                s.path.add(new double[]{x, z, s.now});
            }
            s.size = s.half;
        }
    },
    /** A ground bloom: it spins in the middle and rings roll out, with safe rings in between. */
    BLOOM {
        @Override void fill(Shape s, Random r, double density) {
            s.at(r.nextInt(3) - 1, r.nextInt(3) - 1);
            int hit = s.half < 6 ? 1 : 2, safe = s.half < 6 ? 1 : density > 1.1 ? 2 : 3, in = s.half < 6 ? 0 : r.nextInt(2);
            double far = Math.hypot(s.half + 1, s.half + 1);
            for (int d = 0; d <= far; d++) if (Math.floorMod(d + in, hit + safe) < hit) { s.now = d / far; s.circle(d, 0.5); }
            s.path.add(new double[]{s.cx, s.cz, 0});
            s.size = s.half;
        }
    },
    /** A very long firecracker across the whole roof that comes at you, with gaps to slip through. */
    LINE {
        @Override void fill(Shape s, Random r, double density) {
            double gap = s.half < 4 ? 0.7 : Math.max(1.3, s.half * 0.19 / density), start = r.nextDouble() * 2 * s.half - s.half, wave = Math.min(4, s.half * 0.35), phase = r.nextDouble() * 6.28;
            int gaps = s.half >= 4 ? 2 : 1, wide = 2 * s.half + 1;
            for (int t = -s.half; t <= s.half; t++) {
                s.now = (t + s.half) / (2.0 * s.half);
                double g = start + Math.sin(phase + s.now * 4) * wave;
                for (int k = -s.half; k <= s.half; k++) {
                    boolean open = false;
                    for (int i = 0; i < gaps; i++) { double d = Math.abs(k - g - i * wide / 2.0) % wide; if (Math.min(d, wide - d) <= gap) open = true; }
                    int a = s.side >= 2 ? -t : t;
                    if (!open) { if (s.side % 2 == 0) s.tile(k, a); else s.tile(a, k); }
                }
                s.path.add(s.side % 2 == 0 ? new double[]{0, t, s.now} : new double[]{t, 0, s.now});
            }
            s.size = s.half;
        }
    },
    /** A cart full of fireworks tips over at the edge: a blot there, and rockets that skid over the roof. */
    CART {
        @Override void fill(Shape s, Random r, double density) {
            double a = Math.PI / 2 * s.side, ex = -Math.sin(a) * (s.half + 0.5), ez = Math.cos(a) * (s.half + 0.5);
            s.path.add(new double[]{ex, ez, 0});
            s.now = 0;
            s.disc(ex, ez, s.half * 0.3 + 0.8);
            int n = s.half < 4 ? 3 : (int) Math.round(7 * density);
            for (int i = 0; i < n; i++) {
                double b = a - Math.PI / 2 + Math.toRadians(140.0 * (i + 0.5) / n - 70 + r.nextInt(13) - 6), far = s.half * (1 + r.nextDouble());
                for (double d = 1; d <= far; d += 0.5) { s.now = d / (2 * s.half); s.disc(ex + Math.cos(b) * d, ez + Math.sin(b) * d, s.half < 6 ? 0.7 : 1); }
                s.path.add(new double[]{ex + Math.cos(b) * far, ez + Math.sin(b) * far, far / (2 * s.half)});
            }
            s.size = s.half;
        }
    },
    /** A rocket in the shape of the logo of a team, over the whole roof. */
    LOGO {
        @Override void fill(Shape s, Random r, double density) {
            for (int x = -s.half; x <= s.half; x++) for (int z = -s.half; z <= s.half; z++) if (s.mask[cell(x, z, s.half, s.side)]) s.tile(x, z);
            s.size = s.half;
        }
    };

    static final int LOGO_WIDE = 7, LOGO_TALL = 5;
    /** The mask when nobody gives one: a K. */
    static final boolean[] K = mask(".#..#..", ".#.#...", ".##....", ".#.#...", ".#..#..");

    static boolean[] mask(String... rows) { boolean[] b = new boolean[LOGO_WIDE * LOGO_TALL]; for (int i = 0; i < b.length; i++) b[i] = rows[i / LOGO_WIDE].charAt(i % LOGO_WIDE) == '#'; return b; }

    /** Which cell of a logo lies on this tile, for somebody who looks away from that side. */
    static int cell(int x, int z, int half, int side) {
        int a = switch (side) { case 0 -> x; case 1 -> z; case 2 -> -x; default -> -z; }, b = switch (side) { case 0 -> z; case 1 -> -x; case 2 -> -z; default -> x; }, wide = 2 * half + 1;
        return (b + half) * LOGO_TALL / wide * LOGO_WIDE + (a + half) * LOGO_WIDE / wide;
    }

    /** Hits part after part instead of everything at once. */
    public boolean runs() { return ordinal() >= DRAGON.ordinal() && this != LOGO; }

    abstract void fill(Shape s, Random r, double density);

    /** What is hit, seen from where, and where the middle of the shell is. */
    public static final class Shape {
        public final int half, side;
        public final BitSet tiles = new BitSet();
        public double cx, cz, size;
        /** For patterns that run: when a tile is hit and where the thing itself is, 0 = first, 1 = last. */
        final Map<Integer, Double> when = new HashMap<>();
        public final List<double[]> path = new ArrayList<>();
        double now;
        /** Which logo, and which cells of it hit. */
        int stamp = -1;
        boolean[] mask = K;
        /** After this many ticks the wind has moved it; {@link #before} is what was shown until then. */
        int gust;
        BitSet before;
        double[] blown;
        /** What this is a part of, or null. */
        Shape whole;

        Shape(int half, int side) { this.half = half; this.side = side; }

        void at(int x, int z) { cx = x; cz = z; }
        void tile(int x, int z) { if (Math.abs(x) <= half && Math.abs(z) <= half) { int i = Roof.index(x, z); if (!tiles.get(i)) when.put(i, now); tiles.set(i); } }

        /** The same attack in pieces: {@code n} parts of it, in the order in which they are hit. */
        List<Shape> parts(int n) {
            List<Shape> l = new ArrayList<>();
            for (int k = 0; k < n; k++) {
                Shape s = new Shape(half, side);
                s.cx = cx; s.cz = cz; s.size = size; s.whole = this;
                for (var e : when.entrySet()) if (Math.min(n - 1, (int) (e.getValue() * n)) == k) s.tiles.set(e.getKey());
                l.add(s);
            }
            return l;
        }

        /** The wind takes it along. */
        void blow(int dx, int dz, int after) {
            before = (BitSet) tiles.clone();
            tiles.clear();
            for (int i = before.nextSetBit(0); i >= 0; i = before.nextSetBit(i + 1)) if (Math.abs(Roof.x(i) + dx) <= half && Math.abs(Roof.z(i) + dz) <= half) tiles.set(Roof.index(Roof.x(i) + dx, Roof.z(i) + dz));
            cx += dx;
            cz += dz;
            gust = after;
            blown = new double[]{dx, dz};
        }

        private interface In { boolean hit(int x, int z); }
        private void where(In in) { for (int x = -half; x <= half; x++) for (int z = -half; z <= half; z++) if (in.hit(x, z)) tile(x, z); }
        void circle(double radius, double wide) { where((x, z) -> Math.abs(Math.hypot(x - cx, z - cz) - radius) <= wide); }
        void disc(double px, double pz, double radius) { where((x, z) -> Math.hypot(x - px, z - pz) <= radius); }
        void ray(double px, double pz, double dx, double dz, double wide) {
            where((x, z) -> (x - px) * dx + (z - pz) * dz > 0 && Math.abs((x - px) * dz - (z - pz) * dx) <= wide);
        }
    }

    /** @param half tiles on each side of the middle, side 0..3 = where the launcher is (0 = +z, 1 = -x, 2 = -z, 3 = +x) */
    public Shape make(int half, int side, double density, Random r) { return make(half, side, density, r, K); }

    Shape make(int half, int side, double density, Random r, boolean[] mask) {
        Shape s = new Shape(half, side);
        s.mask = mask;
        fill(s, r, density);
        return s;
    }
}
