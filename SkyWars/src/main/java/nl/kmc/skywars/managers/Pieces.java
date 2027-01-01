package nl.kmc.skywars.managers;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The sums behind islands that move: in how few boxes one can be drawn, and how far it can go before it touches another. No server needed. */
final class Pieces {

    record Pos(int x, int y, int z) { Pos plus(int dx, int dy, int dz) { return new Pos(x + dx, y + dy, z + dz); } }
    record Box(int x, int y, int z, int w, int h, int d, int what) { int volume() { return w * h * d; } }
    record Column(int x, int z) { }
    record Shift(int dx, int dz) { }

    private Pieces() { }

    /** Sees the sky, or at least air, on one of its sides. */
    private static boolean open(Map<Pos, Integer> all, Pos p) {
        return !all.containsKey(p.plus(1, 0, 0)) || !all.containsKey(p.plus(-1, 0, 0)) || !all.containsKey(p.plus(0, 1, 0)) || !all.containsKey(p.plus(0, -1, 0)) || !all.containsKey(p.plus(0, 0, 1)) || !all.containsKey(p.plus(0, 0, -1));
    }

    /**
     * Boxes of one kind that cover everything you can see. What is inside may be covered by any kind, which makes the boxes bigger.
     * Kinds below 0 are blocks with a shape of their own: they are never joined. {@code longest}: the longest side of a box.
     */
    static List<Box> boxes(Map<Pos, Integer> all, int longest) {
        List<Pos> todo = new ArrayList<>();
        Set<Pos> inside = new HashSet<>();
        for (var e : all.entrySet()) if (open(all, e.getKey())) todo.add(e.getKey()); else if (e.getValue() >= 0) inside.add(e.getKey());
        todo.sort(Comparator.comparingInt(Pos::y).thenComparingInt(Pos::z).thenComparingInt(Pos::x));
        Set<Pos> done = new HashSet<>();
        List<Box> out = new ArrayList<>();
        for (Pos p : todo) {
            if (done.contains(p)) continue;
            int what = all.get(p), w = 1, h = 1, d = 1;
            if (what >= 0) {
                while (w < longest && fits(all, inside, done, p, w, 0, 0, 1, 1, 1, what)) w++;
                while (d < longest && fits(all, inside, done, p, 0, 0, d, w, 1, 1, what)) d++;
                while (h < longest && fits(all, inside, done, p, 0, h, 0, w, 1, d, what)) h++;
            }
            for (int x = 0; x < w; x++) for (int y = 0; y < h; y++) for (int z = 0; z < d; z++) done.add(p.plus(x, y, z));
            out.add(new Box(p.x, p.y, p.z, w, h, d, what));
        }
        return out;
    }

    private static boolean fits(Map<Pos, Integer> all, Set<Pos> inside, Set<Pos> done, Pos p, int x0, int y0, int z0, int w, int h, int d, int what) {
        boolean seen = false;
        for (int x = 0; x < w; x++) for (int y = 0; y < h; y++) for (int z = 0; z < d; z++) {
            Pos q = p.plus(x0 + x, y0 + y, z0 + z);
            if (done.contains(q)) return false;
            if (inside.contains(q)) continue;
            Integer k = all.get(q);
            if (k == null || k != what) return false;
            seen = true;
        }
        return seen;
    }

    /** As few boxes as {@code most}, by allowing longer ones step by step. */
    static List<Box> atMost(Map<Pos, Integer> all, int most) {
        List<Box> l = List.of();
        for (int longest : new int[]{3, 5, 8, 14}) { l = boxes(all, longest); if (l.size() <= most) return l; }
        l.sort(Comparator.comparingInt(Box::volume).reversed());
        return l.subList(0, most);
    }

    /** Slides every piece in a straight line to (cx, cz) until it touches what already lies there. The big ones go first, so they reach the middle; a small one that gets stuck between two others moves out of the way. */
    static List<Shift> dock(Set<Column> middle, List<Set<Column>> pieces, int cx, int cz) {
        Set<Column> taken = new HashSet<>(middle);
        Shift[] go = new Shift[pieces.size()];
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < go.length; i++) order.add(i);
        order.sort(Comparator.<Integer>comparingInt(i -> pieces.get(i).size() > 100 ? 0 : 1).thenComparingDouble(i -> { double[] m = mid(pieces.get(i)); return Math.hypot(m[0] - cx, m[1] - cz); }));
        for (int i : order) {
            double[] m = mid(pieces.get(i));
            double far = Math.hypot(cx - m[0], cz - m[1]);
            double dx = far > 1 ? (cx - m[0]) / far : 1, dz = far > 1 ? (cz - m[1]) / far : 0, from = 0;
            Shift last = new Shift(0, 0);
            while (from > -60 && !free(taken, pieces.get(i), last)) { from -= 0.5; last = new Shift((int) Math.round(dx * from), (int) Math.round(dz * from)); }
            for (double t = from + 0.5; t < far; t += 0.5) {
                Shift s = new Shift((int) Math.round(dx * t), (int) Math.round(dz * t));
                if (!free(taken, pieces.get(i), s)) break;
                last = s;
            }
            go[i] = last;
            for (Column c : pieces.get(i)) taken.add(new Column(c.x + last.dx, c.z + last.dz));
        }
        return List.of(go);
    }

    static boolean free(Set<Column> taken, Collection<Column> piece, Shift s) {
        for (Column c : piece) if (taken.contains(new Column(c.x + s.dx, c.z + s.dz))) return false;
        return true;
    }

    static double[] mid(Collection<Column> c) {
        int x1 = Integer.MAX_VALUE, z1 = x1, x2 = Integer.MIN_VALUE, z2 = x2;
        for (Column k : c) { x1 = Math.min(x1, k.x); x2 = Math.max(x2, k.x); z1 = Math.min(z1, k.z); z2 = Math.max(z2, k.z); }
        return new double[]{(x1 + x2) / 2.0, (z1 + z2) / 2.0};
    }

    /** Free places for new islands round (cx, cz), spread out; {@code free}: this far from everything that is there. */
    static List<Column> spots(Set<Column> taken, int cx, int cz, double from, double to, int free, int most) {
        List<Column> all = new ArrayList<>();
        List<double[]> tries = new ArrayList<>();
        for (int a = 0; a < 48; a++) for (double r = from; r <= to; r += 2) {
            int x = (int) Math.round(cx + Math.cos(a * Math.PI / 24) * r), z = (int) Math.round(cz + Math.sin(a * Math.PI / 24) * r);
            double near = free + 4;
            for (int dx = -free - 4; dx <= free + 4; dx++) for (int dz = -free - 4; dz <= free + 4; dz++) if (taken.contains(new Column(x + dx, z + dz))) near = Math.min(near, Math.hypot(dx, dz));
            if (near >= free) tries.add(new double[]{x, z, near});
        }
        tries.sort(Comparator.comparingDouble(t -> -t[2]));
        for (double[] t : tries) {
            if (all.size() >= most) break;
            if (all.stream().allMatch(c -> Math.hypot(c.x - t[0], c.z - t[1]) >= 14)) all.add(new Column((int) t[0], (int) t[1]));
        }
        return all;
    }
}
