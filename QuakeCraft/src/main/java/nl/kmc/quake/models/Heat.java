package nl.kmc.quake.models;

/** How hot a gun is: every shot heats it, it cools by itself, and at the top it refuses to fire until it is half cold. Plain numbers, no server. */
public final class Heat {

    private final double coolPerSecond;
    private double heat;
    private long at;
    private boolean jammed;

    public Heat(double coolPerSecond) { this.coolPerSecond = coolPerSecond; }

    /** 0 (cold) to 1. */
    public double level(long now) {
        if (now > at) { heat = Math.max(0, heat - coolPerSecond * (now - at) / 1000.0); at = now; }
        if (jammed && heat <= 0.5) jammed = false;
        return heat;
    }

    public boolean jammed(long now) { level(now); return jammed; }

    /** @return true when this shot was one too many */
    public boolean shot(long now, double amount) {
        level(now);
        heat = Math.min(1, heat + amount);
        return !jammed && heat >= 1 && (jammed = true);
    }

    public void cold() { heat = 0; jammed = false; }

    /** What it looks like: 0 cold, 1 glowing, 2 red hot. */
    public int look(long now) { double h = level(now); return jammed || h > 0.8 ? 2 : h > 0.45 ? 1 : 0; }
}
