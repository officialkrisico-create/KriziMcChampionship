package nl.kmc.quake.models;

import java.util.ArrayDeque;
import java.util.Deque;

/** The wall of light behind a light cycle: a row of straight pieces; the oldest disappears. */
public final class Trail {

    public static final double HIGH = 1.5, LONGEST = 6;

    /** One straight piece. {@code tag}: whatever draws it. */
    public static final class Piece {
        public double x1, y, z1, x2, z2;
        public Object tag;
        double length() { return Math.hypot(x2 - x1, z2 - z1); }
    }

    private final int max;
    private final Deque<Piece> pieces = new ArrayDeque<>();

    public Trail(int max) { this.max = max; }
    public Deque<Piece> pieces() { return pieces; }

    /** The cycle went from here to there. @return the piece that fell off at the end, or null */
    public Piece ride(double x1, double y, double z1, double x2, double z2) {
        Piece last = pieces.peekLast();
        double dx = x2 - x1, dz = z2 - z1, d = Math.hypot(dx, dz);
        if (d < 1e-6) return null;
        if (last != null && Math.abs(last.y - y) < 0.01 && last.length() > 1e-6 && last.length() + d <= LONGEST
                && ((last.x2 - last.x1) * dx + (last.z2 - last.z1) * dz) / (last.length() * d) > 0.995 && Math.hypot(last.x2 - x1, last.z2 - z1) < 0.3) {
            last.x2 = x2; last.z2 = z2;
            return null;
        }
        Piece p = new Piece();
        p.x1 = x1; p.y = y; p.z1 = z1; p.x2 = x2; p.z2 = z2;
        pieces.add(p);
        return pieces.size() > max ? pieces.poll() : null;
    }

    /** Somebody with his feet at (x, y, z) touches the wall. */
    public boolean touches(double x, double y, double z, double thick) {
        for (Piece p : pieces) {
            if (y > p.y + HIGH || y + 1.5 < p.y) continue;
            double dx = p.x2 - p.x1, dz = p.z2 - p.z1, len = dx * dx + dz * dz;
            double t = len < 1e-9 ? 0 : Math.max(0, Math.min(1, ((x - p.x1) * dx + (z - p.z1) * dz) / len));
            if (Math.hypot(x - p.x1 - t * dx, z - p.z1 - t * dz) < thick) return true;
        }
        return false;
    }
}
