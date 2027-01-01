package nl.kmc.spleef.managers;

import nl.kmc.game.api.ArenaSketch;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.util.noise.SimplexNoiseGenerator;

import java.util.Random;

/**
 * The cave around the Spleef floors: a hollow mountain of ice with bands of blue, frozen waterfalls, crystals that light up,
 * a chandelier of icicles over the middle and a hole through which you see the sky. The floors hang free in it: the wall is
 * everywhere too far away to reach, so whoever goes through the last floor ends in the lake.
 */
public final class IceCave {

    /** Half the size of the floors: 39 by 39 blocks, about 48 per player with 32 players. */
    public static final int HALF = 19;
    private static final int OUT = 38, LAKE = -31, ROOF = 30;

    private final ArenaSketch s;
    private final SimplexNoiseGenerator noise = new SimplexNoiseGenerator(77);
    private final Random r = new Random(77);

    public IceCave(Location middle) { s = new ArenaSketch(middle); }

    public ArenaSketch sketch() { return s; }

    public void build() {
        s.clear(OUT, LAKE - 4, ROOF + 8);
        shell();
        lake();
        icicles();
        chandelier();
        palace();
    }

    // ── The palace in the cave ────────────────────────────────────────────────

    /**
     * Pillars with pointed arches against the wall, a gallery with a rail above the heads, drapes, four turrets in the corners and the throne of
     * the ice queen. Everything stays 28 blocks from the middle, or well above it: a floor that turns needs that room.
     * What is light blue or purple here gets the colour of the round, see {@link PalaceColours}.
     */
    private void palace() {
        for (int side = 0; side < 4; side++) {
            ArenaSketch q = s.turn(side);
            for (int p : new int[]{-21, -7, 7, 21}) {                                              // the pillars
                for (int h = LAKE; h <= 17; h++) q.box(p - 1, h, 28, p + 1, h, 30, h % 9 == 0 ? Material.BLUE_ICE : h % 9 == 4 ? Material.LIGHT_BLUE_CONCRETE : Material.SMOOTH_QUARTZ);
                q.box(p - 2, 10, 27, p + 2, 10, 31, Material.QUARTZ_BRICKS);
                q.set(p, 9, 27, Material.SEA_LANTERN);
            }
            for (int mid = -14; mid <= 14; mid += 14) {                                            // an arch between two pillars, with a window above it
                for (int k = -5; k <= 5; k++) {
                    int top = 16 - Math.abs(k) * Math.abs(k) / 5;
                    for (int h = top; h <= 18; h++) q.set(mid + k, h, 28, h == top ? Material.QUARTZ_BRICKS : Material.LIGHT_BLUE_STAINED_GLASS);
                    for (int h = 11; h < top; h++) q.set(mid + k, h, 30, (k + h) % 4 == 0 ? Material.PURPLE_STAINED_GLASS : Material.LIGHT_BLUE_STAINED_GLASS);
                    for (int h = 11; h < top; h += 3) if (k % 4 == 0) q.set(mid + k, h, 31, Material.SEA_LANTERN);
                }
                if (side == 2 && mid == 0) continue;                                               // the throne stands here
                for (int k = -1; k <= 1; k++) for (int h = -6 - (1 - Math.abs(k)); h <= 3; h++) q.set(mid + k, h, 29, k == 0 ? Material.LIGHT_BLUE_CONCRETE : Material.PURPLE_CONCRETE);
            }
            for (int x = -26; x <= 26; x++) {                                                      // the gallery
                q.box(x, 5, 26, x, 5, 31, Math.floorMod(x, 4) < 2 ? Material.SMOOTH_QUARTZ : Material.PACKED_ICE);
                q.set(x, 6, 26, Math.floorMod(x, 3) == 0 ? Material.QUARTZ_BRICKS : Material.LIGHT_BLUE_STAINED_GLASS);
                if (Math.floorMod(x, 6) == 0) q.set(x, 7, 26, Material.SEA_LANTERN);
            }
            for (int h = LAKE; h <= 22; h++) q.disc(27, h, 27, 3.4, h % 8 == 0 ? Material.LIGHT_BLUE_CONCRETE : h % 8 < 4 ? Material.SMOOTH_QUARTZ : Material.PACKED_ICE);
            for (int h = 0; h < 8; h++) q.disc(27, 23 + h, 27, 4.4 - h * 0.6, h % 2 == 0 ? Material.LIGHT_BLUE_CONCRETE : Material.PURPLE_CONCRETE);
        }
        throne();
    }

    private void throne() {
        ArenaSketch q = s.turn(2);                                                                 // on the north side, above the gallery
        q.box(-5, 5, 23, 5, 5, 30, Material.QUARTZ_BRICKS);
        q.box(-4, 6, 25, 4, 6, 30, Material.LIGHT_BLUE_CONCRETE);
        q.box(-3, 7, 26, 3, 8, 30, Material.BLUE_ICE);                                             // the seat
        q.box(-2, 9, 26, 2, 9, 28, Material.PURPLE_CONCRETE);
        for (int arm = -1; arm <= 1; arm += 2) { q.box(arm * 4, 7, 25, arm * 4, 10, 29, Material.SMOOTH_QUARTZ); q.set(arm * 4, 11, 25, Material.SEA_LANTERN); }
        for (int x = -6; x <= 6; x++) {                                                            // a back of crystals that fan out
            int high = 24 - Math.abs(x) * (Math.abs(x) % 2 == 0 ? 1 : 2);
            for (int h = 9; h <= high; h++) q.set(x + (h > 15 ? Integer.signum(x) * (h - 15) / 4 : 0), h, 29, x % 3 == 0 && h % 4 == 0 ? Material.SEA_LANTERN : Math.abs(x) % 2 == 0 ? Material.LIGHT_BLUE_STAINED_GLASS : Material.PURPLE_STAINED_GLASS);
        }
    }

    /** Distance to the middle that keeps the corners of the square floor just as free as its sides. */
    private static double dist(double x, double z) { return Math.pow(x * x * x * x + z * z * z * z, 0.25); }

    /** Where the wall begins at this height. */
    private double wall(double angle, int h) {
        double base = 30.5 + 2.2 * noise.noise(Math.cos(angle) * 2, h / 14.0, Math.sin(angle) * 2);
        if (h > 8) base *= Math.sqrt(Math.max(0, 1 - Math.pow((h - 8) / (ROOF - 8.0), 2)));
        if (h < -22) base -= (-22 - h) * 0.7;
        return base;
    }

    private void shell() {
        for (int x = -OUT; x <= OUT; x++) for (int z = -OUT; z <= OUT; z++) {
            double d = dist(x, z), a = Math.atan2(z, x);
            boolean fall = Math.abs(Math.sin(a * 2.5 + 0.6)) > 0.985;                    // five frozen waterfalls
            for (int h = LAKE - 3; h <= ROOF + 4; h++) {
                double in = d - wall(a, h);
                if (in < 0 && h > LAKE - 1) {
                    if (h <= ROOF || Math.hypot(x, z) < 7) continue;                     // the open air and the hole in the roof
                    in = h - ROOF;
                }
                if (in > 4 || Math.hypot(x, z) < 7 && h > 20) continue;
                s.set(x, h, z, h < LAKE ? Material.PACKED_ICE : skin(x, h, z, in, fall));
            }
        }
    }

    private Material skin(int x, int h, int z, double in, boolean fall) {
        if (fall && in < 1.6) return r.nextInt(5) == 0 ? Material.SEA_LANTERN : r.nextInt(3) == 0 ? Material.LIGHT_BLUE_STAINED_GLASS : Material.BLUE_ICE;
        double band = Math.sin(h * 0.55 + 2.2 * noise.noise(x / 13.0, z / 13.0)), vein = noise.noise(x / 6.0, h / 6.0, z / 6.0);
        if (vein > 0.8) return Material.SEA_LANTERN;                                       // light that shines through the ice
        if (vein > 0.6) return Material.LIGHT_BLUE_STAINED_GLASS;
        if (vein < -0.72) return Material.CALCITE;
        if (band > 0.72) return Material.BLUE_ICE;
        if (h > 0 && band < -0.55) return Material.SNOW_BLOCK;
        return Material.PACKED_ICE;
    }

    /** Dark water far below, ice floes on it and crystals that stand in it. */
    private void lake() {
        for (int x = -OUT; x <= OUT; x++) for (int z = -OUT; z <= OUT; z++) {
            if (!s.block(x, LAKE, z).isEmpty()) continue;
            double n = noise.noise(x / 7.0, z / 7.0);
            s.set(x, LAKE, z, n > 0.45 ? Material.SNOW_BLOCK : n > 0.3 ? Material.PACKED_ICE : Material.WATER);
        }
        for (int i = 0; i < 9; i++) {
            double a = i * 0.7, d = 9 + 7 * (i % 3) / 2.0;
            crystal((int) (Math.cos(a) * d), LAKE, (int) (Math.sin(a) * d), 5 + r.nextInt(3), (r.nextDouble() - 0.5) * 0.7, (r.nextDouble() - 0.5) * 0.7, i % 3 == 0);
        }
    }

    /** A leaning crystal with a lit heart that ends in a point. */
    private void crystal(int x, int h, int z, int length, double leanX, double leanZ, boolean purple) {
        Material skin = purple ? Material.PURPLE_STAINED_GLASS : Material.LIGHT_BLUE_STAINED_GLASS;
        for (int i = 0; i < length; i++) {
            int cx = x + (int) Math.round(leanX * i), cz = z + (int) Math.round(leanZ * i), size = i < length - 2 ? 1 : 0;
            for (int dx = -size; dx <= size; dx++) for (int dz = -size; dz <= size; dz++)
                if (Math.abs(dx) + Math.abs(dz) <= 1) s.set(cx + dx, h + i, cz + dz, dx == 0 && dz == 0 && size > 0 ? Material.SEA_LANTERN : skin);
        }
    }

    /** Icicles under the roof (never lower than 11 blocks above the floor) and crystals out of the wall. */
    private void icicles() {
        for (int i = 0; i < 90; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = 9 + r.nextDouble() * 19;
            int x = (int) Math.round(Math.cos(a) * d), z = (int) Math.round(Math.sin(a) * d), top = 12;
            while (top < ROOF && s.block(x, top, z).isEmpty()) top++;
            if (top >= ROOF || top <= 13) continue;
            int length = Math.min(top - 11, 3 + r.nextInt(8));
            boolean thick = length > 5, lit = r.nextInt(5) == 0;
            for (int k = 0; k < length; k++) {
                s.set(x, top - 1 - k, z, lit && k == length - 2 ? Material.SEA_LANTERN : k > length / 2 ? Material.BLUE_ICE : Material.PACKED_ICE);
                if (thick && k < length / 2) for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
                    if (s.block(x + o[0], top - 1 - k, z + o[1]).isEmpty()) s.set(x + o[0], top - 1 - k, z + o[1], Material.PACKED_ICE);
            }
        }
        for (int i = 0; i < 14; i++) {
            double a = i * Math.PI * 2 / 14 + 0.2;
            int h = -14 + r.nextInt(24);
            double d = wall(a, h) / Math.pow(Math.pow(Math.cos(a), 4) + Math.pow(Math.sin(a), 4), 0.25);
            for (int k = 0; k < 3; k++) {
                int x = (int) Math.round(Math.cos(a) * (d - k)), z = (int) Math.round(Math.sin(a) * (d - k));
                s.set(x, h + k, z, k == 0 ? Material.SEA_LANTERN : i % 3 == 0 ? Material.PURPLE_STAINED_GLASS : Material.LIGHT_BLUE_STAINED_GLASS);
            }
        }
    }

    /** Rings of light and ice under the hole in the roof, held by four chains of ice. */
    private void chandelier() {
        int h = 17;
        for (int i = 0; i < 4; i++) {
            double radius = 7 - i * 1.8;
            s.hoop(0, h - i * 2, 0, radius, 1, i % 2 == 0 ? Material.BLUE_ICE : Material.PACKED_ICE);
            for (int k = 0; k < 12; k++) {
                double a = Math.PI * 2 * k / 12;
                int x = (int) Math.round(Math.cos(a) * (radius - 0.5)), z = (int) Math.round(Math.sin(a) * (radius - 0.5));
                if (k % 3 == 0 || i > 1) s.set(x, h - i * 2 - 1, z, k % 2 == 0 ? Material.SEA_LANTERN : Material.LIGHT_BLUE_STAINED_GLASS);
                if (k % 3 == 0 && i < 3) s.set(x, h - i * 2 - 2, z, Material.LIGHT_BLUE_STAINED_GLASS);
            }
        }
        for (int t = 0; t < 4; t++) for (int k = 0; k < 10; k++) s.turn(t).set(6 + k / 4, h + 1 + k, 0, Material.BLUE_ICE);
        for (int k = 0; k < 8; k++) s.set(0, h - k, 0, k % 3 == 2 ? Material.SEA_LANTERN : Material.BLUE_ICE);
        for (int k = 0; k < 4; k++) s.turn(k).box(0, h, 1, 0, h, 6, Material.PACKED_ICE);
    }
}
