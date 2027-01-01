package nl.kmc.chaos;

import org.bukkit.*;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/** The fairground dangers: pinball flippers, cannons and a bowling ball. */
final class Toys {

    private Toys() { }

    /** How many others are close to this one. */
    private static int around(List<double[]> at, int i, double near) { int n = 0; for (double[] q : at) if (Math.hypot(q[0] - at.get(i)[0], q[1] - at.get(i)[1]) < near) n++; return n; }

    /** The place with most people round it, or null when nobody is on the floor. */
    static double[] busiest(List<double[]> at, double near) {
        int best = -1, most = 0;
        for (int i = 0; i < at.size(); i++) { int n = around(at, i, near); if (n > most) { most = n; best = i; } }
        return best < 0 ? null : at.get(best);
    }

    /** Is a point swept by a flipper on (px, pz) that goes from angle a to b? */
    static boolean swept(double px, double pz, double a, double b, double length, double x, double z) {
        double dx = x - px, dz = z - pz, far = Math.hypot(dx, dz);
        if (far > length || far < 0.01) return false;
        double mid = (a + b) / 2, half = Math.abs(b - a) / 2 + Math.min(0.6, 0.75 / far);
        return Math.abs(Math.IEEEremainder(Math.atan2(dz, dx) - mid, Math.PI * 2)) < half;
    }

    // ── Flippers ──────────────────────────────────────────────────────────────

    /** Three flippers stand on the edge and take turns; the one that goes red strikes. Jump over it or run. */
    static final class Flippers extends Danger {
        private static final int TURN = 40, WARN = 24, STRIKE = 9;
        static final double REST = Math.toRadians(97), END = Math.toRadians(-25);
        private final BlockDisplay[] bar = new BlockDisplay[3], rubber = new BlockDisplay[3], knob = new BlockDisplay[3];
        private final double[] at = new double[3], was = new double[3];
        private final double base;
        private int busy = -1;
        Flippers(Stage s, Random rnd) {
            super(s, rnd);
            base = rnd.nextDouble() * Math.PI * 2;
            for (int i = 0; i < 3; i++) { bar[i] = part(Material.WHITE_CONCRETE); rubber[i] = part(Material.LIGHT_BLUE_CONCRETE); knob[i] = part(Material.IRON_BLOCK); at[i] = was[i] = REST; }
        }
        private double far() { return s.disc.reach() + 0.9; }
        private double length() { return s.disc.reach() * 0.9; }
        private double px(int i) { return Math.cos(base + i * Math.PI * 2 / 3) * far(); }
        private double pz(int i) { return Math.sin(base + i * Math.PI * 2 / 3) * far(); }
        /** The real angle: the way to the middle plus the turn of the flipper. */
        private double real(int i, double a) { return base + i * Math.PI * 2 / 3 + Math.PI + a; }
        @Override protected void move(List<Player> players, Hit hit) {
            int k = t % TURN;
            if (k == 1) { busy = (busy + 1) % 3; rubber[busy].setBlock(Material.RED_CONCRETE.createBlockData()); s.world.playSound(s.at(px(busy), 1, pz(busy)), Sound.BLOCK_PISTON_CONTRACT, 2f, 0.6f); }
            for (int i = 0; i < 3; i++) {
                was[i] = at[i];
                if (i == busy && k >= WARN && k < WARN + STRIKE) at[i] = REST + (END - REST) * (k - WARN + 1) / STRIKE;
                else if (i != busy || k < WARN) at[i] += Math.max(-0.12, Math.min(0.12, REST - at[i]));
            }
            if (k == WARN) s.world.playSound(s.at(px(busy), 1, pz(busy)), Sound.BLOCK_PISTON_EXTEND, 3f, 1.3f);
            if (k == WARN + STRIKE) rubber[busy].setBlock(Material.LIGHT_BLUE_CONCRETE.createBlockData());
            if (t % 2 == 0) for (int i = 0; i < 3; i++) {
                double shake = i == busy && k < WARN ? Math.sin(k * 2.4) * 0.05 : 0, a = real(i, at[i] + shake), len = length(), rise = Math.min(1, t / 16.0), y = 0.4 * rise - 1.2 * (1 - rise);
                Quaternionf q = new Quaternionf().rotateY((float) -a);
                Stage.put(bar[i], px(i) + Math.cos(a) * len / 2, y, pz(i) + Math.sin(a) * len / 2, q, len, 0.7, 0.9, 2);
                Stage.put(rubber[i], px(i) + Math.cos(a) * len / 2, y, pz(i) + Math.sin(a) * len / 2, new Quaternionf(q), len * 0.94, 0.45, 1.15, 2);
                Stage.put(knob[i], px(i), y + 0.15, pz(i), new Quaternionf(q), 1.8, 1.3, 1.8, 2);
            }
            if (k < WARN || k >= WARN + STRIKE) return;
            double a = real(busy, was[busy]), b = real(busy, at[busy]);
            for (Player p : players) {
                if (height(p) > 0.8 || height(p) < -1 || !swept(px(busy), pz(busy), a, b, length(), x(p), z(p))) continue;
                hit.on(p, Math.sin(b), -Math.cos(b), 0.95, 0.5);                // the way the tip goes: the angle gets smaller
                s.world.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 1.5f, 1.2f);
            }
        }
        @Override boolean threatens(double x, double z) { return busy >= 0 && t % TURN < WARN + STRIKE && swept(px(busy), pz(busy), real(busy, REST), real(busy, END), length(), x * 0.93, z * 0.93); }
    }

    // ── Cannons ───────────────────────────────────────────────────────────────

    /** Four cannons round the floor aim at the busiest place. Do not stand together. */
    static final class Cannons extends Danger {
        private static final int ROUND = 74, AIM = 42, FLY = 14;
        static final double NEAR = 4, BLAST = 3.3;
        private final BlockDisplay[] barrel = new BlockDisplay[4], foot = new BlockDisplay[4], ball = new BlockDisplay[4];
        private final BlockDisplay ring = part(Material.RED_CONCRETE), dot = part(Material.WHITE_CONCRETE), heart = part(Material.RED_CONCRETE);
        private double angle, r;
        private boolean aimed;
        Cannons(Stage s, Random rnd) { super(s, rnd); for (int i = 0; i < 4; i++) { barrel[i] = part(Material.BLACK_CONCRETE); foot[i] = part(Material.STRIPPED_OAK_LOG); ball[i] = part(Material.COAL_BLOCK); } }
        private double cx(int i) { return Math.cos(Math.PI / 4 + i * Math.PI / 2) * (s.disc.reach() + 3.2); }
        private double cz(int i) { return Math.sin(Math.PI / 4 + i * Math.PI / 2) * (s.disc.reach() + 3.2); }
        @Override protected void move(List<Player> players, Hit hit) {
            int k = (t - 1) % ROUND;
            if (k == 0) {
                List<double[]> at = new ArrayList<>();
                for (Player p : players) if (height(p) > -0.5 && Math.hypot(x(p), z(p)) < s.disc.reach()) at.add(new double[]{x(p), z(p)});
                double[] g = busiest(at, NEAR);
                aimed = g != null;
                if (aimed) { angle = Math.atan2(g[1], g[0]); r = Math.hypot(g[0], g[1]); }
                s.world.playSound(s.at(0, 3, 0), Sound.BLOCK_IRON_TRAPDOOR_OPEN, 3f, 0.5f);
            }
            double w = s.disc.turn(Math.max(1, Math.min(s.disc.rings, (int) (r / s.disc.edge[0]))));
            if (k < AIM + FLY) angle += w;
            double x = Math.cos(angle) * r, z = Math.sin(angle) * r, a2 = angle + 2 * w, nx = Math.cos(a2) * r, nz = Math.sin(a2) * r;
            if (t % 2 == 0) {
                double rise = Math.min(1, t / 16.0);
                for (int i = 0; i < 4; i++) {
                    double dx = nx - cx(i), dz = nz - cz(i), far = Math.max(0.1, Math.hypot(dx, dz)), back = k >= AIM && k < AIM + 6 ? 0.7 : 0, y = 0.9 - 5 * (1 - rise);
                    Vector3f from = new Vector3f((float) (cx(i) - dx / far * (1 + back)), (float) y, (float) (cz(i) - dz / far * (1 + back))), to = new Vector3f((float) (cx(i) + dx / far * (1.5 - back)), (float) (y + 1.5), (float) (cz(i) + dz / far * (1.5 - back)));
                    Stage.line(barrel[i], from, to, 1.3, 2);
                    Stage.put(foot[i], cx(i), y - 0.9, cz(i), new Quaternionf().rotateY((float) -Math.atan2(dz, dx)), 2.4, 1, 2, 2);
                    double f = (k + 2 - AIM) / (double) FLY;
                    if (k >= AIM && f <= 1) Stage.put(ball[i], cx(i) + dx * f, y + 1.5 * (1 - f) + 9 * 4 * f * (1 - f) / 2, cz(i) + dz * f, new Quaternionf().rotateXYZ(k * 0.3f, k * 0.2f, 0), 1, 1, 1, k < AIM + 2 ? 0 : 2); else hide(ball[i]);
                }
                if (aimed && k < AIM + FLY) {
                    double big = 2 * BLAST * Math.min(1, 0.35 + k / (double) AIM * 0.65);
                    Quaternionf q = new Quaternionf().rotateY((float) (t * 0.05));
                    Stage.put(ring, nx, 0.06, nz, q, big, 0.05, big, k <= 1 ? 0 : 2);
                    Stage.put(dot, nx, 0.08, nz, new Quaternionf(q), big * 0.66, 0.05, big * 0.66, k <= 1 ? 0 : 2);
                    Stage.put(heart, nx, 0.1, nz, new Quaternionf(q), big * 0.33, 0.05, big * 0.33, k <= 1 ? 0 : 2);
                } else { hide(ring); hide(dot); hide(heart); }
            }
            if (k < AIM && k % 10 == 0) s.world.playSound(s.at(x, 1, z), Sound.BLOCK_NOTE_BLOCK_HAT, 2f, 0.8f + k / 50f);
            if (k == AIM) for (int i = 0; i < 4; i++) { s.world.playSound(s.at(cx(i), 2, cz(i)), Sound.ENTITY_GENERIC_EXPLODE, 2f, 1.3f); s.world.spawnParticle(Particle.LARGE_SMOKE, s.at(cx(i), 2.6, cz(i)), 18, 0.5, 0.4, 0.5, 0.05); }
            if (k != AIM + FLY || !aimed) return;
            s.world.playSound(s.at(x, 0, z), Sound.ENTITY_GENERIC_EXPLODE, 3f, 0.8f);
            s.world.spawnParticle(Particle.EXPLOSION, s.at(x, 0.6, z), 6, 1.4, 0.3, 1.4, 0);
            for (Player p : players) if (Math.hypot(x(p) - x, z(p) - z) < BLAST && height(p) < 2.5) away(p, x, z, 0.95, 0.55, hit);
        }
        @Override boolean threatens(double x, double z) { return aimed && (t - 1) % ROUND < AIM + FLY && Math.hypot(x - Math.cos(angle) * r, z - Math.sin(angle) * r) < BLAST + 3; }
    }

    // ── Bowling ───────────────────────────────────────────────────────────────

    /** A bowling ball comes down a lane, and the players are the pins. */
    static final class Bowling extends Danger {
        private static final int WARN = 40;
        private static final double SPEED = 0.55, SIZE = 4, LANE = 4.6;
        private final BlockDisplay lane = part(Material.STRIPPED_BIRCH_LOG), arrow = part(Material.RED_CONCRETE);
        private final BlockDisplay[] ball = new BlockDisplay[3], holes = new BlockDisplay[3], pin = new BlockDisplay[6], stripe = new BlockDisplay[6];
        private double a, side;
        private int since, down;
        Bowling(Stage s, Random rnd) {
            super(s, rnd);
            for (int i = 0; i < 3; i++) { ball[i] = part(Material.BLUE_CONCRETE); holes[i] = part(Material.BLACK_CONCRETE); }
            for (int i = 0; i < 6; i++) { pin[i] = part(Material.WHITE_CONCRETE); stripe[i] = part(Material.RED_CONCRETE); }
        }
        /** The lane that hits most people: {angle, distance from the middle}. */
        static double[] aim(Random rnd, List<double[]> at, double reach) {
            double[] best = {0, 0};
            int most = -1;
            for (int i = 0; i < 14; i++) {
                double a = rnd.nextDouble() * Math.PI * 2, side = (rnd.nextDouble() - 0.5) * reach * 1.2;
                int n = 0;
                for (double[] q : at) if (Math.abs(-Math.sin(a) * q[0] + Math.cos(a) * q[1] - side) < LANE / 2) n++;
                if (n > most) { most = n; best = new double[]{a, side}; }
            }
            return best;
        }
        @Override protected void move(List<Player> players, Hit hit) {
            double far = s.disc.radius + 7;
            if (since == 0) {
                List<double[]> at = new ArrayList<>();
                for (Player p : players) at.add(new double[]{x(p), z(p)});
                double[] g = aim(rnd, at, s.disc.reach());
                a = g[0]; side = g[1]; down = 0;
                s.world.playSound(s.at(0, 2, 0), Sound.BLOCK_GRINDSTONE_USE, 3f, 0.5f);
            }
            since++;
            double go = -far + Math.max(0, since - WARN) * SPEED, ca = Math.cos(a), sa = Math.sin(a), x = ca * go - sa * side, z = sa * go + ca * side, r = SIZE / 2;
            double edge = Math.sqrt(Math.max(1, Math.pow(s.disc.reach(), 2) - side * side)), pins = edge + 3.2;
            if (t % 2 == 0) {
                Quaternionf q = new Quaternionf().rotateY((float) -a);
                double wide = LANE * Math.min(1, since / 12.0);
                Stage.put(lane, -sa * side, 0.05, ca * side, q, 2 * edge, 0.04, wide, 2);
                double slide = -edge + (since * 0.9) % (2 * edge);
                if (since < WARN) Stage.put(arrow, ca * slide - sa * side, 0.08, sa * slide + ca * side, new Quaternionf(q), 2.4, 0.04, 0.7, slide < -edge + 2 ? 0 : 2); else hide(arrow);
                double ahead = since < WARN ? 0 : 2 * SPEED, roll = (go + ahead) / r, bx = x + ca * ahead, bz = z + sa * ahead;
                for (int i = 0; i < 3; i++) {
                    Quaternionf turn = new Quaternionf().rotateY((float) -a).rotateZ((float) (-roll + i * Math.PI / 6)).rotateX((float) (i * Math.PI / 6));
                    Stage.put(ball[i], bx, r, bz, turn, SIZE * 0.76, SIZE * 0.76, SIZE * 0.76, since <= 2 ? 0 : 2);
                    Vector3f h = new Quaternionf().rotateY((float) -a).rotateZ((float) -roll).transform(new Vector3f((i - 1) * 0.5f, (float) r * 0.93f, i == 1 ? 0.5f : -0.2f));
                    Stage.put(holes[i], bx + h.x, r + h.y, bz + h.z, new Quaternionf().rotateY((float) -a).rotateZ((float) -roll), 0.42, 0.42, 0.42, since <= 2 ? 0 : 2);
                }
                for (int i = 0; i < 6; i++) {
                    int row = i == 0 ? 0 : i < 3 ? 1 : 2, in = i == 0 ? 0 : i < 3 ? i - 1 : i - 3;
                    double px = pins + row * 1.3, ps = side + (in - row / 2.0) * 1.5, fly = Math.max(0, go + ahead + r - px), up = fly > 0 ? fly * 0.9 - fly * fly * 0.05 : 0, out = (ps - side) * fly * 0.25;
                    double grow = Math.min(1, since / 10.0);
                    Quaternionf turn = new Quaternionf().rotateY((float) -a).rotateZ((float) (-fly * 0.35));
                    Stage.put(pin[i], ca * (px + fly * 0.5) - sa * (ps + out), up + 1.1 * grow, sa * (px + fly * 0.5) + ca * (ps + out), turn, 0.75 * grow, 2.2 * grow, 0.75 * grow, since <= 2 ? 0 : 2);
                    Stage.put(stripe[i], ca * (px + fly * 0.5) - sa * (ps + out), up + 1.5 * grow, sa * (px + fly * 0.5) + ca * (ps + out), new Quaternionf(turn), 0.8 * grow, 0.25 * grow, 0.8 * grow, since <= 2 ? 0 : 2);
                }
            }
            if (since > WARN && since % 6 == 0) s.world.playSound(s.at(x, 1, z), Sound.BLOCK_BASALT_STEP, 2.5f, 0.5f);
            if (since > WARN && go < pins - r && go + SPEED >= pins - r) s.world.playSound(s.at(x, 1, z), Sound.ENTITY_ITEM_BREAK, 3f, 0.6f);
            if (since > WARN) for (Player p : players) if (Math.hypot(x(p) - x, z(p) - z) < r + 0.4 && height(p) < SIZE) {
                double k = Math.signum(-sa * x(p) + ca * z(p) - side);
                hit.on(p, ca * 0.55 - sa * k * 0.85, sa * 0.55 + ca * k * 0.85, 0.85, 0.7);
                down++;
            }
            if (go <= far + 4) return;
            if (down >= 3) { for (Player p : players) game.strike(p, down); s.world.playSound(s.at(0, 3, 0), Sound.UI_TOAST_CHALLENGE_COMPLETE, 2f, 1.2f); }
            since = 0;
        }
        @Override boolean threatens(double x, double z) { return Math.abs(-Math.sin(a) * x + Math.cos(a) * z - side) < LANE / 2 + 0.5; }
    }
}
