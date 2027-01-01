package nl.kmc.formula.managers;

import nl.kmc.formula.models.Circuit;
import nl.kmc.formula.models.Gate;
import nl.kmc.game.api.ArenaSketch;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.bukkit.Material.*;

/** What the circuits that are drawn from a list of bends share: the smooth road, its walls, the grandstands and everything a race needs to know. */
abstract class Track {

    static final double ROAD = 5.5, WALL = 7.6;
    private static final int STEPS = 20;
    static final Material[] CROWD = {ORANGE_WOOL, ORANGE_WOOL, ORANGE_CONCRETE, RED_WOOL, WHITE_WOOL, BLUE_WOOL, LIGHT_BLUE_WOOL, YELLOW_WOOL};
    static final Material[] HEADS = {TERRACOTTA, STRIPPED_BIRCH_LOG, STRIPPED_OAK_LOG, GRANITE, STRIPPED_SPRUCE_LOG};

    final ArenaSketch s;
    final double[][] line;
    final int x1, x2, z1, z2;
    final Random r = new Random(1948);
    private final float[][] dist;
    private final short[][] near;
    private final List<Location> flags = new ArrayList<>();
    private final List<Circuit.Sign> signs = new ArrayList<>();

    Track(Location middle, double[][] bends, int x1, int x2, int z1, int z2) {
        s = new ArenaSketch(middle);
        this.x1 = x1; this.x2 = x2; this.z1 = z1; this.z2 = z2;
        line = line(bends);
        dist = new float[x2 - x1 + 1][z2 - z1 + 1];
        near = new short[x2 - x1 + 1][z2 - z1 + 1];
        for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
            double best = 1e9;
            for (int i = 0; i < line.length; i++) {
                double d = (line[i][0] - x) * (line[i][0] - x) + (line[i][1] - z) * (line[i][1] - z);
                if (d < best) { best = d; near[x - x1][z - z1] = (short) i; }
            }
            dist[x - x1][z - z1] = (float) Math.sqrt(best);
        }
    }

    /** A smooth closed line through the bends; the first point lies on x = 0 of the straight where the race starts. */
    static double[][] line(double[][] bends) {
        int n = bends.length;
        double[][] out = new double[n * STEPS][2];
        for (int i = 0; i < n; i++) for (int k = 0; k < STEPS; k++) for (int c = 0; c < 2; c++) {
            double a = bends[(i + n - 1) % n][c], b = bends[i][c], d = bends[(i + 1) % n][c], e = bends[(i + 2) % n][c], t = k / (double) STEPS;
            out[i * STEPS + k][c] = 0.5 * (2 * b + (d - a) * t + (2 * a - 5 * b + 4 * d - e) * t * t + (3 * b - a - 3 * d + e) * t * t * t);
        }
        for (int round = 0; round < 2; round++) out = smooth(out);
        int first = 0;
        for (int i = 1; i < out.length; i++) if (Math.abs(out[i][0]) + Math.abs(out[i][1] - bends[0][1]) < Math.abs(out[first][0]) + Math.abs(out[first][1] - bends[0][1])) first = i;
        double[][] turned = new double[out.length][];
        for (int i = 0; i < out.length; i++) turned[i] = out[(i + first) % out.length];
        return turned;
    }

    private static double[][] smooth(double[][] in) {
        int n = in.length, w = 8;
        double[][] out = new double[n][2];
        for (int i = 0; i < n; i++) for (int c = 0; c < 2; c++) {
            for (int k = -w; k <= w; k++) out[i][c] += in[(i + k + n) % n][c];
            out[i][c] /= 2 * w + 1;
        }
        return out;
    }

    double d(int x, int z) { return x < x1 || x > x2 || z < z1 || z > z2 ? 99 : dist[x - x1][z - z1]; }
    int at(int x, int z) { return near[Math.clamp(x, x1, x2) - x1][Math.clamp(z, z1, z2) - z1]; }

    /** The point of the road nearest to this place. */
    int by(double x, double z) {
        int b = 0;
        double least = 1e9;
        for (int i = 0; i < line.length; i++) { double d = Math.hypot(line[i][0] - x, line[i][1] - z); if (d < least) { least = d; b = i; } }
        return b;
    }

    /** Which way the road goes at this point (length 1). */
    double[] way(int i) {
        int n = line.length;
        double[] a = line[Math.floorMod(i - 2, n)], b = line[Math.floorMod(i + 2, n)];
        double l = Math.hypot(b[0] - a[0], b[1] - a[1]);
        return new double[]{(b[0] - a[0]) / l, (b[1] - a[1]) / l};
    }

    /** On which side of the road: 1 = right, -1 = left. */
    int side(int x, int z) {
        int i = at(x, z);
        double[] w = way(i);
        return (z - line[i][1]) * w[0] - (x - line[i][0]) * w[1] > 0 ? 1 : -1;
    }

    /** How sharply the road bends here: above 0 to the right, below 0 to the left. */
    double bend(int i) {
        double[] a = way(i - 6), b = way(i + 6);
        return a[0] * b[1] - a[1] * b[0];
    }

    void clear(int low, int high) {
        for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) for (int h = low; h <= high; h++) if (!s.block(x, h, z).isEmpty()) s.set(x, h, z, AIR);
    }

    // ── Things along the road ─────────────────────────────────────────────────

    /** Rows of seats with people; the first row stands at (x, z), every next one a step further along {@code out}. */
    void stand(int x, int z, BlockFace along, BlockFace out, int length, int rows, Material roof) {
        int ax = along.getModX(), az = along.getModZ(), ox = out.getModX(), oz = out.getModZ();
        for (int i = 0; i < length; i++) for (int row = 0; row <= rows; row++) {
            int px = x + ax * i + ox * row, pz = z + az * i + oz * row, h = 2 + row;
            if (d(px, pz) < WALL + 1) continue;
            boolean stairs = i % 16 == 15, back = row == rows;
            s.box(px, 0, pz, px, h - 1, pz, GRAY_CONCRETE);
            if (back) { s.box(px, h, pz, px, h + 6, pz, i % 8 == 0 ? WHITE_CONCRETE : LIGHT_GRAY_STAINED_GLASS); s.set(px, h + 7, pz, i % 3 == 0 ? REDSTONE_LAMP : roof); continue; }
            s.stair(px, h, pz, stairs ? SMOOTH_SANDSTONE_STAIRS : QUARTZ_STAIRS, out, false);
            if (!stairs && row % 2 == 1 && r.nextInt(10) < 7) { s.set(px, h + 1, pz, CROWD[r.nextInt(CROWD.length)]); s.set(px, h + 2, pz, HEADS[r.nextInt(HEADS.length)]); }
            if (row >= rows - 5) s.set(px, rows + 9, pz, i % 6 == 0 ? REDSTONE_LAMP : (i / 4) % 2 == 0 ? roof : WHITE_CONCRETE);
        }
        for (int i = 4; i < length - 2; i += 9) {
            int px = x + ax * i + ox * (rows - 5), pz = z + az * i + oz * (rows - 5);
            if (d(px, pz) >= WALL + 1) flag(px, rows + 10, pz, -ox, -oz);
        }
    }

    /** A place for the flag of a team, which hangs to this side. */
    void flag(int x, int h, int z, double dx, double dz) { flags.add(spot(x, h, z, dx, dz)); }

    static float yaw(double dx, double dz) { return (float) Math.toDegrees(Math.atan2(-dx, dz)); }

    /** A name on a board beside or above the road, to be read by who drives towards it. */
    void sign(double x, double h, double z, double dx, double dz, double size, String text) {
        Location l = s.at(x, h, z);
        l.setYaw(yaw(dx, dz));
        signs.add(new Circuit.Sign(l, size, text));
    }

    List<Circuit.Sign> signs() { return signs; }

    /** The name of a bend on the outside of it, turned to who comes. */
    void bendSign(int i, String name) {
        double[] w = way(i - 14), p = line[Math.floorMod(i, line.length)];
        int out = bend(i) > 0 ? -1 : 1;
        double[] here = way(i);
        sign(p[0] - here[1] * out * 9.6, 4.6, p[1] + here[0] * out * 9.6, -w[0], -w[1], 2.4, name);
    }

    /** A row of blocks over the road on two posts. */
    void gantry(int i, int h, java.util.function.IntFunction<Material> face) {
        double[] p = line[Math.floorMod(i, line.length)], w = way(i);
        for (double k = -9; k <= 9; k += 0.4) {
            int x = (int) Math.round(p[0] - w[1] * k), z = (int) Math.round(p[1] + w[0] * k);
            for (int y = 0; y < 3; y++) s.set(x, h + y, z, y == 1 ? face.apply((int) Math.floor(k + 9)) : WHITE_CONCRETE);
            if (Math.abs(k) > 8.3) for (int y = 1; y < h; y++) if (d(x, z) > WALL) s.set(x, y, z, LIGHT_GRAY_CONCRETE);
        }
    }

    // ── What the race needs ───────────────────────────────────────────────────

    /** The straight runs along x at this z, the line lies at x = 0. Everything else is counted along the road. */
    void setUp(Circuit c, int laps, int straight, double[] checks, double[] pads, double[] boxes) {
        c.setWorld(s.world());
        c.setLaps(laps);
        c.getSpawns().clear();
        for (int i = 0; i < 32; i++) {
            Location l = s.at(-3.5 - i / 4 * 3.4 - i % 4 * 0.5, 1, straight - 3.6 + i % 4 * 2.4);
            l.setYaw(-90f);
            c.getSpawns().add(l);
        }
        c.setLine(gate(0, 0, straight - 7, straight + 7));
        c.getCheckpoints().clear();
        for (double f : checks) c.getCheckpoints().add(across(index(f), 1));
        c.getBoostPads().clear();
        c.getHazards().clear();
        for (double f : pads) {
            int i = index(f);
            double[] p = line[i], w = way(i);
            for (double a = -1.5; a <= 1.5; a += 0.4) for (double b = -6.5; b <= 6.5; b += 0.4) {
                int x = (int) Math.round(p[0] + w[0] * a - w[1] * b), z = (int) Math.round(p[1] + w[1] * a + w[0] * b);
                if (d(x, z) <= ROAD + 0.6) s.set(x, 0, z, PACKED_ICE);
            }
            c.getBoostPads().add(across(i, 1.5));
        }
        c.getItemBoxes().clear();
        for (double f : boxes) {
            int i = index(f);
            double[] p = line[i], w = way(i);
            for (int k = -4; k <= 4; k += 4) c.getItemBoxes().add(s.at(p[0] - w[1] * k, 1, p[1] + w[0] * k));
        }
        Location reset = s.at(-6, 1, straight);
        reset.setYaw(-90f);
        c.setReset(reset);
        List<double[]> route = new ArrayList<>();
        double[] last = null;
        for (double[] p : line) {
            if (last != null && Math.hypot(p[0] - last[0], p[1] - last[1]) < 1.9) continue;
            Location l = s.at(p[0], 1, p[1]);
            route.add(new double[]{Math.round(l.getX() * 10) / 10.0, l.getY(), Math.round(l.getZ() * 10) / 10.0});
            last = p;
        }
        c.setRoute(route);
        c.setFlags(flags);
        c.setSigns(signs);
    }

    /** The point of the line this part of the lap (0..1) further on. */
    int index(double part) { return (int) Math.round(part * line.length) % line.length; }

    /** A gate right across the road; on a slanting road the box is a bit bigger than it has to be. */
    Gate across(int i, double deep) {
        double[] p = line[i], w = way(i);
        double a = Math.abs(w[1]) * 6.5 + Math.abs(w[0]) * deep, b = Math.abs(w[0]) * 6.5 + Math.abs(w[1]) * deep;
        return gate((int) Math.floor(p[0] - a), (int) Math.ceil(p[0] + a), (int) Math.floor(p[1] - b), (int) Math.ceil(p[1] + b));
    }

    Gate gate(int a1, int a2, int b1, int b2) { return new Gate(s.block(a1, 0, b1).getLocation(), s.block(a2, 4, b2).getLocation()); }

    Location spot(double x, double h, double z, double dx, double dz) { Location l = s.at(x, h, z); l.setYaw(yaw(dx, dz)); return l; }
}
