package nl.kmc.blockball;

import java.util.ArrayList;
import java.util.List;

/** The last positions of the ball (a ring buffer), so a goal can be shown again. No Bukkit, so it is unit-testable. */
public final class BallTrail {

    public record Point(double x, double y, double z) {}

    private final int capacity;
    private final Point[] ring;
    private int next, size;

    public BallTrail(int capacity) {
        this.capacity = Math.max(2, capacity);
        this.ring = new Point[this.capacity];
    }

    public void record(double x, double y, double z) {
        ring[next] = new Point(x, y, z);
        next = (next + 1) % capacity;
        size = Math.min(size + 1, capacity);
    }

    public int size() { return size; }

    public void clear() { next = 0; size = 0; }

    /** The recorded positions, oldest first. */
    public List<Point> snapshot() {
        List<Point> out = new ArrayList<>(size);
        for (int i = 0; i < size; i++) out.add(ring[(next - size + i + capacity * 2) % capacity]);
        return out;
    }

    /** The position {@code fraction} (0 = the first, 1 = the last) of the way along a path, interpolated between the points. */
    public static Point at(List<Point> path, double fraction) {
        if (path.isEmpty()) return null;
        if (path.size() == 1) return path.get(0);
        double f = Math.max(0, Math.min(1, fraction)) * (path.size() - 1);
        int i = (int) Math.floor(f);
        if (i >= path.size() - 1) return path.get(path.size() - 1);
        double t = f - i;
        Point a = path.get(i), b = path.get(i + 1);
        return new Point(a.x() + (b.x() - a.x()) * t, a.y() + (b.y() - a.y()) * t, a.z() + (b.z() - a.z()) * t);
    }

    /** How many ticks a replay of {@code points} samples takes when each sample was {@code ticksPerSample} ticks and it runs at {@code speed} (1 = real time). */
    public static long replayTicks(int points, int ticksPerSample, double speed) {
        return Math.round(Math.max(0, points - 1) * ticksPerSample / Math.max(0.05, speed));
    }
}
