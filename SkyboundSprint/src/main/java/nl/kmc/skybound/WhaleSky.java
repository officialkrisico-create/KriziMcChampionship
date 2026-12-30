package nl.kmc.skybound;

import nl.kmc.game.api.ArenaSketch;
import nl.kmc.game.api.Scenery;
import org.bukkit.Location;
import org.bukkit.Material;

import java.util.Random;

import static org.bukkit.Material.*;

/**
 * The course of Skybound Sprint: out along the north, round the turn under the sun and back along the south, with a whale as long
 * as the course is wide swimming through the air in between. Everything beside the route stays out of reach, and the clouds lie
 * below the height where you count as fallen, so nobody ever lands on scenery.
 */
final class WhaleSky {

    /** The two straights: runners go east at z = {@value #OUT} and come back at z = {@value #BACK}. */
    static final int OUT = -20, BACK = 25;
    private static final Material[] RAINBOW = {RED_CONCRETE, ORANGE_CONCRETE, YELLOW_CONCRETE, LIME_CONCRETE, LIGHT_BLUE_CONCRETE, BLUE_CONCRETE, PURPLE_CONCRETE};
    private static final Material[] ROCK = {DIRT, STONE, ANDESITE};

    /** Checkpoint platforms: x from, x to, z from, z to, height of the floor. */
    static final int[][] CHECKPOINTS = {
            {-43, -37, -22, -18, 0}, {-17, -12, -23, -17, 0}, {4, 9, -23, -17, 5}, {21, 27, -24, -16, 5},
            {39, 48, -25, -15, 5}, {39, 48, 20, 30, 9}, {10, 15, 21, 29, 9}, {-8, -2, 21, 29, 9}};

    private final ArenaSketch s;
    private final Scenery scenery;
    private final Location middle;
    private final Random r = new Random(11);

    WhaleSky(Location middle) { this.middle = middle; s = new ArenaSketch(middle); scenery = new Scenery(middle.getWorld(), 11); }

    ArenaSketch build() {
        for (int x = -100; x <= 96; x++) for (int z = -76; z <= 76; z++) for (int h = -34; h <= 58; h++) if (!s.block(x, h, z).isEmpty()) s.set(x, h, z, AIR);
        clouds();
        whale();
        rainbow();
        sun();
        farIsles();
        for (int[] b : new int[][]{{-34, 6, -52}, {14, 16, -56}, {-50, 14, 58}, {30, 20, 58}, {-84, 12, 2}}) balloon(b[0], b[1], b[2], r.nextInt(7));
        wayOut();
        turn();
        wayBack();
        return s;
    }

    // ── The course ────────────────────────────────────────────────────────────

    /** A piece of floating land: flat on top, thinner and rougher downwards, never wider than its top. */
    private void land(int x1, int x2, int z1, int z2, int h, Material a, Material b) {
        double cx = (x1 + x2) / 2.0, cz = (z1 + z2) / 2.0, hx = (x2 - x1) / 2.0 + 0.5, hz = (z2 - z1) / 2.0 + 0.5;
        int deep = (int) Math.round(Math.min(hx, hz) * 1.5) + 2;
        for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
            boolean edge = x == x1 || x == x2 || z == z1 || z == z2;
            s.set(x, h, z, edge ? b : a);
            double d = Math.max(Math.abs(x - cx) / hx, Math.abs(z - cz) / hz);
            int down = (int) Math.round((1 - d * d) * deep + r.nextDouble() * 1.6);
            for (int k = 1; k <= down; k++) s.set(x, h - k, z, ROCK[Math.min(2, k / 2)]);
        }
    }

    /** A coloured crystal that hangs below a stepping stone. */
    private void step(int x1, int x2, int z1, int z2, int h, int colour) {
        s.box(x1, h, z1, x2, h, z2, RAINBOW[Math.floorMod(colour, 7)]);
        Material glass = Material.valueOf(RAINBOW[Math.floorMod(colour, 7)].name().replace("CONCRETE", "STAINED_GLASS"));
        s.box(x1, h - 3, z1, x2, h - 1, z2, glass);
        s.box(x1, h - 7, z1, x1, h - 4, z1, glass);
    }

    private void cloud(int x1, int x2, int z1, int z2, int h) {
        s.box(x1, h, z1, x2, h, z2, WHITE_CONCRETE);
        s.box(x1, h - 1, z1, x2, h - 1, z2, WHITE_WOOL);
        s.box(x1 + (x2 - x1) / 2, h - 2, z1, x1 + (x2 - x1) / 2, h - 2, z2, LIGHT_GRAY_WOOL);
    }

    private void basket(int x, int h, int z, int colour) {
        s.box(x - 1, h, z - 1, x + 1, h, z + 1, YELLOW_CONCRETE);
        s.box(x - 1, h - 2, z - 1, x + 1, h - 1, z + 1, BARREL);
        for (int a = -2; a <= 2; a += 4) for (int b = -2; b <= 2; b += 4) s.box(x + a, h, z + b, x + a, h + 8, z + b, OAK_FENCE);
        envelope(x, h + 14, z, 6, colour);
    }

    /** Two pillars and a beam over a platform; runners go through along x. */
    private void arch(int x, int h, int z, int half, int high, Material post, Material beam) {
        for (int side = -1; side <= 1; side += 2) { s.box(x, h + 1, z + side * half, x, h + high, z + side * half, post); s.set(x, h + high + 1, z + side * half, SEA_LANTERN); }
        s.box(x, h + high, z - half, x, h + high, z + half, beam);
    }

    private void wayOut() {
        land(-64, -46, -26, -14, 0, GRASS_BLOCK, LIME_CONCRETE);                                    // start: room for eight teams of four
        for (int z = -26; z <= -14; z++) for (int x = -47; x <= -46; x++) s.set(x, 0, z, (x + z & 1) == 0 ? WHITE_CONCRETE : BLACK_CONCRETE);
        arch(-46, 0, OUT, 6, 8, QUARTZ_PILLAR, LIME_CONCRETE);
        s.box(-46, 7, -25, -46, 7, -15, LIME_STAINED_GLASS);
        land(-43, -37, -22, -18, 0, WHITE_CONCRETE, LIGHT_BLUE_CONCRETE);
        // the safe way round through a hedge garden ...
        land(-36, -34, -29, -22, 0, MOSS_BLOCK, MOSS_BLOCK);
        land(-33, -21, -29, -27, 0, MOSS_BLOCK, MOSS_BLOCK);
        land(-20, -18, -29, -22, 0, MOSS_BLOCK, MOSS_BLOCK);
        // ... or straight across the clouds
        for (int x = -34; x <= -19; x += 3) { s.set(x, 0, OUT, WHITE_CONCRETE); s.set(x, -1, OUT, WHITE_WOOL); s.set(x, -2, OUT, LIGHT_GRAY_WOOL); }
        // the basket of a balloon holds the bonus
        basket(-27, 0, -33, 1);
        land(-17, -12, -23, -17, 0, WHITE_CONCRETE, LIGHT_BLUE_CONCRETE);
        for (int i = 0; i < 4; i++) step(-9 + i * 3, -8 + i * 3, -21, -20, 1 + i, i);
        land(4, 9, -23, -17, 5, WHITE_CONCRETE, LIGHT_BLUE_CONCRETE);
        s.set(9, 5, OUT, PURPLE_GLAZED_TERRACOTTA);
        land(21, 27, -24, -16, 5, WHITE_CONCRETE, LIGHT_BLUE_CONCRETE);
        for (int x = 28; x <= 38; x++) if (x != 32 && x != 35) s.set(x, 5, OUT, RAINBOW[Math.floorMod(x, 7)]);
    }

    private void turn() {
        land(39, 48, -25, -15, 5, GRASS_BLOCK, LIGHT_BLUE_CONCRETE);
        scenery.tree(middle.getBlockX() + 46, middle.getBlockY() + 6, middle.getBlockZ() - 23, CHERRY_LOG, CHERRY_LEAVES);
        int[] high = {5, 6, 6, 7, 7, 8, 8, 9};
        for (int i = 0; i < 8; i++) cloud(43, 45, -12 + i * 4, -11 + i * 4, high[i]);
        land(39, 48, 20, 30, 9, GRASS_BLOCK, LIGHT_BLUE_CONCRETE);
        scenery.tree(middle.getBlockX() + 46, middle.getBlockY() + 10, middle.getBlockZ() + 28, CHERRY_LOG, CHERRY_LEAVES);
    }

    private void wayBack() {
        // the safe way: a wooden pier with a gap and two turning arms; straight on: single stones, two of them come and go
        for (int x = 16; x <= 38; x++) for (int z = 31; z <= 33; z++) if (x != 27 && x != 28) s.set(x, 9, z, z == 32 ? SPRUCE_PLANKS : OAK_PLANKS);
        s.box(36, 9, 27, 38, 9, 30, OAK_PLANKS);
        s.box(16, 9, 27, 18, 9, 30, OAK_PLANKS);
        for (int x : new int[]{17, 25, 30, 37}) s.box(x, 2, 32, x, 8, 32, SPRUCE_LOG);
        for (int x = 18; x <= 36; x += 3) { s.set(x, 9, BACK, WHITE_CONCRETE); if (x != 24 && x != 30) { s.set(x, 8, BACK, WHITE_WOOL); s.set(x, 7, BACK, LIGHT_GRAY_WOOL); } }
        basket(21, 9, 37, 6);
        land(10, 15, 21, 29, 9, WHITE_CONCRETE, LIGHT_BLUE_CONCRETE);
        s.set(10, 9, BACK, PURPLE_GLAZED_TERRACOTTA);
        land(-8, -2, 21, 29, 9, WHITE_CONCRETE, LIGHT_BLUE_CONCRETE);
        int[] down = {8, 6, 4, 2, 1};
        for (int i = 0; i < 5; i++) step(-12 - i * 4, -11 - i * 4, 24, 26, down[i], i + 1);
        for (int x = -43; x <= -31; x++) if (x != -35 && x != -39) s.set(x, 0, BACK, RAINBOW[Math.floorMod(x, 7)]);
        temple();
    }

    /** The finish: a golden temple. */
    private void temple() {
        land(-58, -44, 18, 32, 0, GOLD_BLOCK, QUARTZ_BLOCK);
        for (int z = 19; z <= 31; z++) if (z != BACK) s.set(-45, 0, z, (z & 1) == 0 ? BLACK_CONCRETE : WHITE_CONCRETE);
        for (int side = -1; side <= 1; side += 2) for (int x = -57; x <= -45; x += 4) {
            s.box(x, 1, BACK + side * 6, x, 9, BACK + side * 6, QUARTZ_PILLAR);
            s.set(x, 9, BACK + side * 6, GOLD_BLOCK);
        }
        for (int k = 0; k <= 7; k++) for (int x = -58; x <= -44; x++) for (int side = -1; side <= 1; side += 2) s.set(x, 10 + k, BACK + side * (7 - k), k == 0 ? GOLD_BLOCK : x == -58 || x == -44 ? GOLD_BLOCK : YELLOW_CONCRETE);
        for (int z = 19; z <= 31; z++) for (int h = 10; h < 17 - Math.abs(z - BACK); h++) for (int x : new int[]{-58, -44}) s.set(x, h, z, Math.abs(z - BACK) + Math.abs(h - 13) < 3 ? OCHRE_FROGLIGHT : QUARTZ_BLOCK);
        for (int x = -56; x <= -46; x += 5) s.set(x, 9, BACK, SHROOMLIGHT);
        s.box(-57, 1, 23, -57, 2, 27, QUARTZ_BLOCK);
        s.box(-57, 3, 25, -57, 3, 25, GOLD_BLOCK);
        for (int z : new int[]{24, 26}) s.set(-57, 3, z, CANDLE);
    }

    // ── The sky ───────────────────────────────────────────────────────────────

    private void whale() {
        var s = new ArenaSketch(middle.clone().add(-7, 0, 0));              // well clear of the cloud stairs behind its tail
        double cz = 2;
        for (int x = -32; x <= 34; x++) {
            // thick at the head, thin at the tail; the tail bends up
            double t = (x + 32) / 66.0, size = t < 0.3 ? Math.sqrt(Math.max(0, 1 - Math.pow((0.3 - t) / 0.3, 2.4))) : Math.pow(Math.max(0, 1 - (t - 0.3) / 0.74), 0.9);
            double rz = 0.7 + 7.6 * size, rh = 0.7 + 7.4 * size, mid = 1 + Math.pow(Math.max(0, t - 0.45), 2) * 26;
            for (int z = -9; z <= 9; z++) for (int h = -9; h <= 9; h++) {
                double d = Math.pow(z / rz, 2) + Math.pow(h / rh, 2);
                if (d > 1) continue;
                int hh = (int) Math.round(mid + h);
                boolean belly = h < -rh * 0.25, groove = belly && Math.floorMod(z, 3) == 0;
                Material m = groove ? LIGHT_GRAY_CONCRETE : belly ? WHITE_CONCRETE : (Math.abs(x * 31 + z * 17 + h * 7) % 23 == 0) ? LIGHT_BLUE_CONCRETE : h > rh * 0.55 ? BLUE_CONCRETE : CYAN_CONCRETE;
                s.set(x, hh, (int) (cz + z), m);
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            s.blob(-22, 0.5, cz + side * 7, 1.6, 1.6, 1.2, WHITE_CONCRETE);
            s.blob(-22.5, 0.5, cz + side * 8, 0.9, 0.9, 0.6, BLACK_CONCRETE);
            for (int x = -31; x <= -18; x++) { double t = (x + 32) / 66.0; double size = Math.sqrt(Math.max(0, 1 - Math.pow((0.3 - Math.min(0.3, t)) / 0.3, 2.4))); s.set(x, -2, (int) Math.round(cz + side * (0.6 + 7.3 * size)), BLACK_CONCRETE); }
            for (int k = 0; k < 9; k++) s.box(-12 + k / 2, -4 - k, (int) cz + side * (6 + k / 4), -5 + k / 2 - k / 3, -4 - k, (int) cz + side * (7 + k / 4), BLUE_CONCRETE);      // fins point down, away from the runners
            for (int k = 0; k <= 9; k++) s.box(33 + k / 2, 10 + k / 3, (int) cz + side * k, 38 + k / 2 - k / 3, 10 + k / 3, (int) cz + side * k, BLUE_CONCRETE);                       // tail
        }
        // the spout
        for (int h = 9; h <= 17; h++) s.set(-14, h, (int) cz, h % 2 == 0 ? LIGHT_BLUE_STAINED_GLASS : WHITE_STAINED_GLASS);
        for (int a = 0; a < 12; a++) for (int k = 0; k < 6; k++) s.set((int) Math.round(-14 + Math.cos(a * Math.PI / 6) * k), (int) Math.round(18 + k * 0.9 - k * k * 0.25), (int) Math.round(cz + Math.sin(a * Math.PI / 6) * k), k % 2 == 0 ? LIGHT_BLUE_STAINED_GLASS : WHITE_STAINED_GLASS);
    }

    private void rainbow() {
        for (double a = 0; a <= Math.PI; a += 0.006) for (double d = 0; d < 7; d += 0.5) {
            Material m = Material.valueOf(RAINBOW[(int) d].name().replace("CONCRETE", "STAINED_GLASS"));
            int x = (int) Math.round(-4 + Math.cos(a) * (62 - d)), h = (int) Math.round(-12 + Math.sin(a) * (62 - d));
            s.set(x, h, 46, m); s.set(x, h, 47, m);
        }
    }

    private void sun() {
        for (int z = -26; z <= 26; z++) for (int h = -26; h <= 26; h++) {
            double d = Math.hypot(z, h), a = Math.atan2(h, z);
            int x = 88;
            if (d <= 14.5) s.set(x - (d < 13 ? 1 : 0), 18 + h, 2 + z, d > 13 ? ORANGE_CONCRETE : OCHRE_FROGLIGHT);
            else if (d > 16.5 && d < 25 - Math.abs(Math.sin(a * 6)) * 9 && Math.abs(Math.sin(a * 6)) < 0.75) s.set(x, 18 + h, 2 + z, d < 20 ? YELLOW_CONCRETE : ORANGE_CONCRETE);
        }
        for (int side = -1; side <= 1; side += 2) { s.blob(86, 22, 2 + side * 5, 1, 2.6, 1.6, BLACK_CONCRETE); s.blob(86, 17, 2 + side * 9, 0.6, 1.5, 2, PINK_CONCRETE); }
        for (int z = -6; z <= 6; z++) s.box(86, (int) Math.round(12 + z * z / 11.0), 2 + z, 86, (int) Math.round(13 + z * z / 11.0), 2 + z, BLACK_CONCRETE);
    }

    private void farIsles() {
        int ax = middle.getBlockX(), ay = middle.getBlockY(), az = middle.getBlockZ();
        Material[] grass = {GRASS_BLOCK, GRASS_BLOCK, MOSS_BLOCK};
        int[][] isles = {{-6, 4, -58, 11}, {52, 0, -60, 9}, {-70, -4, -54, 10}, {4, -2, 66, 8}, {62, 6, 60, 10}, {-80, 2, 40, 9}};
        for (int i = 0; i < isles.length; i++) {
            int[] q = isles[i];
            scenery.isle(ax + q[0], ay + q[1], az + q[2], q[3], grass, ROCK);
            boolean tower = i % 2 == 0;
            if (tower) castle(q[0], q[1], q[2], RAINBOW[(i * 2 + 4) % 7]);
            for (int k = 0; k < 4; k++) scenery.tree(ax + q[0] + (k < 2 ? -1 : 1) * (q[3] - 4), ay + q[1] + 1, az + q[2] + (k % 2 == 0 ? -1 : 1) * 3, i % 2 == 0 ? CHERRY_LOG : OAK_LOG, i % 2 == 0 ? CHERRY_LEAVES : OAK_LEAVES);
            int side = q[2] < 0 ? 1 : -1;                                                         // a waterfall towards the course
            for (int h = q[1]; h >= -16; h--) s.box(q[0] - 1, h, q[2] + side * (q[3] + 1), q[0] + 1, h, q[2] + side * (q[3] + 1), h % 3 == 0 ? WHITE_STAINED_GLASS : LIGHT_BLUE_STAINED_GLASS);
        }
    }

    private void castle(int x, int h, int z, Material roof) {
        int[][] towers = {{0, 0, 3, 16}, {-4, 2, 2, 10}, {4, -2, 2, 12}};
        for (int[] t : towers) {
            for (int k = 1; k <= t[3]; k++) s.hoop(x + t[0], h + k, z + t[1], t[2] + 0.4, 1.2, k == t[3] ? QUARTZ_BRICKS : WHITE_TERRACOTTA);
            for (int k = 0; k <= t[2] * 3; k++) s.disc(x + t[0], h + t[3] + 1 + k, z + t[1], (t[2] + 1.4) * (1 - k / (t[2] * 3.0 + 1)), roof);
            for (int k = 4; k < t[3] - 1; k += 4) for (int side = -1; side <= 1; side += 2) { s.set(x + t[0], h + k, z + t[1] + side * t[2], OCHRE_FROGLIGHT); s.set(x + t[0] + side * t[2], h + k, z + t[1], OCHRE_FROGLIGHT); }
        }
    }

    private void envelope(int x, int h, int z, int size, int colour) {
        for (int a = -size; a <= size; a++) for (int c = -size; c <= size; c++) for (int b = -size; b <= size; b++) {
            double wide = b < 0 ? size + b * 0.6 : size, d = Math.pow(a / wide, 2) + Math.pow(c / wide, 2) + Math.pow(b / (double) size, 2);
            if (d > 1 || d < 0.55) continue;
            int part = Math.floorMod((int) Math.floor((Math.atan2(c, a) + Math.PI) / (Math.PI / 6)), 2);
            s.set(x + a, h + b, z + c, b == 0 ? YELLOW_WOOL : part == 0 ? RAINBOW[Math.floorMod(colour, 7)] : WHITE_WOOL);
        }
    }

    private void balloon(int x, int h, int z, int colour) {
        envelope(x, h + 12, z, 8, colour);
        s.box(x - 1, h, z - 1, x + 1, h + 1, z + 1, BARREL);
        for (int a = -1; a <= 1; a += 2) for (int b = -1; b <= 1; b += 2) s.box(x + a, h + 2, z + b, x + a, h + 5, z + b, OAK_FENCE);
        s.set(x, h + 3, z, SHROOMLIGHT);
    }

    /** A sea of clouds, well below the height where a runner is put back. */
    private void clouds() {
        for (int x = -100; x <= 96; x++) for (int z = -76; z <= 76; z++) {
            double n = Math.sin(x * 0.11 + 1.3) + Math.cos(z * 0.13) + Math.sin((x - z) * 0.07) + Math.cos((x + z) * 0.19) * 0.6;
            if (n < 0.2) continue;
            s.set(x, -20, z, WHITE_WOOL);
            if (n > 1) s.set(x, -19, z, WHITE_WOOL);
            if (n > 1.7) s.set(x, -18, z, WHITE_CONCRETE);
            if (n > 0.8) s.set(x, -21, z, LIGHT_GRAY_WOOL);
        }
    }
}
