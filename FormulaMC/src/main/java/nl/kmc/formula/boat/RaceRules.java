package nl.kmc.formula.boat;

/** The plain arithmetic of a race: boost, slipstream, who sees whom, and when exactly a line was crossed. */
public final class RaceRules {

    private RaceRules() { }

    /**
     * Speed to aim for while boosting: 8% more every tick, up to {@code max} or, for a boat that was already
     * fast when the boost began, {@code factor} times that speed. Never slower than the boat already goes.
     */
    public static double boost(double speed, double startSpeed, double min, double max, double factor) {
        double top = Math.max(max, startSpeed * factor);
        return Math.max(speed, Math.min(top, Math.max(min, speed * 1.08 + 0.02)));
    }

    /**
     * Whether a racer drives in the wake of another: behind it, close to its line, and both in the same direction.
     *
     * @param dx,dz from the follower to the leader
     */
    public static boolean inWake(double dx, double dz, double vx, double vz, double leadVx, double leadVz,
                                 double minDist, double maxDist, double width, double minSpeed) {
        double speed = Math.hypot(vx, vz), lead = Math.hypot(leadVx, leadVz);
        if (speed < minSpeed || lead < minSpeed) return false;
        if ((vx * leadVx + vz * leadVz) / (speed * lead) < 0.85) return false;       // about 30 degrees
        double ux = leadVx / lead, uz = leadVz / lead;
        double behind = dx * ux + dz * uz, aside = Math.abs(dx * uz - dz * ux);
        return behind >= minDist && behind <= maxDist && aside <= width;
    }

    /** Whether a racer sees the stand-in car of another racer. */
    public static boolean seesCar(boolean solo, boolean limited, double distanceSquared, double radius) {
        return !solo && (!limited || distanceSquared <= radius * radius);
    }

    /** The moment within a poll at which part {@code t} (0..1) of the driven path was reached. */
    public static long crossedAt(long previousMs, long nowMs, double t) {
        return previousMs + Math.round((nowMs - previousMs) * Math.clamp(t, 0.0, 1.0));
    }
}
