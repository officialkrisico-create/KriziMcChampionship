package nl.kmc.tgttos.models;

import java.util.Locale;

/**
 * Something that moves on a map. SWING = a hammer on an arm that swings across the track, {@code x y z} is the point it hangs from. SPIN = a beam that
 * turns over the floor, {@code x y z} is its middle. RING = a hoop that gives whoever glides through it a push. {@code yaw} is the way the track goes.
 * Pure maths, no Bukkit: what you see and what hits you come from the same numbers.
 */
public record Obstacle(Kind kind, double x, double y, double z, float yaw, double length, int period, double phase) {

    public enum Kind { SWING, SPIN, RING }

    public static final double HEAD = 1.25, BEAM = 0.3, SWING_ANGLE = Math.toRadians(65);

    public String toText() {
        return String.format(Locale.ROOT, "%s;%.2f;%.2f;%.2f;%.1f;%.2f;%d;%.3f", kind.name().toLowerCase(Locale.ROOT), x, y, z, yaw, length, period, phase);
    }

    /** Reads {@link #toText}; null when it is not one. */
    public static Obstacle parse(String text) {
        try {
            String[] p = text.split(";");
            return new Obstacle(Kind.valueOf(p[0].trim().toUpperCase(Locale.ROOT)), Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]),
                    Float.parseFloat(p[4]), Double.parseDouble(p[5]), Math.max(10, Integer.parseInt(p[6].trim())), p.length > 7 ? Double.parseDouble(p[7]) : 0);
        } catch (RuntimeException e) { return null; }
    }

    /** The way across the track (x, z). */
    public double[] side() { double r = Math.toRadians(yaw); return new double[]{Math.cos(r), Math.sin(r)}; }

    public double angle(long tick) {
        double turn = 2 * Math.PI * ((double) (tick % period) / period + phase);
        return kind == Kind.SWING ? SWING_ANGLE * Math.sin(turn) : turn;
    }

    /** The middle of the hammer. */
    public double[] head(long tick) {
        double a = angle(tick);
        double[] s = side();
        return new double[]{x + s[0] * Math.sin(a) * length, y - Math.cos(a) * length, z + s[1] * Math.sin(a) * length};
    }

    /** Which way (x, z) somebody with his feet at this place is knocked, or null when he is not hit. */
    public double[] hit(long tick, double px, double py, double pz) {
        switch (kind) {
            case SWING -> {
                double[] h = head(tick);
                double r = HEAD + 0.4;
                if (Math.abs(px - h[0]) > r || Math.abs(pz - h[2]) > r || py > h[1] + HEAD || py + 1.8 < h[1] - HEAD) return null;
                double going = Math.cos(2 * Math.PI * ((double) (tick % period) / period + phase)) >= 0 ? 1 : -1;
                double[] s = side();
                return new double[]{s[0] * going, s[1] * going};
            }
            case SPIN -> {
                if (py > y + BEAM - 0.05 || py + 1.8 < y - BEAM) return null;
                double a = angle(tick), dx = px - x, dz = pz - z, ux = Math.cos(a), uz = Math.sin(a);
                double along = dx * ux + dz * uz, across = dz * ux - dx * uz;
                if (Math.abs(along) > length + 0.3 || Math.abs(across) > BEAM + 0.45) return null;
                double way = along >= 0 ? 1 : -1;
                return new double[]{-uz * way, ux * way};
            }
            default -> { return null; }
        }
    }

    /** Does the step from a to b go through this ring? */
    public boolean through(double[] a, double[] b) {
        return kind == Kind.RING && Crossing.distance(a, b, new double[]{x, y, z}) <= length;
    }
}
