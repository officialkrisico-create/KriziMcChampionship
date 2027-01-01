package nl.kmc.chaos;

import org.bukkit.*;
import org.bukkit.entity.BlockDisplay;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/**
 * The fair round the carousel, as far as it moves. Every rule comes from one of the eight attractions: when the wheel has chosen, a beam goes
 * from there to the wheel, and while the rule lasts that attraction goes wild. What stands still is built by {@link Funfair}.
 */
final class Fair {

    /** The attractions, each an eighth further round; the first lies to the east. */
    enum Ride { FERRIS, SWING, DROP, SHIP, STRIKER, GHOST, CANNON, CAKE;
        double angle() { return ordinal() * Math.PI / 4; } }

    /** How far from the middle they stand, and where the ground is. */
    static final int FAR = 46, GROUND = -28;
    /** The track of the train. */
    static final double TRACK = 33;
    static double track(double a) { return -17 + 4 * Math.sin(3 * a); }

    static Ride of(Rule r) {
        return switch (r) {
            case FASTER, FLIP, RINGS, TWIN, FAST, ICE, NO_SPRINT -> Ride.FERRIS;
            case LOW_GRAVITY, BOUNCY, WIND, TRAMPOLINE, CHAINED, WAVE -> Ride.SWING;
            case SKYFALL, HOLE, TRAPDOORS, TOWER, SPIRAL, VANISH, BLACK_HOLE -> Ride.DROP;
            case SLIDE, REVERSED, MAGNET, SWAP, KEEP_MOVING -> Ride.SHIP;
            case HAMMER, DOUBLE_PUSH, HEAVY, GIANT, NO_JUMP, ARMS -> Ride.STRIKER;
            case COPIES, EYE, LIAR, SECRET, SAME_LOOK, TINY -> Ride.GHOST;
            case CANNONS, METEORS, FLIPPERS, BALL, BOWLING, APART -> Ride.CANNON;
            case CAKE, DONUT, PIANO, SAFE_COLOR -> Ride.CAKE;
        };
    }

    private static final Material[] BRIGHT = {Material.RED_CONCRETE, Material.YELLOW_CONCRETE, Material.LIME_CONCRETE, Material.LIGHT_BLUE_CONCRETE, Material.MAGENTA_CONCRETE, Material.ORANGE_CONCRETE};
    private static final int STEP = Stage.STEP;

    private final Stage s;
    private final Random rnd = new Random();
    private final Map<Ride, List<BlockDisplay>> parts = new EnumMap<>(Ride.class);
    private final List<BlockDisplay> train = new ArrayList<>();
    private final Set<Ride> wild = EnumSet.noneOf(Ride.class);
    /** How wild every ride is now, 0..1, and how far it has gone. */
    private final Map<Ride, double[]> going = new EnumMap<>(Ride.class);
    private record Ray(BlockDisplay core, BlockDisplay glass, Ride from, int[] age) { }
    private final List<Ray> rays = new ArrayList<>();
    private double ride;
    private int t;

    Fair(Stage s) {
        this.s = s;
        for (Ride r : Ride.values()) { parts.put(r, new ArrayList<>()); going.put(r, new double[]{0, rnd.nextDouble() * 6}); }
        for (int i = 0; i < 12; i++) add(Ride.FERRIS, i % 2 == 0 ? Material.WHITE_CONCRETE : Material.OCHRE_FROGLIGHT);          // rim
        for (int i = 0; i < 6; i++) add(Ride.FERRIS, Material.LIGHT_GRAY_CONCRETE);
        for (int i = 0; i < 12; i++) add(Ride.FERRIS, BRIGHT[i % 6]);
        for (int i = 0; i < 4; i++) add(Ride.SWING, i % 2 == 0 ? Material.RED_CONCRETE : Material.YELLOW_CONCRETE);
        for (int i = 0; i < 10; i++) { add(Ride.SWING, Material.LIGHT_GRAY_CONCRETE); add(Ride.SWING, BRIGHT[i % 6]); }
        for (int i = 0; i < 4; i++) add(Ride.DROP, i % 2 == 0 ? Material.PURPLE_CONCRETE : Material.LIME_CONCRETE);
        add(Ride.SHIP, Material.SPRUCE_PLANKS); add(Ride.SHIP, Material.DARK_OAK_PLANKS); add(Ride.SHIP, Material.DARK_OAK_PLANKS); add(Ride.SHIP, Material.GOLD_BLOCK); add(Ride.SHIP, Material.IRON_BLOCK); add(Ride.SHIP, Material.IRON_BLOCK); add(Ride.SHIP, Material.RED_WOOL);
        add(Ride.STRIKER, Material.GOLD_BLOCK); add(Ride.STRIKER, Material.STRIPPED_OAK_LOG); add(Ride.STRIKER, Material.IRON_BLOCK);
        for (int i = 0; i < 4; i++) { add(Ride.GHOST, Material.WHITE_CONCRETE); add(Ride.GHOST, Material.WHITE_WOOL); add(Ride.GHOST, Material.BLACK_CONCRETE); }
        add(Ride.CANNON, Material.RED_CONCRETE); add(Ride.CANNON, Material.GOLD_BLOCK); add(Ride.CANNON, Material.LIME_CONCRETE);
        for (int k = 0; k < 3; k++) for (int i = 0; i < 4; i++) add(Ride.CAKE, k == 1 ? Material.PINK_CONCRETE : i % 2 == 0 ? Material.WHITE_CONCRETE : Material.BROWN_TERRACOTTA);
        for (int i = 0; i < 6; i++) { add(Ride.CAKE, BRIGHT[i]); add(Ride.CAKE, Material.SHROOMLIGHT); }
        for (int i = 0; i < 6; i++) train.add(s.box(i == 0 ? Material.BLACK_CONCRETE : BRIGHT[i % 6]));
        tick();
    }

    private void add(Ride r, Material m) { parts.get(r).add(s.box(m)); }

    /** A point of a ride: outwards from its middle, sideways and its height. */
    private static Vector3f at(Ride r, double out, double side, double h) {
        double c = Math.cos(r.angle()), q = Math.sin(r.angle());
        return new Vector3f((float) (c * (FAR + out) - q * side), (float) h, (float) (q * (FAR + out) + c * side));
    }
    private static Quaternionf turn(Ride r) { return new Quaternionf().rotateY((float) -r.angle()); }

    private void box(Ride r, int i, double out, double side, double h, Quaternionf q, double sx, double sy, double sz) {
        Vector3f v = at(r, out, side, h);
        Stage.put(parts.get(r).get(i), v.x, v.y, v.z, turn(r).mul(q), sx, sy, sz, STEP);
    }

    /** Where the beam of a ride starts. */
    static Vector3f top(Ride r) {
        return switch (r) { case FERRIS -> at(r, 0, 0, 12); case SWING -> at(r, 0, 0, -2); case DROP -> at(r, 0, 0, 14); case SHIP -> at(r, 0, 0, -8); case STRIKER -> at(r, 0, 0, 2); case GHOST -> at(r, 0, 0, -6); case CANNON -> at(r, -3, 0, -12); case CAKE -> at(r, 0, 0, -8); };
    }

    boolean isWild(Ride r) { return wild.contains(r); }

    /** The wheel has chosen: these rides send their rule. */
    void send(Collection<Rule> rules) {
        for (Rule q : rules) {
            Ride r = of(q);
            wild.add(r);
            Material m = BRIGHT[r.ordinal() % 6];
            rays.add(new Ray(s.box(Material.WHITE_CONCRETE), s.box(Material.valueOf(m.name().replace("CONCRETE", "STAINED_GLASS"))), r, new int[1]));
            Vector3f v = top(r);
            s.world.playSound(s.at(v.x, v.y, v.z), Sound.BLOCK_BEACON_ACTIVATE, 4f, 1.5f);
        }
    }

    void calm() { wild.clear(); }

    /** Every four ticks: sends where everything is four ticks later. */
    void tick() {
        t += STEP;
        for (Ride r : Ride.values()) {
            double[] g = going.get(r);
            g[0] += ((wild.contains(r) ? 1 : 0) - g[0]) * 0.12;
            g[1] += STEP * (1 + 4 * g[0]);                                       // the clock of this ride
            move(r, g[1], g[0]);
            if (wild.contains(r) && t % 12 == 0) { Vector3f v = top(r); s.world.spawnParticle(Particle.FIREWORK, s.at(v.x, v.y, v.z), 30, 2.5, 2.5, 2.5, 0.12); }
        }
        ride += STEP * (0.008 + 0.006 * Math.min(3, wild.size()));
        for (int i = 0; i < train.size(); i++) {
            double a = ride - i * 0.115, h = track(a), slope = Math.atan(12 * Math.cos(3 * a) / TRACK);
            Stage.put(train.get(i), Math.cos(a) * TRACK, h + 1.6, Math.sin(a) * TRACK, new Quaternionf().rotateY((float) (-a - Math.PI / 2)).rotateZ((float) slope), 3, i == 0 ? 2.2 : 1.5, 2, STEP);
        }
        for (Iterator<Ray> it = rays.iterator(); it.hasNext(); ) {
            Ray y = it.next();
            int n = y.age[0] += STEP;
            if (n > 44) { y.core.remove(); y.glass.remove(); it.remove(); continue; }
            Vector3f from = top(y.from), goal = new Vector3f(0, (float) (s.disc.radius * 0.5 + 2), 0);
            double f = Math.min(1, n / 12.0), wide = n > 32 ? Math.max(0.01, 1 - (n - 32) / 12.0) : 1;
            Vector3f to = new Vector3f(from).lerp(goal, (float) f);
            Stage.line(y.core, from, to, 0.35 * wide, n <= STEP ? 0 : STEP);
            Stage.line(y.glass, from, to, 0.9 * wide, n <= STEP ? 0 : STEP);
        }
    }

    private void move(Ride r, double c, double w) {
        Quaternionf none = new Quaternionf();
        switch (r) {
            case FERRIS -> {
                double R = 17, mid = -6, a = c * 0.006, len = 2 * R * Math.tan(Math.PI / 12) * 1.02;
                for (int i = 0; i < 12; i++) { double q = a + (i + 0.5) * Math.PI / 6; box(r, i, 0, Math.cos(q) * R, mid + Math.sin(q) * R, new Quaternionf().rotateX((float) -(q + Math.PI / 2)), 1, 0.9, len); }
                for (int i = 0; i < 6; i++) { double q = a + i * Math.PI / 6; box(r, 12 + i, 0, 0, mid, new Quaternionf().rotateX((float) -q), 0.5, 0.45, 2 * R); }
                for (int i = 0; i < 12; i++) { double q = a + i * Math.PI / 6; box(r, 18 + i, 0, Math.cos(q) * (R + 0.4), mid + Math.sin(q) * (R + 0.4) - 1.7, none, 2.8, 2.2, 2.4); }
            }
            case SWING -> {
                double a = c * 0.02, tilt = 0.45 + 0.7 * w, top = -8;
                for (int i = 0; i < 4; i++) box(r, i, 0, 0, top, new Quaternionf().rotateY((float) (-a - i * Math.PI / 4)), 11, 1.6, 11 * Math.tan(Math.PI / 8));
                for (int i = 0; i < 10; i++) {
                    double q = a + i * Math.PI / 5, in = 5, rope = 9, far = in + Math.sin(tilt) * rope, h = top - 0.6 - Math.cos(tilt) * rope;
                    Stage.line(parts.get(r).get(4 + i * 2), at(r, Math.cos(q) * in, Math.sin(q) * in, top - 0.6), at(r, Math.cos(q) * far, Math.sin(q) * far, h), 0.16, STEP);
                    box(r, 5 + i * 2, Math.cos(q) * far, Math.sin(q) * far, h - 0.4, new Quaternionf().rotateY((float) -q).rotateZ((float) tilt), 1.5, 1.1, 1.3);
                }
            }
            case DROP -> {
                double k = c / 200 % 1, h = k < 0.6 ? k / 0.6 : k < 0.72 ? 1 : k < 0.8 ? 1 - Math.pow((k - 0.72) / 0.08, 2) : 0;
                for (int i = 0; i < 4; i++) box(r, i, 0, 0, GROUND + 3 + 36 * h, new Quaternionf().rotateY((float) (i * Math.PI / 4)), 8, 2, 8 * Math.tan(Math.PI / 8));
            }
            case SHIP -> {
                double a = Math.sin(c * 0.03) * (0.55 + 0.65 * w), pivot = -9, R = 14;
                double[][] b = {{0, 0, 3.4, 2.6, 13}, {-7.2, 1.4, 3, 2.4, 3.2}, {7.2, 1.4, 3, 2.4, 3.2}, {9.2, 3, 1.2, 1.8, 1.2}};
                for (int i = 0; i < 4; i++) ship(r, i, a, pivot, b[i][0], -R + b[i][1], b[i][2], b[i][3], b[i][4]);
                for (int i = 0; i < 2; i++) ship(r, 4 + i, a + (i == 0 ? -0.25 : 0.25), pivot, 0, -R / 2, 0.5, R, 0.5);
                ship(r, 6, a, pivot, 0, -R + 5.5, 0.3, 4.4, 5.5);
            }
            case STRIKER -> {
                double k = c / 90 % 1, high = (0.5 + 0.5 * w) * 24, h = k < 0.3 ? 0 : k < 0.45 ? high * (1 - Math.pow(1 - (k - 0.3) / 0.15, 2)) : Math.max(0, high * (1 - Math.pow((k - 0.45) / 0.3, 2)));
                box(r, 0, -2.2, 0, GROUND + 2 + h, none, 1, 1.4, 2.2);
                double swing = k < 0.22 ? 1.2 : k < 0.3 ? 1.2 - 1.2 * (k - 0.22) / 0.08 : Math.min(1.2, (k - 0.3) * 2.5), px = -11, y = GROUND + 2.2;
                Quaternionf q = new Quaternionf().rotateZ((float) swing);
                box(r, 1, px + Math.cos(swing) * 3.5, 0, y + Math.sin(swing) * 3.5, q, 7, 0.6, 0.6);
                box(r, 2, px + Math.cos(swing) * 7, 0, y + Math.sin(swing) * 7, new Quaternionf(q), 2, 3.4, 2.2);
                if (w > 0.6 && k > 0.43 && k < 0.5) { Vector3f v = top(r); s.world.playSound(s.at(v.x, v.y, v.z), Sound.BLOCK_BELL_USE, 4f, 1.4f); }
            }
            case GHOST -> {
                for (int i = 0; i < 4; i++) {
                    double a = c * 0.012 + i * Math.PI / 2, R = 5 + 5 * w, h = -10 + 5 * w + Math.sin(c * 0.05 + i * 2) * (1 + 2 * w), out = Math.cos(a) * R, side = Math.sin(a) * R, face = -a - Math.PI / 2;
                    Quaternionf q = new Quaternionf().rotateY((float) face);
                    box(r, i * 3, out, side, h, q, 2, 2.2, 2);
                    box(r, i * 3 + 1, out, side, h - 1.5, new Quaternionf(q), 2.4, 1, 2.4);
                    Vector3f e = new Quaternionf(q).transform(new Vector3f(1.02f, 0.2f, 0));
                    box(r, i * 3 + 2, out + e.x, side + e.z, h + e.y, new Quaternionf(q), 0.1, 0.6, 1.3);
                }
            }
            case CANNON -> {
                double k = c / 130 % 1, a = 0.9 + Math.sin(c * 0.01) * 0.15;
                Vector3f from = at(r, -1, -7, GROUND + 3), to = at(r, -1, -7 + Math.cos(a) * 7, GROUND + 3 + Math.sin(a) * 7);
                Stage.line(parts.get(r).get(0), from, to, 3, STEP);
                Stage.line(parts.get(r).get(1), new Vector3f(from).lerp(to, 0.85f), to, 3.4, STEP);
                double f = Math.max(0, Math.min(1, (k - 0.1) / 0.3)), side = -3 + 14 * f, h = GROUND + 8 + 40 * f * (1 - f) * (0.6 + 0.6 * w) - 4 * f;
                box(r, 2, -1, side, h, new Quaternionf().rotateX((float) (f * 12)), f > 0 && f < 1 ? 1.4 : 0.01, f > 0 && f < 1 ? 1.4 : 0.01, f > 0 && f < 1 ? 2 : 0.01);
            }
            case CAKE -> {
                double a = c * 0.008;
                for (int k = 0; k < 3; k++) for (int i = 0; i < 4; i++) { double R = 7 - k * 2; box(r, k * 4 + i, 0, 0, GROUND + 5 + k * 3.4 + i * 0.01, new Quaternionf().rotateY((float) (-a * (k == 1 ? -1 : 1) - i * Math.PI / 4)), 2 * R, 3.3, 2 * R * Math.tan(Math.PI / 8)); }
                for (int i = 0; i < 6; i++) { double q = a + i * Math.PI / 3; box(r, 12 + i * 2, Math.cos(q) * 2, Math.sin(q) * 2, GROUND + 15, none, 0.5, 2.6, 0.5); box(r, 13 + i * 2, Math.cos(q) * 2, Math.sin(q) * 2, GROUND + 16.7, none, 0.35, 0.5 + 0.9 * w * rnd.nextDouble(), 0.35); }
            }
        }
    }

    /** A part of the ship: along the keel ({@code z}) and up ({@code y}) from the axle, swung by {@code a}. */
    private void ship(Ride r, int i, double a, double pivot, double z, double y, double sx, double sy, double sz) {
        double side = z * Math.cos(a) - y * Math.sin(a), h = z * Math.sin(a) + y * Math.cos(a);
        box(r, i, 0, side, pivot + h, new Quaternionf().rotateX((float) -a), sx, sy, sz);
    }

    void clear() { parts.values().forEach(l -> l.forEach(BlockDisplay::remove)); parts.clear(); train.forEach(BlockDisplay::remove); rays.forEach(y -> { y.core.remove(); y.glass.remove(); }); rays.clear(); }
}
