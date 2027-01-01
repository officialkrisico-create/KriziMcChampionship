package nl.kmc.formula.boat;

/** The gearbox of a race boat: eight gears over the speeds blue ice allows, in blocks per tick. Only for the sound and the dials. */
public final class Gears {

    private static final double[] FROM = {0, 0.25, 0.5, 0.8, 1.15, 1.6, 2.1, 2.7, 3.6};
    public static final int TOP = 8;

    private Gears() { }

    /** The gear for this speed (1..8); it shifts back only when the speed is clearly below the gear it is in. */
    public static int gear(double speed, int was) {
        int g = 1;
        while (g < TOP && speed >= FROM[g]) g++;
        return g == was - 1 && speed > FROM[was - 1] * 0.92 ? was : g;
    }

    /** How far the needle is in this gear, 0..1. */
    public static double revs(double speed, int gear) {
        double a = gear == 1 ? 0 : FROM[gear - 1] * 0.92, b = FROM[gear];
        return Math.clamp((speed - a) / (b - a), 0.0, 1.0);
    }

    /** The pitch of the engine: it climbs within a gear and falls back a bit at every shift. */
    public static float pitch(double speed, int gear) { return (float) Math.clamp(0.55 + gear * 0.07 + revs(speed, gear) * 0.55, 0.5, 2.0); }

    /** What the dial shows: a boat on ice that goes flat out does as much as a real racing car. */
    public static int kmh(double speed) { return (int) Math.round(speed * 93); }

    /** The angle between where the boat points and where it goes, in degrees (0..180). */
    public static double slip(float yaw, double vx, double vz) {
        double l = Math.hypot(vx, vz);
        if (l < 1e-6) return 0;
        double a = Math.toRadians(yaw);
        return Math.toDegrees(Math.acos(Math.clamp((-Math.sin(a) * vx + Math.cos(a) * vz) / l, -1.0, 1.0)));
    }
}
