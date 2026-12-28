package nl.kmc.hitw.managers;

/**
 * How the platform gets smaller during a round. The whole plan is known in advance, so a wall that is still on its
 * way when the edge falls already has its opening above the part that stays.
 *
 * @param full     radius at the start of the round
 * @param min      smallest radius
 * @param step     blocks per step, 0 = never smaller
 * @param first    seconds until the first step
 * @param interval seconds between steps
 * @param warning  seconds the edge blinks before it falls
 */
public record ShrinkPlan(int full, int min, int step, double first, double interval, double warning) {

    public static ShrinkPlan of(boolean enabled, int full, int min, int step, double first, double interval, double warning) {
        return new ShrinkPlan(full, Math.min(full, Math.max(5, min)), enabled ? Math.max(0, step) : 0,
                Math.max(0, first), Math.max(1, interval), Math.max(0, Math.min(warning, Math.min(first, interval))));
    }

    /** Radius at round time {@code t} (seconds). */
    public int radiusAt(double t) {
        if (step == 0 || t < first) return full;
        int steps = 1 + (int) Math.floor((t - first) / interval + 1e-9);
        return (int) Math.max(min, full - (long) steps * step);
    }

    /** Is the edge about to fall at time {@code t}? */
    public boolean warns(double t) { return warning > 0 && radiusAt(t + warning) < radiusAt(t); }
}
