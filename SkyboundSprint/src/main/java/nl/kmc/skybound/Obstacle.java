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
        /** A fist that waits in a wall, shoots out along its line and goes back slowly. */ PUNCH,
        /** A big ball that stands still: land on it and you bounce on, run into it and you bounce back. */ BALL,
        /** A wrecking ball on a rope that swings to and fro. */ HAMMER,
        /** Blocks that are there and not there in turn. */ BLINK,
        /** A log that rolls under your feet: its top carries you to the side. */ LOG,
        /** A conveyor belt that carries you along, with cones on it that knock you over. */ BELT,
        /** A rope bridge that swings: you slide to the side that hangs low. */ BRIDGE,
        /** A plank on a point that tips to the side where most people stand. */ SEESAW,
        /** A stone that sticks out of a wall and goes back in, in turn. */ STONE,
        /** A wall full of doors: some open, some are painted on. */ DOOR,
        /** A ring on a rope: grab it, swing, and let go. */ RING,
        /** A row of trampolines of which one is slack. */ TRAMPOLINE;

        static Type parse(String s) {
            for (Type t : values()) if (t.name().equalsIgnoreCase(s)) return t;
            return null;
        }
    }

    /** What a runner gets when he is hit: a velocity. */
    record Push(double x, double y, double z) { }

    static final double BODY = 0.3, TALL = 1.8;
    /** A fist: ticks to shoot out, to stay out and to go back. The rest of its period it waits. */
    static final double OUT = 5, HOLD = 6, RETURN = 24;

    final String id;
    final Type type;
    /** Middle of the bottom: of the hub (sweeper) or of the box at the start of its line (slider, punch). The middle of a ball; where the rope of a hammer hangs. */
    double x, y, z;
    /** Slider and punch: the other end of its line. */
    double x2, y2, z2;
    /** Sweeper: length of an arm. Hammer: length of the rope, to the middle of the ball. */
    double length = 3;
    int arms = 2;
    /** Size: thickness of the arm, or the box (width along x, depth along z). */
    double width = 0.6, height = 0.6, depth = 0.6;
    /** Ticks for one full turn or for there and back. Negative = the other way round. */
    double period = 80;
    double phase = 0;
    double strength = 0.9;
    /** Ball and hammer: size. */
    double radius = 2;
    /** Hammer: how far it swings to both sides, in degrees, and the direction (0 = along z, 90 = along x). */
    double swing = 50, yaw = 90;
    /** Ball: how hard you bounce up. */
    double up = 0.85;
    int onTicks = 60, offTicks = 40, warnTicks = 20;

    /** +1 or -1: the time of the moving obstacles can run backwards for a while. */
    int flow = 1;
    /** Seesaw: -1 to 1, which side hangs low, and how fast it tips. */
    double tilt = 0, tipping = 0;
    /** Doors: which ones can be opened, and until when they lie open or shake (in ticks). */
    boolean[] real = {};
    long[] openUntil = {}, shakeUntil = {};

    Obstacle(String id, Type type) { this.id = id; this.type = type; }

    double angle(double tick) { return 2 * Math.PI * (tick / period + phase); }

    /** The middle of the bottom of the slider. */
    double[] slide(double tick) {
        double t = type == Type.PUNCH ? reach(tick) : 0.5 - 0.5 * Math.cos(2 * Math.PI * (tick / Math.abs(period) + phase));
        return new double[]{x + (x2 - x) * t, y + (y2 - y) * t, z + (z2 - z) * t};
    }

    /** A fist: 0 = in the wall, 1 = all the way out. */
    double reach(double tick) {
        double p = Math.abs(period), t = tick + phase * p;
        t -= Math.floor(t / p) * p;
        return t < OUT ? t / OUT : t < OUT + HOLD ? 1 : Math.max(0, 1 - (t - OUT - HOLD) / RETURN);
    }

    /** The angle of the rope of a hammer, in radians. */
    double rope(double tick) { return Math.toRadians(swing) * Math.sin(angle(tick)); }

    /** The middle of the ball. */
    double[] ball(double tick) {
        if (type == Type.BALL) return new double[]{x, y, z};
        double a = rope(tick), w = Math.toRadians(yaw), side = Math.sin(a) * length;
        return new double[]{x + Math.sin(w) * side, y - Math.cos(a) * length, z + Math.cos(w) * side};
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
            case PUNCH -> Math.sqrt((x2 - x) * (x2 - x) + (y2 - y) * (y2 - y) + (z2 - z) * (z2 - z)) / OUT;
            case HAMMER, RING -> 2 * Math.PI * Math.toRadians(swing) * length / Math.abs(period);
            case LOG -> 2 * Math.PI * radius / Math.abs(period);
            case BELT, BRIDGE, SEESAW -> Math.abs(strength);
            case BLINK, BALL, STONE, DOOR, TRAMPOLINE -> 0;
        };
    }

    /**
     * Did it touch somebody who went from a to b (feet, {x, y, z}) between two ticks? Both movements are followed in
     * steps of at most 0.15 block, so nothing passes through anything. Returns the push, or null.
     */
    Push hit(double tick0, double tick1, double[] a, double[] b) {
        if (type == Type.BLINK || type == Type.LOG || type == Type.BRIDGE || type == Type.SEESAW || type == Type.STONE || type == Type.DOOR || type == Type.RING) return null;
        double move = Math.sqrt((b[0] - a[0]) * (b[0] - a[0]) + (b[1] - a[1]) * (b[1] - a[1]) + (b[2] - a[2]) * (b[2] - a[2]));
        int n = Math.max(1, Math.min(200, (int) Math.ceil((move + speed() * Math.abs(tick1 - tick0)) / 0.15)));
        for (int i = 0; i <= n; i++) {
            double f = (double) i / n, t = tick0 + (tick1 - tick0) * f;
            double px = a[0] + (b[0] - a[0]) * f, py = a[1] + (b[1] - a[1]) * f, pz = a[2] + (b[2] - a[2]) * f;
            Push p = type == Type.BELT ? cones(t, px, py, pz) : type == Type.TRAMPOLINE ? bounce(t, px, py, pz, b[1] - a[1]) : type == Type.BALL || type == Type.HAMMER ? ball(t, px, py, pz, b[0] - a[0], b[2] - a[2]) : touches(t, px, py, pz);
            if (p != null) return p;
        }
        return null;
    }

    /** The nearest point of a body to the middle of the ball decides whether it is touched, and from which side. */
    private Push ball(double t, double px, double py, double pz, double mx, double mz) {
        double[] c = ball(t);
        double dx = px - c[0], dz = pz - c[2], flat = Math.hypot(dx, dz), wide = Math.max(0, flat - BODY), low = Math.max(py, Math.min(c[1], py + TALL)) - c[1];
        if (wide * wide + low * low >= radius * radius) return null;
        if (type == Type.HAMMER) {
            double w = Math.toRadians(yaw), way = Math.cos(angle(t)) * period * flow >= 0 ? 1 : -1;
            return new Push(Math.sin(w) * way * strength, 0.4, Math.cos(w) * way * strength);
        }
        if (py > c[1] + radius * 0.45) {                              // on top: on in the direction he was going
            double go = Math.hypot(mx, mz);
            return go < 0.05 ? new Push(0, up, 0) : new Push(mx / go * strength, up, mz / go * strength);
        }
        if (flat < 1e-3) { dx = 1; dz = 0; flat = 1; }
        return new Push(dx / flat * 0.45, 0.15, dz / flat * 0.45);
    }

    private Push touches(double t, double px, double py, double pz) {
        if (type == Type.SWEEPER) {
            if (py >= y + height || py + TALL <= y) return null;
            double an = angle(t), c = Math.cos(an), s = Math.sin(an), dx = px - x, dz = pz - z;
            double along = dx * c + dz * s, side = -dx * s + dz * c;
            if (Math.abs(side) > width / 2 + BODY || Math.abs(along) > length + BODY) return null;
            if (arms == 1 && along < -BODY) return null;
            double dir = flow * Math.signum(period) * (along >= 0 ? 1 : -1);
            return new Push(-s * dir * strength, 0.35, c * dir * strength);
        }
        double[] at = slide(t);
        if (py >= at[1] + height || py + TALL <= at[1]) return null;
        if (Math.abs(px - at[0]) > width / 2 + BODY || Math.abs(pz - at[2]) > depth / 2 + BODY) return null;
        double[] next = slide(t + 0.5 * flow);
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
        double round = type == Type.BELT ? run() / Math.max(0.01, Math.abs(strength)) : Math.abs(period);
        for (double t = 0; t < round; t += 5) if (hit(t, t + 5, p, p) != null) return true;
        return false;
    }

    /** What makes this obstacle unusable or unfair on its own; empty = fine. */
    List<String> problems() {
        List<String> out = new ArrayList<>();
        if (type == Type.BLINK || type == Type.STONE) {
            if (onTicks < 20 || offTicks < 5) out.add("moet minstens 1 s blijven staan en 0,25 s weg zijn");
            if (onTicks + offTicks > 1200) out.add("duurt te lang (hoogstens 60 s per keer)");
            return out;
        }
        switch (type) {
            case LOG -> {
                if (run() < 2 || run() > 32) out.add("is " + run() + " lang (2 tot 32)");
                if (radius < 0.5 || radius > 4) out.add("heeft een onmogelijke maat (radius 0,5 tot 4)");
                else if (speed() > 0.16) out.add("rolt te snel: niemand blijft erop staan (period langer maken)");
                return out;
            }
            case BELT -> {
                if (Math.abs(x2 - x) < 1 || Math.abs(z2 - z) < 1 || Math.abs(x2 - x) > 128 || Math.abs(z2 - z) > 128) out.add("moet tussen pos1 en pos2 liggen (1 tot 128 blokken per kant)");
                if (strength < 0.01 || strength > 0.5) out.add("loopt met een onmogelijke snelheid (strength 0,01 tot 0,5 blok per tick)");
                if (arms < 0 || arms > 24) out.add("heeft te veel pionnen (arms 0 tot 24)");
                return out;
            }
            case BRIDGE, SEESAW -> {
                if (run() < 2 || run() > 32) out.add("is " + run() + " lang (2 tot 32)");
                if (width < 1 || width > 11) out.add("heeft een onmogelijke breedte (width 1 tot 11)");
                if (strength < 0 || strength > 0.2) out.add("duwt te hard om tegenin te lopen (strength 0 tot 0,2)");
                if (swing < 1 || swing > 30) out.add("kantelt te ver (swing 1 tot 30 graden)");
                if (type == Type.BRIDGE && Math.abs(period) < 20) out.add("zwaait te snel (period minstens 1 s)");
                return out;
            }
            case DOOR -> {
                if (arms < 2 || arms > 12) out.add("heeft 2 tot 12 deuren nodig (arms)");
                return out;
            }
            case TRAMPOLINE -> {
                if (arms < 2 || arms > 12) out.add("heeft 2 tot 12 trampolines nodig (arms)");
                if (width < 1 || width > 6) out.add("heeft een onmogelijke maat (width 1 tot 6)");
                if (strength < 0 || strength > 3 || up < 0.3 || up > 2) out.add("veert te hard (strength 0 tot 3, up 0,3 tot 2)");
                if (onTicks < 60) out.add("wisselt te vaak van slappe trampoline (on minstens 3 s)");
                return out;
            }
            default -> { }
        }
        if (type == Type.BALL || type == Type.HAMMER || type == Type.RING) {
            if (radius < 0.5 || radius > 6) out.add("heeft een onmogelijke maat (radius 0,5 tot 6)");
            if (strength < 0 || strength > 3 || up < 0 || up > 2) out.add("duwt te hard (strength 0 tot 3, up 0 tot 2)");
            if (type == Type.BALL) return out;
            if (length < 1 || length > 24) out.add("hangt aan een touw van " + length + " (1 tot 24)");
            if (swing < 1 || swing > 80) out.add("zwaait te ver (swing 1 tot 80 graden)");
        }
        if (type == Type.PUNCH && Math.abs(period) < OUT + HOLD + RETURN + 5) out.add("stompt te vaak (period minstens 2 s)");
        if (Math.abs(period) < 10) out.add("beweegt te snel (period minstens 0,5 s)");
        if (width <= 0 || height <= 0 || depth <= 0 || width > 16 || height > 16 || depth > 16) out.add("heeft een onmogelijke maat");
        if (type == Type.SWEEPER && (length < 0.5 || length > 16)) out.add("heeft een arm van " + length + " (0,5 tot 16)");
        if (type != Type.HAMMER && type != Type.RING && (strength < 0 || strength > 3)) out.add("duwt te hard (strength 0 tot 3)");
        if (out.isEmpty() && speed() > 1.5) out.add("beweegt te snel (" + String.format(java.util.Locale.ROOT, "%.1f", speed() * 20) + " blokken per seconde, hoogstens 30)");
        return out;
    }

    // ── What carries you ──────────────────────────────────────────────────────

    /** Does its line go along z (or along x)? */
    boolean alongZ() { return Math.abs(z2 - z) > Math.abs(x2 - x); }
    /** How long it is, in its own direction. */
    double run() {
        if (type == Type.BELT) { double w = Math.toRadians(yaw); return Math.abs(Math.sin(w)) * Math.abs(x2 - x) + Math.abs(Math.cos(w)) * Math.abs(z2 - z); }
        return Math.max(Math.abs(x2 - x), Math.abs(z2 - z));
    }

    /** Bridge: which side hangs low now, -1 to 1. Seesaw: the same, but the people decide. */
    double low(double tick) { return type == Type.SEESAW ? tilt : Math.sin(angle(tick)); }

    /** How a floor moves somebody who stands on it, {x, z} in blocks per tick; null = he does not stand on it. */
    double[] carry(double tick, double px, double py, double pz) {
        double loX = Math.min(x, x2), hiX = Math.max(x, x2), loZ = Math.min(z, z2), hiZ = Math.max(z, z2);
        switch (type) {
            case BELT -> {
                if (px < loX || px > hiX || pz < loZ || pz > hiZ || py < Math.min(y, y2) - 0.1 || py > Math.max(y, y2) + 0.3) return null;
                double w = Math.toRadians(yaw);
                return new double[]{Math.sin(w) * strength * flow, Math.cos(w) * strength * flow};
            }
            case LOG, BRIDGE, SEESAW -> {
                boolean along = alongZ();
                double side = along ? px - x : pz - z, at = along ? pz : px, half = (type == Type.LOG ? 0.5 : width / 2) + BODY;
                if (Math.abs(py - y) > 0.3 || Math.abs(side) > half || at < (along ? loZ : loX) - BODY || at > (along ? hiZ : hiX) + BODY) return null;
                double v = type == Type.LOG ? speed() * Math.signum(period) * flow * (along ? -1 : 1) : strength * low(tick);
                return along ? new double[]{v, 0} : new double[]{0, v};
            }
            default -> { return null; }
        }
    }

    /** One step of the seesaw. {@code weight}: how far from the middle everybody stands, added up. */
    void tip(double weight) {
        tipping = tipping * 0.9 + Math.max(-1, Math.min(1, weight / 6)) * 0.012;
        tilt += tipping;
        if (Math.abs(tilt) > 1) { tilt = Math.signum(tilt); tipping = 0; }
    }

    /** Cone {@code i} on the belt: {x, z}, and how big it is (it grows at the beginning and shrinks at the end). */
    double[] cone(int i, double tick) {
        double w = Math.toRadians(yaw), sx = Math.sin(w), sz = Math.cos(w), run = run(), wide = Math.abs(sx) > 0.5 ? Math.abs(z2 - z) : Math.abs(x2 - x);
        double at = i * run / arms + strength * tick + phase * run;
        at -= Math.floor(at / run) * run;
        double off = ((i * 0.618 + 0.25) % 1 - 0.5) * (wide - 1.6), cx = (x + x2) / 2, cz = (z + z2) / 2;
        return new double[]{cx + sx * (at - run / 2) + sz * off, cz + sz * (at - run / 2) + sx * off, Math.max(0, Math.min(1, Math.min(at, run - at) - 0.3))};
    }

    private Push cones(double t, double px, double py, double pz) {
        for (int i = 0; i < arms; i++) {
            double[] c = cone(i, t);
            if (c[2] < 0.9 || py > y + 1.1 || py + TALL < y || Math.hypot(px - c[0], pz - c[1]) > 0.4 + BODY) continue;
            double w = Math.toRadians(yaw);
            return new Push(Math.sin(w) * 0.55 * flow, 0.3, Math.cos(w) * 0.55 * flow);
        }
        return null;
    }

    // ── Trampolines ───────────────────────────────────────────────────────────

    /** The middle of trampoline {@code i}: {x, z}. */
    double[] mat(int i) { double f = arms < 2 ? 0 : (double) i / (arms - 1); return new double[]{x + (x2 - x) * f, z + (z2 - z) * f}; }

    /** Which one is slack now; another one every {@code on} seconds. */
    int slack(double tick) { long k = (long) Math.floor(tick / onTicks); return (int) Math.floorMod(id.hashCode() + k * 3 + k / arms, (long) arms); }

    private Push bounce(double t, double px, double py, double pz, double rising) {
        if (rising > 0.05 || py > y + 0.1 || py < y - 0.9) return null;
        for (int i = 0; i < arms; i++) {
            double[] m = mat(i);
            if (Math.abs(px - m[0]) > width / 2 + BODY || Math.abs(pz - m[1]) > width / 2 + BODY || i == slack(t)) continue;
            double w = Math.toRadians(yaw);
            return new Push(Math.sin(w) * strength, up, Math.cos(w) * strength);
        }
        return null;
    }

    // ── Rings ─────────────────────────────────────────────────────────────────

    /** How far the hands reach. */
    static final double REACH = 1.5;
    /** Somebody who hangs on a ring has his feet this far below it. */
    static final double HANG = 2;

    boolean grabs(double tick, double px, double py, double pz) {
        double[] c = ball(tick);
        return Math.hypot(px - c[0], pz - c[2]) < REACH && Math.abs(py + HANG - c[1]) < REACH;
    }

    /** Let go: on with the swing of the rope, and a bit in the direction of the course. */
    Push letGo(double tick) {
        double[] a = ball(tick - 0.5 * flow), b = ball(tick + 0.5 * flow);
        double w = Math.toRadians(yaw);
        return new Push((b[0] - a[0]) + Math.sin(w) * strength, up, (b[2] - a[2]) + Math.cos(w) * strength);
    }

    // ── Doors: two blocks wide with a post of one in between ──────────────────

    static final int DOOR = 3;

    /** Another choice of real doors: about half of them, never all and never none. */
    void shuffle(java.util.Random r) {
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < arms; i++) order.add(i);
        java.util.Collections.shuffle(order, r);
        real = new boolean[arms];
        openUntil = new long[arms];
        shakeUntil = new long[arms];
        for (int i = 0; i < Math.max(1, arms / 2); i++) real[order.get(i)] = true;
    }

    /** The lowest x and z block of door {@code i}. */
    int[] door(int i) { int a = (int) Math.floor(x), c = (int) Math.floor(z); return alongZ() ? new int[]{a, c + i * DOOR} : new int[]{a + i * DOOR, c}; }

    /** How far past the wall somebody is (negative = still in front of it). */
    double past(double px, double pz) { double w = Math.toRadians(yaw); return (px - Math.floor(x) - 0.5) * Math.sin(w) + (pz - Math.floor(z) - 0.5) * Math.cos(w); }

    /** The door somebody stands in front of or in, or -1. */
    int doorAt(double px, double py, double pz) {
        if (py < y - 0.5 || py > y + 3 || Math.abs(past(px, pz)) > 1.2) return -1;
        double at = alongZ() ? pz - Math.floor(z) : px - Math.floor(x);
        int i = (int) Math.floor((at + BODY) / DOOR);
        return i < 0 || i >= arms || at - i * DOOR > 2 + BODY ? -1 : i;
    }
}
