package nl.kmc.adventure.models;

import org.bukkit.Location;

/**
 * A shortcut of the track: a gate (a two-corner box) on a route that skips the lap checkpoints {@code from + 1 .. to - 1}. A racer who has just
 * passed checkpoint {@code from} and runs through the gate gets those checkpoints credited, so the next one he needs is {@code to}. The route
 * itself (and how hard or risky it is) is built by the admin; the gate only makes it count. See {@code /ae shortcut}.
 */
public final class Shortcut {

    private final String id;
    private final int from, to;
    private final Location pos1, pos2;

    public Shortcut(String id, int from, int to, Location pos1, Location pos2) {
        this.id = id;
        this.from = from;
        this.to = to;
        this.pos1 = pos1 == null ? null : pos1.clone();
        this.pos2 = pos2 == null ? null : pos2.clone();
    }

    public String getId() { return id; }
    public int getFrom() { return from; }
    public int getTo() { return to; }
    public Location getPos1() { return pos1 == null ? null : pos1.clone(); }
    public Location getPos2() { return pos2 == null ? null : pos2.clone(); }

    /** True when both corners are set. */
    public boolean isComplete() { return pos1 != null && pos2 != null; }

    /** How many checkpoints the shortcut skips. */
    public int skipped() { return Math.max(0, to - from - 1); }

    public boolean contains(Location loc) {
        return isComplete() && loc != null && loc.getWorld() != null && new Checkpoint(0, pos1, pos2).contains(loc);
    }

    public Shortcut withPos1(Location l) { return new Shortcut(id, from, to, l, pos2); }

    public Shortcut withPos2(Location l) { return new Shortcut(id, from, to, pos1, l); }
}
