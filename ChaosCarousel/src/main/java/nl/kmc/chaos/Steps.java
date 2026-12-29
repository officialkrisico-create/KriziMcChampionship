package nl.kmc.chaos;

/**
 * How a player's own computer moves him, so that a push from the server can be added to his walking: every tick the push and his
 * walking are added to his speed, he moves, and then friction takes a part away.
 */
final class Steps {

    static final double GROUND = 0.6 * 0.91, ICE = 0.98 * 0.91, AIR = 0.91;

    private Steps() { }

    /** The push per tick that keeps somebody moving at this speed. */
    static double keep(double speed, double friction) { return speed * (1 - friction); }

    /** What the keys add to the speed in one tick: {x, z}. {@code forward} and {@code left} are -1, 0 or 1. */
    static double[] walk(int forward, int left, float yaw, double speed, boolean ground, boolean ice, boolean sprint, boolean sneak) {
        double f = forward * 0.98, l = left * 0.98, len = Math.hypot(f, l);
        if (len < 1e-6) return new double[2];
        if (len > 1) { f /= len; l /= len; }
        double a = ground ? speed * (ice ? 0.216 / (0.98 * 0.98 * 0.98) : 1) : sprint ? 0.026 : 0.02;
        if (sneak) a *= 0.3;
        double s = Math.sin(Math.toRadians(yaw)), c = Math.cos(Math.toRadians(yaw));
        return new double[]{(l * c - f * s) * a, (f * c + l * s) * a};
    }
}
