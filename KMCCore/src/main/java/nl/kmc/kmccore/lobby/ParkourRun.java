package nl.kmc.kmccore.lobby;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * One run of the lobby parkour: step on the start to begin, touch the checkpoints in order, then the finish. Falling below the course
 * puts you back on the last checkpoint. Plain numbers, no Bukkit, so it is unit-testable.
 */
public final class ParkourRun {

    /** A spot of the course: a position and the height it counts for. */
    public record Spot(double x, double y, double z) {}

    public enum Kind { NONE, STARTED, CHECKPOINT, FINISHED, FELL }

    /** What an update did; {@code index} is the checkpoint number (1-based) and {@code ticks} the time of a finish. */
    public record Event(Kind kind, int index, long ticks) {
        static final Event NONE = new Event(Kind.NONE, 0, 0);
    }

    private final Spot start, finish;
    private final List<Spot> checkpoints;
    private final double radius, fallBelow;
    private boolean running;
    private int reached;
    private long startedAt;

    public ParkourRun(Spot start, List<Spot> checkpoints, Spot finish, double radius, double fallDepth) {
        this.start = start;
        this.checkpoints = List.copyOf(checkpoints);
        this.finish = finish;
        this.radius = radius;
        double low = Math.min(start.y(), finish.y());
        for (Spot c : checkpoints) low = Math.min(low, c.y());
        this.fallBelow = low - fallDepth;
    }

    public boolean running() { return running; }

    public int reached() { return reached; }

    public int checkpointCount() { return checkpoints.size(); }

    public long elapsed(long now) { return running ? now - startedAt : 0; }

    /** The spot a fallen player goes back to: the last checkpoint reached, else the start. */
    public Spot respawn() { return reached == 0 ? start : checkpoints.get(reached - 1); }

    private boolean near(Spot s, double x, double y, double z) {
        double dx = x - s.x(), dz = z - s.z();
        return dx * dx + dz * dz <= radius * radius && Math.abs(y - s.y()) <= 2.5;
    }

    /** Feed the player's position every so often; returns what happened. */
    public Event update(double x, double y, double z, long now) {
        if (!running) {
            if (near(start, x, y, z)) { running = true; reached = 0; startedAt = now; return new Event(Kind.STARTED, 0, 0); }
            return Event.NONE;
        }
        if (y < fallBelow) return new Event(Kind.FELL, reached, 0);
        if (reached < checkpoints.size() && near(checkpoints.get(reached), x, y, z)) {
            reached++;
            return new Event(Kind.CHECKPOINT, reached, now - startedAt);
        }
        if (reached == checkpoints.size() && near(finish, x, y, z)) {
            running = false;
            return new Event(Kind.FINISHED, reached, now - startedAt);
        }
        return Event.NONE;
    }

    public void cancel() { running = false; }

    /** The best times first: the top {@code n} of (player → ticks), fastest first. */
    public static List<Map.Entry<UUID, Long>> top(Map<UUID, Long> best, int n) {
        List<Map.Entry<UUID, Long>> l = new ArrayList<>(best.entrySet());
        l.sort(Map.Entry.comparingByValue(Comparator.naturalOrder()));
        return l.subList(0, Math.min(n, l.size()));
    }

    /** "m:ss.t" for a time in ticks (20 per second). */
    public static String clock(long ticks) {
        long t = Math.max(0, ticks);
        return String.format("%d:%02d.%d", t / 20 / 60, t / 20 % 60, (t % 20) / 2);
    }
}
