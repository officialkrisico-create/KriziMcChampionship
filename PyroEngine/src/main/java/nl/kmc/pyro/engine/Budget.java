package nl.kmc.pyro.engine;

/**
 * How much may be drawn per tick, shared by everything that is playing. When there is too much, first the tails get
 * thinner (evenly, so nothing gets holes), then the stars.
 */
public final class Budget {

    public final int perTick;
    /** Share of the normal number of stars (0..1). */
    public final double quality;
    public final int maxStars;

    private int max;
    private double tailShare = 1;
    private int askedHeads, askedTails, askedHeadsBefore, askedTailsBefore, drawn;
    private double headRest, tailRest;
    private long dropped, total;
    private int peak;

    public Budget(int perTick, double quality, int maxStars) {
        this.perTick = perTick;
        this.quality = quality;
        this.maxStars = maxStars;
        this.max = perTick;
    }

    /** Temporarily fewer: many viewers or a slow server. Never more than {@link #perTick}. */
    public void limit(int most, double tails) {
        max = Math.max(20, Math.min(perTick, most));
        tailShare = tails;
    }

    /** Once per tick, before anything is drawn. */
    public void nextTick() {
        askedHeadsBefore = askedHeads;
        askedTailsBefore = askedTails;
        peak = Math.max(peak, drawn);
        askedHeads = askedTails = drawn = 0;
    }

    public boolean allow(boolean tail) {
        double share;
        if (tail) {
            askedTails++;
            share = Math.max(0.0, (double) (max - Math.min(max, askedHeadsBefore)) / Math.max(1, askedTailsBefore));
            tailRest += Math.min(1, share) * tailShare;
            if (tailRest < 1) { dropped++; return false; }
            tailRest -= 1;
        } else {
            askedHeads++;
            share = (double) max / Math.max(1, askedHeadsBefore);
            headRest += Math.min(1, share);
            if (headRest < 1) { dropped++; return false; }
            headRest -= 1;
        }
        if (drawn >= max) { dropped++; return false; }          // the first tick of something big: never over the limit
        drawn++;
        total++;
        return true;
    }

    public long dropped() { return dropped; }
    public long total() { return total; }
    public int peak() { return Math.max(peak, drawn); }
    public void resetStats() { dropped = total = 0; peak = 0; }
}
