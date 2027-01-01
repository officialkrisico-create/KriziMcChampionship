package nl.kmc.formula.managers;

import nl.kmc.formula.models.Circuit;
import nl.kmc.formula.models.Gate;
import nl.kmc.game.api.ArenaSketch;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;

import java.util.Random;

import static org.bukkit.Material.*;

/**
 * The street circuit of Formula MC: a road of blue ice, 11 blocks wide, through a neon city at night. After the long straight
 * past the grandstands come fast bends, a hairpin, a glass tunnel right through an aquarium, the bends around the big wheel
 * and a tunnel of coloured arches. The road is flat everywhere, with no edge to catch on between the walls.
 */
public final class CityCircuit {

    /** The bends, in driving order; the road is a smooth curve through these points. The line lies at x = 0 on the first straight. */
    private static final double[][] ROUTE = {{-44, 38}, {-28, 38}, {-10, 38}, {8, 38}, {26, 38}, {43, 36}, {56, 26}, {53, 11}, {39, 3}, {30, -8}, {36, -20}, {52, -24}, {63, -34}, {58, -47},
            {42, -50}, {22, -45}, {5, -39}, {-7, -25}, {-5, -9}, {-15, 4}, {-31, 1}, {-39, -13}, {-45, -27}, {-56, -33}, {-65, -25}, {-67, -9}, {-66, 10}, {-59, 29}};
    private static final double ROAD = 5.5, WALL = 7.6;
    private static final int STEPS = 40, X = 88, Z = 66;
    private static final Material[] NEON = {MAGENTA_STAINED_GLASS, LIGHT_BLUE_STAINED_GLASS, LIME_STAINED_GLASS, ORANGE_STAINED_GLASS, PURPLE_STAINED_GLASS, YELLOW_STAINED_GLASS};

    private final ArenaSketch s;
    private final double[][] line;
    private final double[][] dist = new double[2 * X + 1][2 * Z + 1];
    private final int[][] near = new int[2 * X + 1][2 * Z + 1];
    private final Random r = new Random(2026);

    public CityCircuit(Location middle) {
        s = new ArenaSketch(middle);
        line = line();
        for (int x = -X; x <= X; x++) for (int z = -Z; z <= Z; z++) {
            double best = 1e9;
            for (int i = 0; i < line.length; i += 2) {
                double d = (line[i][0] - x) * (line[i][0] - x) + (line[i][1] - z) * (line[i][1] - z);
                if (d < best) { best = d; near[x + X][z + Z] = i; }
            }
            dist[x + X][z + Z] = Math.sqrt(best);
        }
    }

    /** The middle of the road: {@value #STEPS} points from one bend to the next. */
    public static double[][] line() {
        int n = ROUTE.length;
        double[][] out = new double[n * STEPS][2];
        for (int i = 0; i < n; i++) for (int k = 0; k < STEPS; k++) for (int c = 0; c < 2; c++) {
            double a = ROUTE[(i + n - 1) % n][c], b = ROUTE[i][c], d = ROUTE[(i + 1) % n][c], e = ROUTE[(i + 2) % n][c], t = k / (double) STEPS;
            out[i * STEPS + k][c] = 0.5 * (2 * b + (d - a) * t + (2 * a - 5 * b + 4 * d - e) * t * t + (3 * b - a - 3 * d + e) * t * t * t);
        }
        for (int round = 0; round < 2; round++) out = smooth(out);
        return out;
    }

    /** Rounds the bends off, so no bend is tighter than a boat can take. */
    private static double[][] smooth(double[][] in) {
        int n = in.length, w = 15;
        double[][] out = new double[n][2];
        for (int i = 0; i < n; i++) for (int c = 0; c < 2; c++) {
            for (int k = -w; k <= w; k++) out[i][c] += in[(i + k + n) % n][c];
            out[i][c] /= 2 * w + 1;
        }
        return out;
    }

    private double d(int x, int z) { return Math.abs(x) > X || Math.abs(z) > Z ? 99 : dist[x + X][z + Z]; }
    private int at(int x, int z) { return near[x + X][z + Z]; }
    private static int bend(int nr) { return nr * STEPS; }

    public Location build() {
        for (int x = -X; x <= X; x++) for (int z = -Z; z <= Z; z++) for (int h = -4; h <= 62; h++) s.set(x, h, z, AIR);
        streets();
        aquarium();
        arches();
        city();
        wheel();
        stands();
        return s.at(-14, 5, 38);
    }

    // ── The road ──────────────────────────────────────────────────────────────

    private void streets() {
        for (int x = -X; x <= X; x++) for (int z = -Z; z <= Z; z++) {
            double d = d(x, z);
            int i = at(x, z);
            s.set(x, -1, z, GRAY_CONCRETE);
            if (d <= ROAD + 0.6) { s.set(x, 0, z, BLUE_ICE); continue; }
            if (d <= WALL) {                                                  // the wall: red and white, neon on top
                s.set(x, 0, z, BLACK_CONCRETE);
                s.set(x, 1, z, i / 12 % 2 == 0 ? RED_CONCRETE : WHITE_CONCRETE);
                s.set(x, 2, z, i % 48 < 4 ? SEA_LANTERN : NEON[i / 160 % NEON.length]);
                s.set(x, 3, z, GRAY_STAINED_GLASS);
                continue;
            }
            boolean park = d > 11 && x > -56 && x < 50 && z > -36 && z < 31 && !(z > 9 && z < 27 && x > -9 && x < 27);
            s.set(x, 0, z, d < 9.5 ? SMOOTH_STONE : park ? r.nextInt(6) == 0 ? MOSS_BLOCK : GRASS_BLOCK : Math.floorMod(x, 14) == 0 || Math.floorMod(z, 14) == 0 ? LIGHT_GRAY_CONCRETE : GRAY_CONCRETE);
        }
        for (int z = 33; z <= 43; z++) s.set(0, 0, z, WHITE_CONCRETE);
        // the big gate over the line
        for (int z : new int[]{31, 45}) s.box(-1, 1, z, 1, 10, z, BLACK_CONCRETE);
        for (int z = 31; z <= 45; z++) for (int h = 7; h <= 10; h++) {
            s.set(-1, h, z, (z + h) % 2 == 0 ? WHITE_CONCRETE : BLACK_CONCRETE);
            s.set(1, h, z, (z + h) % 2 == 0 ? WHITE_CONCRETE : BLACK_CONCRETE);
            s.set(0, h, z, SEA_LANTERN);
        }
        for (int z = 34; z <= 42; z += 2) { s.set(-2, 6, z, RED_STAINED_GLASS); s.set(-1, 6, z, SEA_LANTERN); }
    }

    /** Arches of light over the road: some along the way, close together in the tunnel of colours before the last bend. */
    private void arches() {
        for (int nr = 0; nr < 40; nr++) {
            boolean tunnel = nr < 22;
            int i = tunnel ? bend(24) + 14 + nr * 5 : (bend(1) + (nr - 22) * 57) % line.length;
            if (!tunnel && (i > bend(14) && i < bend(18) || i > bend(23) && i < bend(27) || i > bend(2) - 25 && i < bend(3) + 40)) continue;
            double[] a = line[i], b = line[(i + 3) % line.length];
            double l = Math.hypot(b[0] - a[0], b[1] - a[1]), nx = -(b[1] - a[1]) / l, nz = (b[0] - a[0]) / l;
            for (double k = 0; k <= Math.PI; k += 0.03) {
                int x = (int) Math.round(a[0] + nx * Math.cos(k) * 6.8), z = (int) Math.round(a[1] + nz * Math.cos(k) * 6.8), h = 1 + (int) Math.round(Math.sin(k) * 7);
                if (h < 5 && d(x, z) <= ROAD + 0.6) continue;                // never a post on the road
                s.set(x, h, z, NEON[nr % NEON.length]);
                if (h > 5) s.set(x, h + 1, z, SEA_LANTERN);
            }
        }
    }

    /** The road runs through a tank: water and coral left, right and above, behind glass. */
    private void aquarium() {
        int from = bend(15) + 10, to = bend(17) + 10;
        Material[] coral = {TUBE_CORAL_BLOCK, BRAIN_CORAL_BLOCK, BUBBLE_CORAL_BLOCK, FIRE_CORAL_BLOCK, HORN_CORAL_BLOCK, SEA_LANTERN, SAND, SAND};
        for (int x = -X + 1; x < X; x++) for (int z = -Z + 1; z < Z; z++) {
            if (!tank(x, z, from, to)) continue;
            double d = d(x, z);
            boolean edge = !tank(x + 1, z, from, to) || !tank(x - 1, z, from, to) || !tank(x, z + 1, from, to) || !tank(x, z - 1, from, to);
            if (d <= ROAD + 0.6) { s.set(x, 5, z, LIGHT_BLUE_STAINED_GLASS); if (edge) s.box(x, 6, z, x, 9, z, GLASS); else s.box(x, 6, z, x, 8, z, WATER); continue; }
            if (d <= WALL + 0.8) { s.box(x, 1, z, x, 5, z, GLASS); if (i(x, z) % 60 < 5) s.set(x, 1, z, SEA_LANTERN); if (edge) s.box(x, 6, z, x, 9, z, GLASS); else s.box(x, 6, z, x, 8, z, WATER); continue; }
            if (edge) { s.box(x, 1, z, x, 9, z, GLASS); continue; }
            s.box(x, 1, z, x, 8, z, WATER);
            int high = r.nextInt(7) == 0 ? 2 + r.nextInt(5) : 1;
            Material m = coral[r.nextInt(coral.length)];
            for (int h = 0; h < high; h++) s.set(x, h, z, m == SAND && h > 0 ? SEA_LANTERN : m);
        }
    }
    private int i(int x, int z) { return at(x, z); }
    private boolean tank(int x, int z, int from, int to) { return d(x, z) < 14 && at(x, z) >= from && at(x, z) <= to; }

    // ── The city ──────────────────────────────────────────────────────────────

    private void city() {
        for (int x0 = -X + 1; x0 + 11 <= X; x0 += 13) for (int z0 = -Z + 1; z0 + 11 <= Z; z0 += 13) {
            double free = 99;
            for (int x = x0; x <= x0 + 11; x++) for (int z = z0; z <= z0 + 11; z++) free = Math.min(free, tank(x, z, bend(15) + 10, bend(17) + 10) ? 0 : d(x, z));
            boolean wheel = x0 + 11 > -9 && x0 < 27 && z0 + 11 > 9 && z0 < 27, stand = z0 + 11 > 46 && x0 + 11 > -44 && x0 < 30;
            if (wheel || stand) continue;
            if (free > 9.5) tower(x0 + 1, z0 + 1, 10, 14 + r.nextInt(16) + (int) Math.min(26, (Math.abs(x0 + 6) + Math.abs(z0 + 6)) / 4));
            else for (int k = 0; k < 4; k++) {                               // room for street lamps and blossom trees only
                int x = x0 + r.nextInt(12), z = z0 + r.nextInt(12);
                if (d(x, z) < 8.6 || d(x, z) > 60 || tank(x, z, 0, line.length) && tank(x, z, bend(15) + 10, bend(17) + 10) || !s.block(x, 1, z).isEmpty()) continue;
                if (d(x, z) > 11.5 && k % 2 == 0) { new nl.kmc.game.api.Scenery(s.world(), x * 91L + z).tree(s.at(x, 0, 0).getBlockX(), s.y(1), s.at(0, 0, z).getBlockZ(), CHERRY_LOG, CHERRY_LEAVES); continue; }
                s.box(x, 1, z, x, 5, z, POLISHED_BLACKSTONE_WALL);
                s.set(x, 6, z, r.nextBoolean() ? PEARLESCENT_FROGLIGHT : OCHRE_FROGLIGHT);
            }
        }
    }

    private void tower(int x, int z, int size, int high) {
        Material wall = new Material[]{BLACK_CONCRETE, GRAY_CONCRETE, BLUE_CONCRETE, CYAN_TERRACOTTA, POLISHED_BLACKSTONE}[r.nextInt(5)];
        Material neon = NEON[r.nextInt(NEON.length)], lamp = r.nextInt(3) == 0 ? SEA_LANTERN : OCHRE_FROGLIGHT;
        int style = r.nextInt(3), e = size - 1;
        int a = r.nextInt(3), step = high * 2 / 3;
        for (int h = 1; h <= high; h++) {
            int in = style == 2 && h > step ? 2 : 0;
            for (int i = in; i <= e - in; i++) for (int side = 0; side < 4; side++) {
                int px = side == 0 ? in : side == 1 ? e - in : i, pz = side < 2 ? i : side == 2 ? in : e - in;
                boolean corner = (px == in || px == e - in) && (pz == in || pz == e - in);
                boolean window = style == 0 ? h % 3 != 0 && i % 2 == 1 : style == 1 ? h % 4 > 1 : i % 3 != 0 && h % 2 == 0;
                s.set(x + px, h, z + pz, corner ? neon : h == high || h == 5 ? neon : window ? r.nextInt(5) < 3 ? lamp : BLACK_STAINED_GLASS : wall);
            }
            if (h == high || h == step) s.box(x, h, z, x + e, h, z + e, h == high && style != 2 ? BLACK_CONCRETE : wall);
            if (h == high && style == 2) s.box(x + 2, h, z + 2, x + e - 2, h, z + e - 2, BLACK_CONCRETE);
        }
        if (a == 0) { s.box(x + 5, high + 1, z + 5, x + 5, high + 8, z + 5, IRON_BLOCK); s.set(x + 5, high + 9, z + 5, REDSTONE_BLOCK); }
        if (a == 1) for (int i = 3; i <= 6; i++) for (int k = 1; k <= 3; k++) { s.set(x + i, high + k, z + 4, neon); s.set(x + i, high + k, z + 5, SEA_LANTERN); s.set(x + i, high + k, z + 6, neon); }
    }

    /** The big wheel on the square inside the circuit. */
    private void wheel() {
        int cx = 9, cz = 18, ch = 18, size = 14;
        for (double a = 0; a < Math.PI * 2; a += 0.02) for (int k = 0; k < 2; k++) {
            int x = cx + (int) Math.round(Math.cos(a) * (size - k * 2)), h = ch + (int) Math.round(Math.sin(a) * (size - k * 2));
            Material m = NEON[(int) (a / (Math.PI * 2) * 24) % NEON.length];
            s.set(x, h, cz - 1, k == 0 ? m : WHITE_CONCRETE); s.set(x, h, cz + 1, k == 0 ? m : WHITE_CONCRETE); s.set(x, h, cz, k == 0 ? SEA_LANTERN : WHITE_CONCRETE);
        }
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * i / 12;
            for (double l = 2; l < size - 2; l += 0.5) s.set(cx + (int) Math.round(Math.cos(a) * l), ch + (int) Math.round(Math.sin(a) * l), cz, l % 4 < 0.5 ? SEA_LANTERN : WHITE_CONCRETE);
            int x = cx + (int) Math.round(Math.cos(a) * (size + 1)), h = ch + (int) Math.round(Math.sin(a) * (size + 1));
            Material c = new Material[]{RED_CONCRETE, YELLOW_CONCRETE, LIME_CONCRETE, LIGHT_BLUE_CONCRETE}[i % 4];
            s.box(x - 1, h - 1, cz - 1, x + 1, h - 1, cz + 1, c);
            s.box(x - 1, h + 1, cz - 1, x + 1, h + 1, cz + 1, c);
        }
        s.box(cx - 1, ch - 1, cz - 2, cx + 1, ch + 1, cz + 2, OCHRE_FROGLIGHT);
        for (int side = -3; side <= 3; side += 6) for (int k = 0; k < ch; k++) for (int leg = -1; leg <= 1; leg += 2) s.set(cx + leg * (ch - k) / 2, k + 1, cz + side, LIGHT_GRAY_CONCRETE);
        s.box(cx - 1, ch, cz - 3, cx + 1, ch, cz + 3, LIGHT_GRAY_CONCRETE);
    }

    /** Grandstands full of colour along the long straight. */
    private void stands() {
        Material[] crowd = {RED_WOOL, YELLOW_WOOL, LIGHT_BLUE_WOOL, LIME_WOOL, WHITE_WOOL, ORANGE_WOOL, PINK_WOOL, PURPLE_WOOL};
        for (int x = -40; x <= 24; x++) {
            if (Math.floorMod(x, 22) < 2) continue;
            for (int row = 0; row < 8; row++) {
                int z = 48 + row, h = 2 + row;
                s.box(x, 1, z, x, h - 1, z, GRAY_CONCRETE);
                s.stair(x, h, z, QUARTZ_STAIRS, BlockFace.SOUTH, false);
                if (r.nextInt(5) < 3 && row % 2 == 1) s.set(x, h + 1, z, crowd[r.nextInt(crowd.length)]);
            }
            s.box(x, 1, 56, x, 16, 56, BLACK_CONCRETE);
            s.box(x, 16, 49, x, 16, 56, x % 4 == 0 ? SEA_LANTERN : WHITE_CONCRETE);
            s.set(x, 15, 49, NEON[Math.floorMod(x / 6, NEON.length)]);
        }
    }

    // ── What the race needs ───────────────────────────────────────────────────

    public void setUp(Circuit c) {
        var w = s.world();
        c.setWorld(w);
        c.setLaps(3);
        c.getSpawns().clear();
        for (int i = 0; i < 32; i++) {
            int row = i / 4, lane = i % 4;
            Location l = s.at(-3.5 - row * 3.4 - lane * 0.5, 1, 34.4 + lane * 2.4);
            l.setYaw(-90f);
            c.getSpawns().add(l);
        }
        c.setLine(gate(0, 0, 31, 45));
        c.getCheckpoints().clear();
        c.getCheckpoints().add(gate(48, 63, 18, 18));             // after the first bend
        c.getCheckpoints().add(gate(26, 26, -53, -39));           // out of the hairpin
        c.getCheckpoints().add(gate(-14, 1, -17, -17));           // out of the aquarium
        c.getCheckpoints().add(gate(-45, -29, -9, -9));           // behind the wheel
        c.getCheckpoints().add(gate(-74, -60, 0, 0));             // in the tunnel of colours
        c.getBoostPads().clear();
        c.getHazards().clear();
        c.getItemBoxes().clear();
        pad(c, 24, 26, 33, 43);
        pad(c, -74, -60, -10, -8);
        for (int x = -14; x <= 1; x++) for (int z = -23; z <= -20; z++) if (x > -7 && d(x, z) <= ROAD) s.set(x, 0, z, SNOW_BLOCK);   // rough ice on one side only
        c.getHazards().add(gate(-6, 0, -23, -20));
        for (int[] b : new int[][]{{57, 11}, {53, 11}, {49, 11}, {16, -47}, {16, -43}, {16, -39}, {-22, -1}, {-22, 3}, {-22, 7}})
            if (d(b[0], b[1]) <= ROAD - 0.5) c.getItemBoxes().add(s.at(b[0], 1, b[1]));
        Location reset = s.at(-6, 1, 38);
        reset.setYaw(-90f);
        c.setReset(reset);
        int first = 0;
        for (int i = 0; i < line.length; i++) if (Math.abs(line[i][1] - 38) < 3 && Math.abs(line[i][0]) < Math.abs(line[first][0]) || Math.abs(line[first][1] - 38) >= 3) first = i;
        java.util.List<double[]> route = new java.util.ArrayList<>();
        double[] last = null;
        for (int i = 0; i < line.length; i++) {
            double[] p = line[(first + i) % line.length];
            if (last != null && Math.hypot(p[0] - last[0], p[1] - last[1]) < 1.9) continue;
            Location l = s.at(p[0], 1, p[1]);
            route.add(new double[]{Math.round(l.getX() * 10) / 10.0, l.getY(), Math.round(l.getZ() * 10) / 10.0});
            last = p;
        }
        c.setRoute(route);
        java.util.List<Location> flags = new java.util.ArrayList<>();
        for (int x = -36; x <= 20; x += 8) { Location l = s.at(x, 17, 50); l.setYaw(180f); flags.add(l); }
        c.setFlags(flags);
        Location screen = s.at(28, 16, 47);
        screen.setYaw(110f);
        c.setScreen(screen);
    }

    private void pad(Circuit c, int x1, int x2, int z1, int z2) {
        for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) if (d(x, z) <= ROAD + 0.6) s.set(x, 0, z, PACKED_ICE);
        c.getBoostPads().add(gate(x1, x2, z1, z2));
    }

    private Gate gate(int x1, int x2, int z1, int z2) {
        return new Gate(s.block(x1, 0, z1).getLocation(), s.block(x2, 4, z2).getLocation());
    }
}
