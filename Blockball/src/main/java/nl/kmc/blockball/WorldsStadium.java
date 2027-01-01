package nl.kmc.blockball;

import nl.kmc.game.api.ArenaSketch;
import org.bukkit.Location;
import org.bukkit.Material;

import java.util.Random;

import static org.bukkit.Material.*;

/**
 * The arena of Blockball: four worlds in one stadium. Jungle grass, a beach, a frozen lake and the moon lie side by side as four
 * fields of the same size, between full stands. Teams that wait stand on a glass deck in the middle, under a football as big as a
 * house, and look down on all four matches.
 */
final class WorldsStadium {

    /** The middle of each field, and half its size without the middle block (so 29 x 17). */
    static final int[][] FIELDS = {{-19, -14}, {19, -14}, {-19, 14}, {19, 14}};
    static final int HALF_X = 14, HALF_Z = 8, DECK = 9;
    private static final int EDGE_X = 42, EDGE_Z = 32, ROWS = 12;

    private final ArenaSketch s;
    private final Random r = new Random(8);

    private final java.util.List<Location> seats = new java.util.ArrayList<>();
    /** Where the fans sit who can jump (see {@link Crowd}). */
    java.util.List<Location> seats() { return seats; }

    WorldsStadium(Location middle) { s = new ArenaSketch(middle); }

    ArenaSketch build() {
        for (int x = -62; x <= 62; x++) for (int z = -52; z <= 52; z++) for (int h = -4; h <= 46; h++) if (!s.block(x, h, z).isEmpty()) s.set(x, h, z, AIR);
        for (int x = -EDGE_X; x <= EDGE_X; x++) for (int z = -EDGE_Z; z <= EDGE_Z; z++) {
            s.set(x, -1, z, POLISHED_DEEPSLATE);
            s.set(x, 0, z, (Math.floorDiv(x, 3) + Math.floorDiv(z, 3) & 1) == 0 ? POLISHED_ANDESITE : SMOOTH_STONE);
        }
        stands();
        for (int i = 0; i < 4; i++) field(i);
        corners();
        deck();
        ball(0, 27, 0, 7.4);
        for (int x = -2; x <= 2; x += 4) for (int z = -2; z <= 2; z += 4) s.box(x, 34, z, x, 42, z, IRON_BARS);
        for (int x = -39; x <= 39; x += 3) for (int z = -30; z <= 30; z += 3) if (s.block(x, 5, z).isEmpty()) s.set(x, 5, z, LIGHT);
        for (int x = -56; x <= 56; x += 7) for (int z = -46; z <= 46; z += 7) for (int h = 14; h <= 28; h += 7) if (s.block(x, h, z).isEmpty()) s.set(x, h, z, LIGHT);
        return s;
    }

    // ── The four worlds ───────────────────────────────────────────────────────

    private void field(int i) {
        int cx = FIELDS[i][0], cz = FIELDS[i][1];
        Material line = i == 2 ? BLUE_CONCRETE : WHITE_CONCRETE;
        for (int x = -HALF_X; x <= HALF_X; x++) for (int z = -HALF_Z; z <= HALF_Z; z++) {
            boolean stripe = Math.floorMod(Math.floorDiv(x + 1, 3), 2) == 0;
            double ring = Math.hypot(x, z);
            boolean lines = x == 0 || ring > 3.5 && ring < 4.5 || ring < 0.5 || Math.abs(x) == HALF_X - 5 && Math.abs(z) <= 6 || Math.abs(z) == 6 && Math.abs(x) > HALF_X - 5;
            Material m = switch (i) {
                case 0 -> stripe ? GREEN_CONCRETE : LIME_CONCRETE;
                case 1 -> stripe ? SMOOTH_SANDSTONE : YELLOW_TERRACOTTA;
                case 2 -> stripe ? LIGHT_BLUE_CONCRETE : SNOW_BLOCK;
                default -> r.nextInt(26) == 0 ? VERDANT_FROGLIGHT : stripe ? PURPLE_CONCRETE : BLACK_CONCRETE;
            };
            boolean goal = Math.abs(x) >= HALF_X - 2 && Math.abs(z) <= 4;
            s.set(cx + x, 0, cz + z, goal ? x < 0 ? RED_CONCRETE : BLUE_CONCRETE : lines ? line : m);
        }
        // glass all round, as high as the ball can go, with a rim of light
        Material rim = new Material[]{VERDANT_FROGLIGHT, OCHRE_FROGLIGHT, SEA_LANTERN, PEARLESCENT_FROGLIGHT}[i];
        for (int x = -HALF_X - 1; x <= HALF_X + 1; x++) for (int z = -HALF_Z - 1; z <= HALF_Z + 1; z++) {
            boolean ex = Math.abs(x) == HALF_X + 1, ez = Math.abs(z) == HALF_Z + 1;
            if (!ex && !ez) continue;
            for (int h = 1; h <= 6; h++) s.set(cx + x, h, cz + z, ex && ez ? QUARTZ_PILLAR : GLASS);
            s.set(cx + x, 0, cz + z, rim);
            if (ex && ez) s.set(cx + x, 7, cz + z, rim);
        }
        for (int side = -1; side <= 1; side += 2) {
            int gx = cx + side * (HALF_X + 1);
            Material net = side < 0 ? RED_STAINED_GLASS : BLUE_STAINED_GLASS;
            s.box(gx, 1, cz - 5, gx, 4, cz + 5, WHITE_CONCRETE);
            s.box(gx, 1, cz - 4, gx, 3, cz + 4, net);
            s.box(gx + side, 1, cz - 4, gx + side, 3, cz + 4, side < 0 ? RED_CONCRETE : BLUE_CONCRETE);
            for (int z = -4; z <= 4; z += 2) s.set(gx + side, 2, cz + z, SEA_LANTERN);
        }
        // the world goes on beside the field
        int out = cx < 0 ? -1 : 1, x0 = out * 39;
        Material ground = new Material[]{GRASS_BLOCK, SMOOTH_SANDSTONE, SNOW_BLOCK, END_STONE}[i];
        s.box(out * 37, 0, cz - 8, out * 41, 0, cz + 8, ground);
        switch (i) {
            case 0 -> { for (int z = -7; z <= 7; z += 7) jungleTree(x0, cz + z, 9 + Math.abs(z) / 3); }
            case 1 -> { palm(x0, cz - 6); palm(x0, cz + 6); parasol(x0, cz); }
            case 2 -> { snowman(x0, cz - 5); snowman(x0, cz + 5); s.disc(x0, 1, cz, 1.2, PACKED_ICE); for (int h = 1; h < 8; h++) s.set(x0, h, cz, h < 6 ? PACKED_ICE : BLUE_ICE); }
            default -> { rocket(x0, cz - 5); s.blob(x0, 12, cz + 5, 4, 4, 4, ORANGE_TERRACOTTA); s.hoop(x0, 12, cz + 5, 6.6, 1.4, YELLOW_STAINED_GLASS); s.box(x0, 1, cz + 5, x0, 8, cz + 5, IRON_BARS); }
        }
    }

    private void jungleTree(int x, int z, int high) {
        s.box(x, 1, z, x, high, z, JUNGLE_LOG);
        s.blob(x, high + 1, z, 3.4, 2.4, 3.4, JUNGLE_LEAVES);
        s.blob(x, high - 3, z, 2.2, 1.2, 2.2, JUNGLE_LEAVES);
        keep(x, high, z, 4);
    }

    private void palm(int x, int z) {
        s.box(x, 1, z, x, 9, z, STRIPPED_JUNGLE_LOG);
        for (int k = 1; k <= 4; k++) for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}}) if (k < 4 || d[0] * d[1] == 0) s.set(x + d[0] * k, 10 - k / 3 - (k == 4 ? 1 : 0), z + d[1] * k, OAK_LEAVES);
        s.set(x, 10, z, OAK_LEAVES);
        keep(x, 10, z, 5);
    }

    /** Leaves so far from a log would wither away. */
    private void keep(int x, int h, int z, int n) {
        for (int a = -n; a <= n; a++) for (int b = -n; b <= n; b++) for (int c = -n; c <= n; c++) {
            var block = s.block(x + a, h + b, z + c);
            if (block.getBlockData() instanceof org.bukkit.block.data.type.Leaves l) { l.setPersistent(true); block.setBlockData(l, false); }
        }
    }

    private void parasol(int x, int z) {
        s.box(x, 1, z, x, 5, z, WHITE_CONCRETE);
        for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) s.set(x + a, a == 0 && b == 0 ? 6 : 5, z + b, (a + b & 1) == 0 ? RED_WOOL : WHITE_WOOL);
        s.box(x - 1, 1, z + 1, x + 1, 1, z + 1, LIGHT_BLUE_WOOL);
    }

    private void snowman(int x, int z) {
        s.blob(x, 3, z, 2.6, 2.6, 2.6, SNOW_BLOCK); s.blob(x, 6.6, z, 2, 2, 2, SNOW_BLOCK); s.blob(x, 9.4, z, 1.5, 1.5, 1.5, SNOW_BLOCK);
        int in = x < 0 ? 1 : -1;
        s.set(x + in * 2, 9, z, ORANGE_CONCRETE);
        for (int b = -1; b <= 1; b += 2) s.set(x + in, 10, z + b, BLACK_CONCRETE);
        s.box(x - 1, 11, z - 1, x + 1, 11, z + 1, BLACK_CONCRETE); s.box(x, 12, z, x, 13, z, BLACK_CONCRETE);
        for (int h = 3; h <= 7; h += 2) s.set(x + in * 2, h, z, COAL_BLOCK);
    }

    private void rocket(int x, int z) {
        for (int h = 0; h < 14; h++) s.disc(x, 2 + h, z, h < 9 ? 2.2 : 2.2 * (14 - h) / 5.0, h == 3 || h > 9 ? RED_CONCRETE : WHITE_CONCRETE);
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) s.box(x + d[0] * 2, 1, z + d[1] * 2, x + d[0] * 2, 4, z + d[1] * 2, RED_CONCRETE);
        s.set(x + (x < 0 ? 2 : -2), 8, z, SEA_LANTERN);
        s.set(x, 1, z, SHROOMLIGHT);
    }

    // ── The stadium ───────────────────────────────────────────────────────────

    /** Twelve rows on all four sides, with a crowd in the colours of the world in front of it, and a roof with lights. */
    private void stands() {
        Material[] shirts = {RED_WOOL, BLUE_WOOL, WHITE_WOOL, YELLOW_WOOL, LIME_WOOL, ORANGE_WOOL, PURPLE_WOOL, LIGHT_BLUE_WOOL};
        Material[] heads = {TERRACOTTA, BROWN_TERRACOTTA, WHITE_TERRACOTTA, ORANGE_TERRACOTTA};
        for (int x = -EDGE_X - ROWS - 2; x <= EDGE_X + ROWS + 2; x++) for (int z = -EDGE_Z - ROWS - 2; z <= EDGE_Z + ROWS + 2; z++) {
            int row = Math.max(Math.abs(x) - EDGE_X, Math.abs(z) - EDGE_Z);
            if (row <= 0) continue;
            if (row > ROWS) { s.box(x, -1, z, x, 26, z, (x + z) % 9 == 0 ? LIGHT_GRAY_CONCRETE : GRAY_CONCRETE); if (Math.floorMod(x + z, 6) < 2) s.box(x, 21, z, x, 23, z, SEA_LANTERN); continue; }
            int h = 3 + row;
            boolean stairs = Math.abs(x) - EDGE_X >= Math.abs(z) - EDGE_Z ? Math.floorMod(z, 16) == 8 : Math.floorMod(x, 16) == 8;
            s.box(x, 0, z, x, h - 1, z, GRAY_CONCRETE);
            s.set(x, h, z, stairs ? YELLOW_CONCRETE : row % 2 == 0 ? LIGHT_GRAY_CONCRETE : SMOOTH_STONE);
            if (row == 1) { s.box(x, 1, z, x, 3, z, BLACK_CONCRETE); s.set(x, 2, z, Math.floorMod(x + z, 12) < 6 ? x < 0 ? z < 0 ? VERDANT_FROGLIGHT : SEA_LANTERN : z < 0 ? OCHRE_FROGLIGHT : PEARLESCENT_FROGLIGHT : BLACK_CONCRETE); }
            else if (!stairs && (row == 3 && Math.floorMod(x + z, 3) == 0 || row == 5 && Math.floorMod(x - z, 7) == 0)) seats.add(s.at(x, h + 1, z));
            else if (!stairs && row % 2 == 1 && r.nextInt(100) < 72) { s.set(x, h + 1, z, shirts[r.nextInt(shirts.length)]); s.set(x, h + 2, z, heads[r.nextInt(heads.length)]); }
            if (row >= 3) s.set(x, 27 + (ROWS - row) / 4, z, row == 3 ? SEA_LANTERN : row % 4 == 0 ? BLACK_CONCRETE : WHITE_CONCRETE);
        }
    }

    /** Above the corners of the stands: two golden cups and two footballs. */
    private void corners() {
        for (int side = -1; side <= 1; side += 2) {
            cup(side * 45, side * 35);
            s.disc(side * 45, 5, -side * 35, 6.5, QUARTZ_BLOCK); s.box(side * 45 - 2, 5, -side * 35 - 2, side * 45 + 2, 8, -side * 35 + 2, GOLD_BLOCK);
            ball(side * 45, 15, -side * 35, 6.4);
        }
    }

    private void cup(int x, int z) {
        s.disc(x, 5, z, 6.5, QUARTZ_BLOCK); s.disc(x, 6, z, 5, BLACK_CONCRETE); s.disc(x, 7, z, 4, GOLD_BLOCK);
        for (int h = 8; h <= 12; h++) s.disc(x, h, z, h == 10 ? 2.2 : 1.4, GOLD_BLOCK);
        for (int h = 0; h <= 10; h++) { double w = 2 + 4.6 * Math.sqrt(h / 10.0); s.disc(x, 13 + h, z, w, h == 6 ? YELLOW_CONCRETE : GOLD_BLOCK); }
        s.disc(x, 23, z, 5.4, OCHRE_FROGLIGHT);
        for (int side = -1; side <= 1; side += 2) for (double a = -1.4; a <= 1.5; a += 0.08) { int e = (int) Math.round(6 + Math.cos(a) * 3.4), h = (int) Math.round(18.5 + Math.sin(a) * 3.6); s.box(x + side * e, h, z - side * 0, x + side * e, h, z, GOLD_BLOCK); s.set(x, h, z + side * e, GOLD_BLOCK); }
    }

    /** A football: black where a corner of a twenty-sided shape lies. */
    private void ball(int cx, int ch, int cz, double size) {
        double g = (1 + Math.sqrt(5)) / 2, len = Math.hypot(1, g);
        double[][] spots = new double[12][];
        int n = 0;
        for (int a = -1; a <= 1; a += 2) for (int b = -1; b <= 1; b += 2) { spots[n++] = new double[]{0, a / len, b * g / len}; spots[n++] = new double[]{a / len, b * g / len, 0}; spots[n++] = new double[]{b * g / len, 0, a / len}; }
        int k = (int) Math.ceil(size);
        for (int x = -k; x <= k; x++) for (int h = -k; h <= k; h++) for (int z = -k; z <= k; z++) {
            double d = Math.sqrt(x * x + h * h + z * z);
            if (d > size || d < size - 1.8) continue;
            double best = -1;
            for (double[] p : spots) best = Math.max(best, (x * p[0] + h * p[1] + z * p[2]) / d);
            s.set(cx + x, ch + h, cz + z, best > 0.92 ? BLACK_CONCRETE : best > 0.885 ? LIGHT_GRAY_CONCRETE : WHITE_CONCRETE);
        }
    }

    /** Where the others wait: a round glass deck above the crossing, high enough to look into all four fields. */
    private void deck() {
        for (int h = 1; h < DECK; h++) s.disc(0, h, 0, 2.3, h % 3 == 0 ? SEA_LANTERN : WHITE_CONCRETE);
        for (int x = -10; x <= 10; x++) for (int z = -10; z <= 10; z++) {
            double d = Math.hypot(x, z);
            if (d > 10.3) continue;
            boolean spoke = Math.abs(x) == Math.abs(z) || x == 0 || z == 0;
            s.set(x, DECK, z, d > 9.3 ? GOLD_BLOCK : d < 2.6 ? SEA_LANTERN : spoke ? QUARTZ_BLOCK : LIGHT_BLUE_STAINED_GLASS);
            if (d > 9.3) for (int h = 1; h <= 3; h++) s.set(x, DECK + h, z, GLASS);
        }
    }
}
