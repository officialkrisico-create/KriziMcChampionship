package nl.kmc.skybound;

import java.util.ArrayList;
import java.util.List;

/**
 * A moving obstacle. Where it is only depends on the game tick, so every runner meets exactly the same obstacle and
 * the server, the picture and the tests agree. No Bukkit.
 */
final class Obstacle {

    enum Type {
        /** An arm that turns round a point; jump over it or go around. */ SWEEPER,
        /** A block that moves up and down a line. */ SLIDER,
        /** Blocks that are there and not there in turn. */ BLINK;

        static Type parse(String s) {
            for (Type t : values()) if (t.name().equalsIgnoreCase(s)) return t;
            return null;
        }
    }

    /** What a runner gets when he is hit: a velocity. */
    record Push(double x, double y, double z) { }

    static final double BODY = 0.3, TALL = 1.8;

    final String id;
    final Type type;
    /** Middle of the bottom: of the hub (sweeper) or of the box at the start of its line (slider). */
    double x, y, z;
    /** Slider: the other end of its line. */
    double x2, y2, z2;
    /** Sweeper: length of an arm. */
    double length = 3;
    int arms = 2;
    /** Size: thickness of the arm, or the box (width along x, depth along z). */
    double width = 0.6, height = 0.6, depth = 0.6;
    /** Ticks for one full turn or for there and back. Negative = the other way round. */
    double period = 80;
    double phase = 0;
    double strength = 0.9;
    int onTicks = 60, offTicks = 40, warnTicks = 20;

    Obstacle(String id, Type type) { this.id = id; this.type = type; }

    double angle(double tick) { return 2 * Math.PI * (tick / period + phase); }

    /** The middle of the bottom of the slider. */
    double[] slide(double tick) {
        double t = 0.5 - 0.5 * Math.cos(2 * Math.PI * (tick / Math.abs(period) + phase));
        return new double[]{x + (x2 - x) * t, y + (y2 - y) * t, z + (z2 - z) * t};
    }

    /** BLINK: 2 = there, 1 = about to go, 0 = gone. */
    int state(long tick) {
        long cycle = onTicks + offTicks;
        long t = Math.floorMod(tick + Math.round(phase * cycle), cycle);
        return t >= onTicks ? 0 : t >= onTicks - warnTicks ? 1 : 2;
    }

    /** The fastest any point of it moves, in blocks per tick. */
    double speed() {
        return switch (type) {
            case SWEEPER -> 2 * Math.PI * length / Math.abs(period);
            case SLIDER -> Math.PI * Math.sqrt((x2 - x) * (x2 - x) + (y2 - y) * (y2 - y) + (z2 - z) * (z2 - z)) / Math.abs(period);
            case BLINK -> 0;
        };
    }

    /**
     * Did it touch somebody who went from a to b (feet, {x, y, z}) between two ticks? Both movements are followed in
     * steps of at most 0.15 block, so nothing passes through anything. Returns the push, or null.
     */
    Push hit(double tick0, double tick1, double[] a, double[] b) {
        if (type == Type.BLINK) return null;
        double move = Math.sqrt((b[0] - a[0]) * (b[0] - a[0]) + (b[1] - a[1]) * (b[1] - a[1]) + (b[2] - a[2]) * (b[2] - a[2]));
        int n = Math.max(1, Math.min(200, (int) Math.ceil((move + speed() * (tick1 - tick0)) / 0.15)));
        for (int i = 0; i <= n; i++) {
            double f = (double) i / n, t = tick0 + (tick1 - tick0) * f;
            double px = a[0] + (b[0] - a[0]) * f, py = a[1] + (b[1] - a[1]) * f, pz = a[2] + (b[2] - a[2]) * f;
            Push p = touches(t, px, py, pz);
            if (p != null) return p;
        }
        return null;
    }

    private Push touches(double t, double px, double py, double pz) {
        if (type == Type.SWEEPER) {
            if (py >= y + height || py + TALL <= y) return null;
            double an = angle(t), c = Math.cos(an), s = Math.sin(an), dx = px - x, dz = pz - z;
            double along = dx * c + dz * s, side = -dx * s + dz * c;
            if (Math.abs(side) > width / 2 + BODY || Math.abs(along) > length + BODY) return null;
            if (arms == 1 && along < -BODY) return null;
            double dir = Math.signum(period) * (along >= 0 ? 1 : -1);
            return new Push(-s * dir * strength, 0.35, c * dir * strength);
        }
        double[] at = slide(t);
        if (py >= at[1] + height || py + TALL <= at[1]) return null;
        if (Math.abs(px - at[0]) > width / 2 + BODY || Math.abs(pz - at[2]) > depth / 2 + BODY) return null;
        double[] next = slide(t + 0.5);
        double vx = next[0] - at[0], vz = next[2] - at[2], len = Math.hypot(vx, vz);
        if (len < 1e-3) {                                          // it turns around, or goes straight up: away from its middle
            vx = px - at[0]; vz = pz - at[2]; len = Math.hypot(vx, vz);
            if (len < 1e-3) { vx = 1; vz = 0; len = 1; }
        }
        return new Push(vx / len * strength, 0.35, vz / len * strength);
    }

    /** Can it ever touch somebody standing here? */
    boolean everTouches(double px, double py, double pz) {
        if (type == Type.BLINK) return false;
        double[] p = {px, py, pz};
        return hit(0, Math.abs(period), p, p) != null;
    }

    /** What makes this obstacle unusable or unfair on its own; empty = fine. */
    List<String> problems() {
        List<String> out = new ArrayList<>();
        if (type == Type.BLINK) {
            if (onTicks < 20 || offTicks < 5) out.add("moet minstens 1 s blijven staan en 0,25 s weg zijn");
            if (onTicks + offTicks > 1200) out.add("duurt te lang (hoogstens 60 s per keer)");
            return out;
        }
        if (Math.abs(period) < 10) out.add("beweegt te snel (period minstens 0,5 s)");
        if (width <= 0 || height <= 0 || depth <= 0 || width > 16 || height > 16 || depth > 16) out.add("heeft een onmogelijke maat");
        if (type == Type.SWEEPER && (length < 0.5 || length > 16)) out.add("heeft een arm van " + length + " (0,5 tot 16)");
        if (strength < 0 || strength > 3) out.add("duwt te hard (strength 0 tot 3)");
        if (out.isEmpty() && speed() > 1.5) out.add("beweegt te snel (" + String.format(java.util.Locale.ROOT, "%.1f", speed() * 20) + " blokken per seconde, hoogstens 30)");
        return out;
    }
}
