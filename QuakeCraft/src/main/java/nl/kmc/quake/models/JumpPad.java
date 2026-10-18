package nl.kmc.quake.models;

import org.bukkit.Location;

/**
 * A single jump pad: the block location plus its own launch strength.
 *
 * <p>Each pad stores its vertical launch velocity (computed from a target
 * height in blocks) and a forward boost, so different pads can throw players
 * different distances — one pad 3 blocks up, another 7, etc.
 */
public final class JumpPad {

    private final Location location;
    private final double   verticalVelocity;
    private final double   forward;
    private final double   targetHeight; // kept for display in /qc listjumppads

    public JumpPad(Location location, double verticalVelocity, double forward, double targetHeight) {
        this.location         = location;
        this.verticalVelocity = verticalVelocity;
        this.forward          = forward;
        this.targetHeight     = targetHeight;
    }

    public Location getLocation()         { return location; }
    public double   getVerticalVelocity() { return verticalVelocity; }
    public double   getForward()          { return forward; }
    public double   getTargetHeight()     { return targetHeight; }

    /**
     * Peak height (blocks) of a player launched upward at {@code velocity}: the real per-tick
     * physics of a player (gravity 0.08, then drag 0.98), so the number is what the player really climbs.
     */
    public static double peakHeight(double velocity) {
        double y = 0, v = velocity;
        for (int i = 0; i < 400 && v > 0; i++) {
            y += v;
            v = (v - 0.08) * 0.98;
        }
        return y;
    }

    /**
     * Converts a desired jump height (in blocks) into the initial vertical velocity needed, by
     * searching the real player physics ({@link #peakHeight}) — so "8" really is about 8 blocks.
     */
    public static double heightToVelocity(double heightBlocks) {
        double target = Math.max(0.5, Math.min(60.0, heightBlocks));
        double lo = 0, hi = 5;
        for (int i = 0; i < 40; i++) {
            double mid = (lo + hi) / 2;
            if (peakHeight(mid) < target) lo = mid; else hi = mid;
        }
        return hi;
    }

    public boolean matchesBlock(Location blockLoc) {
        return blockLoc != null
                && location.getWorld() != null
                && location.getWorld().equals(blockLoc.getWorld())
                && location.getBlockX() == blockLoc.getBlockX()
                && location.getBlockY() == blockLoc.getBlockY()
                && location.getBlockZ() == blockLoc.getBlockZ();
    }
}
