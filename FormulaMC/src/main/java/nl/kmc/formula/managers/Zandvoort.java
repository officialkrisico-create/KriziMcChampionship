package nl.kmc.formula.managers;

import nl.kmc.formula.models.Circuit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;

import static org.bukkit.Material.*;

/**
 * The main circuit of Formula MC: Zandvoort. The road follows the real one bend by bend, about five times as small; only where two parts of
 * the road run close together they are a little further apart. Dunes with marram grass all round, the beach and the sea behind the main
 * stand, two banked bends, orange people everywhere, the village with its water tower, a windmill and tulips.
 */
public final class Zandvoort extends Track {

    private static final int STRAIGHT = -84, SEA = -109;
    /** The bends in driving order, from the line on. */
    static final double[][] BENDS = {{0, -84}, {18, -84}, {36, -84}, {54, -85}, {68, -85}, {81, -83}, {89, -77}, {88, -67}, {78, -62}, {62, -62}, {45, -62}, {34, -60}, {23, -60}, {11, -64}, {1, -62}, {-3, -53}, {3, -43},
            {14, -36}, {27, -29}, {36, -19}, {39, -6}, {43, 6}, {53, 14}, {63, 24}, {70, 37}, {77, 53}, {76, 69}, {66, 80}, {50, 82}, {34, 79}, {18, 78}, {3, 78}, {-9, 71}, {-13, 58}, {-12, 44}, {-4, 34}, {8, 33}, {16, 42}, {22, 54},
            {33, 61}, {43, 56}, {44, 44}, {39, 31}, {30, 18}, {18, 4}, {6, -10}, {-5, -23}, {-15, -32}, {-19, -43}, {-27, -52}, {-38, -49}, {-50, -40}, {-62, -32}, {-75, -31}, {-86, -39}, {-91, -53}, {-90, -67}, {-83, -78}, {-71, -84}, {-54, -84}, {-36, -84}, {-18, -84}};

    public Zandvoort(Location middle) { super(middle, BENDS, -112, 108, -124, 100); }

    public Location build() {
        clear(-4, 48);
        land();
        road();
        banks();
        stand(-52, -94, BlockFace.EAST, BlockFace.NORTH, 88, 9, ORANGE_CONCRETE);
        stand(97, -92, BlockFace.SOUTH, BlockFace.EAST, 34, 7, BLUE_CONCRETE);
        stand(48, 91, BlockFace.WEST, BlockFace.SOUTH, 46, 7, ORANGE_CONCRETE);
        stand(-36, -41, BlockFace.WEST, BlockFace.SOUTH, 12, 6, RED_CONCRETE);
        pits();
        bridge();
        village();
        mill(-66, 38);
        tulips();
        beach();
        posts();
        return spot(-20, 9, -70, 1, -0.4);
    }

    // ── Dunes, road and banks ─────────────────────────────────────────────────

    /** How high the sand lies here: nothing beside the road, up to seven blocks further on. */
    private int dune(int x, int z) {
        double free = d(x, z) - 15;
        if (free <= 0 || z < -88 || flat(x, z)) return 0;
        double n = Math.sin(x * 0.11 + z * 0.05) + Math.sin(z * 0.13 - x * 0.04 + 1.7) + 0.6 * Math.sin((x + z) * 0.23) + 1.3;
        return (int) Math.max(0, Math.min(7, n * 1.9 * Math.min(1, free / 9)));
    }

    /** Ground for the village, the mill, the tulips, the pits and the stands. */
    private static boolean flat(int x, int z) {
        return x < -38 && z > -14 && z < 96 || x > -60 && x < 2 && z > -78 && z < -60 || x > 90 || z > 87 || x > -52 && x < -32 && z > -42 && z < -30;
    }

    private void land() {
        for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
            double d = d(x, z);
            s.set(x, -1, z, SANDSTONE);
            if (z < SEA) { s.set(x, 0, z, WATER); s.set(x, -2, z, SANDSTONE); s.set(x, -1, z, z < SEA - 5 ? PRISMARINE : SAND); continue; }
            if (z < -104) { s.set(x, 0, z, SMOOTH_SANDSTONE); continue; }
            int h = dune(x, z);
            for (int y = 0; y < h; y++) s.set(x, y, z, SANDSTONE);
            boolean green = h > 1 ? r.nextInt(5) < 2 : d > 13 && Math.sin(x * 0.3) + Math.sin(z * 0.27) > -0.4;
            s.set(x, h, z, d < 12 ? SMOOTH_SANDSTONE : green ? GRASS_BLOCK : SMOOTH_SANDSTONE);
            if (d > 12 && green && r.nextInt(4) == 0) s.set(x, h + 1, z, r.nextInt(3) == 0 ? FERN : SHORT_GRASS);
            else if (h > 2 && !green && r.nextInt(16) == 0) s.set(x, h + 1, z, DEAD_BUSH);
        }
    }

    private void road() {
        for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
            double d = d(x, z);
            if (d > WALL) continue;
            int i = at(x, z);
            for (int h = 1; h < 9; h++) if (!s.block(x, h, z).isEmpty()) s.set(x, h, z, AIR);
            s.set(x, -1, z, GRAY_CONCRETE);
            if (d <= ROAD + 0.6) { s.set(x, 0, z, BLUE_ICE); continue; }
            s.set(x, 0, z, GRAY_CONCRETE);
            boolean curve = Math.abs(bend(i)) > 0.16;
            s.set(x, 1, z, curve ? i / 3 % 2 == 0 ? RED_CONCRETE : WHITE_CONCRETE : i / 10 % 3 == 0 ? ORANGE_CONCRETE : i / 10 % 3 == 1 ? WHITE_CONCRETE : BLUE_CONCRETE);
            if (d < 6.9) s.set(x, 2, z, i % 3 == 0 ? REDSTONE_LAMP : LIGHT_GRAY_STAINED_GLASS);
        }
        for (int z = STRAIGHT - 5; z <= STRAIGHT + 5; z++) { s.set(0, 0, z, WHITE_CONCRETE); }
        gantry(2, 8, k -> k % 2 == 0 ? BLACK_CONCRETE : REDSTONE_LAMP);
    }

    /** The two famous bends where the road leans: outside the road the bank climbs on, orange and white, full of people. */
    private void banks() {
        int[][] parts = {{by(14, -64), by(3, -43)}, {by(-76, -31), by(-71, -84)}};
        for (int[] part : parts) for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
            double d = d(x, z);
            int i = at(x, z);
            if (d <= WALL || d > 15 || i < part[0] || i > part[1]) continue;
            boolean outside = side(x, z) > 0 != bend(i) > 0;
            if (!outside || part == parts[0] && d > 10.5) continue;
            int h = (int) Math.round((d - 6.8) * 0.9);
            s.box(x, 0, z, x, h - 1, z, GRAY_CONCRETE);
            s.set(x, h, z, i / 6 % 2 == 0 ? ORANGE_CONCRETE : WHITE_CONCRETE);
            if (d > 10.5 && h % 2 == 0 && r.nextInt(3) < 2) { s.set(x, h + 1, z, CROWD[r.nextInt(CROWD.length)]); s.set(x, h + 2, z, HEADS[r.nextInt(HEADS.length)]); }
            else if (h > 0 && s.block(x, h + 1, z).getType() != REDSTONE_LAMP && i % 7 == 0 && d > 14) s.set(x, h + 1, z, REDSTONE_LAMP);
        }
    }

    // ── What stands beside it ─────────────────────────────────────────────────

    /** The pit building: a garage in the colour of every team, glass rooms above it and a terrace on the roof. */
    private void pits() {
        Material[] teams = {RED_CONCRETE, ORANGE_CONCRETE, YELLOW_CONCRETE, LIME_CONCRETE, CYAN_CONCRETE, BLUE_CONCRETE, PURPLE_CONCRETE, PINK_CONCRETE};
        int a = -56, b = -4, front = -74;
        for (int x = a; x <= b; x++) for (int z = front; z <= front + 9; z++) {
            boolean edge = x == a || x == b || z == front || z == front + 9;
            s.set(x, 0, z, SMOOTH_STONE);
            s.set(x, 5, z, WHITE_CONCRETE);
            s.set(x, 9, z, z == front || z == front + 9 || x == a || x == b ? WHITE_CONCRETE : LIGHT_GRAY_CONCRETE);
            if (edge) { s.box(x, 1, z, x, 4, z, WHITE_CONCRETE); s.box(x, 6, z, x, 8, z, x % 6 == 0 ? WHITE_CONCRETE : LIGHT_BLUE_STAINED_GLASS); s.set(x, 10, z, GLASS); }
        }
        for (int t = 0; t < 8; t++) {
            int x = a + 2 + t * 7 - (t > 5 ? t - 5 : 0);
            s.box(x, 1, front, x + 3, 3, front, AIR);
            s.box(x - 1, 4, front, x + 4, 4, front, teams[t]);
            s.box(x, 1, front + 7, x + 3, 3, front + 7, teams[t]);
            s.set(x, 3, front + 4, REDSTONE_LAMP); s.set(x + 3, 3, front + 4, REDSTONE_LAMP);
            for (int y = 1; y < 3; y++) s.set(x + 1, y, front + 6, BLACK_CONCRETE);                       // tyres
            s.set(x + 2, 10, front + 5, CROWD[r.nextInt(CROWD.length)]); s.set(x + 2, 11, front + 5, HEADS[t % HEADS.length]);
        }
        // the tower of the race control at the end, with the screen on it
        s.box(4, 1, -75, 11, 12, -73, WHITE_CONCRETE); s.box(4, 9, -75, 11, 11, -75, BLACK_STAINED_GLASS); s.box(4, 13, -75, 11, 13, -73, ORANGE_CONCRETE);
    }

    private void bridge() {
        int i = by(44, -84);
        for (int z = -95; z <= -73; z++) for (int x = 42; x <= 46; x++) {
            s.set(x, 8, z, x == 42 || x == 46 ? ORANGE_CONCRETE : SMOOTH_STONE);
            s.set(x, 7, z, x == 42 || x == 46 ? ORANGE_CONCRETE : AIR);
            if (x == 42 || x == 46) { s.set(x, 9, z, z % 4 == 0 ? REDSTONE_LAMP : ORANGE_STAINED_GLASS); s.set(x, 10, z, ORANGE_STAINED_GLASS); s.set(x, 12, z, WHITE_CONCRETE); }
            else s.set(x, 12, z, z % 2 == 0 ? ORANGE_CONCRETE : WHITE_CONCRETE);
            if ((z == -95 || z == -73) && (x == 42 || x == 46)) s.box(x, 1, z, x, 12, z, WHITE_CONCRETE);
            if (x == 44 && z % 3 == 0) { s.set(x, 9, z, CROWD[r.nextInt(CROWD.length)]); s.set(x, 10, z, HEADS[r.nextInt(HEADS.length)]); }
        }
        sign(line[i][0] - 2.7, 8.5, -84, -1, 0, 5, "ZANDVOORT");
    }

    /** Zandvoort itself: the water tower, white flats at the boulevard and little houses with red roofs. */
    private void village() {
        int tx = -98, tz = 8;
        for (int h = 1; h <= 30; h++) s.hoop(tx, h, tz, h < 22 ? 3.2 : 5.3, 1.3, h == 22 || h == 30 ? WHITE_CONCRETE : h > 23 && h < 29 ? h % 2 == 0 ? LIGHT_BLUE_STAINED_GLASS : WHITE_CONCRETE : BRICKS);
        s.disc(tx, 22, tz, 5.3, WHITE_CONCRETE); s.disc(tx, 31, tz, 5.3, GRAY_CONCRETE); s.disc(tx, 32, tz, 3.4, GRAY_CONCRETE); s.box(tx, 33, tz, tx, 38, tz, IRON_BLOCK); s.set(tx, 39, tz, REDSTONE_LAMP);
        for (int i = 0; i < 12; i++) s.set(tx + (int) Math.round(Math.cos(i * Math.PI / 6) * 5), 23, tz + (int) Math.round(Math.sin(i * Math.PI / 6) * 5), REDSTONE_LAMP);
        for (int k = 0; k < 3; k++) {                                                // flats
            int x = -106 + k * 15, z = 80, high = 17 + k * 4 % 9;
            for (int h = 1; h <= high; h++) for (int a = 0; a < 11; a++) for (int b = 0; b < 8; b++) {
                if (a > 0 && a < 10 && b > 0 && b < 7 && h < high) continue;
                s.set(x + a, h, z + b, h % 3 == 0 || h == high ? WHITE_CONCRETE : a % 5 == 0 ? LIGHT_GRAY_CONCRETE : r.nextInt(3) == 0 ? REDSTONE_LAMP : LIGHT_BLUE_STAINED_GLASS);
            }
        }
        for (int k = 0; k < 14; k++) house(-106 + k % 5 * 12 + (k / 5) * 3, 52 - k / 5 * 11 + (k % 2), k);
    }

    private void house(int x, int z, int k) {
        if (Math.hypot(x + 3 + 66, z + 3 - 38) < 15 || x > -44) return;
        Material wall = new Material[]{BRICKS, WHITE_CONCRETE, SMOOTH_QUARTZ, MUD_BRICKS}[k % 4], roof = k % 3 == 0 ? NETHER_BRICKS : RED_NETHER_BRICKS;
        for (int h = 1; h <= 4; h++) for (int a = 0; a < 7; a++) for (int b = 0; b < 7; b++) if (a == 0 || a == 6 || b == 0 || b == 6)
            s.set(x + a, h, z + b, h == 2 && (a == 2 || a == 4 || b == 2 || b == 4) ? k % 2 == 0 ? REDSTONE_LAMP : YELLOW_STAINED_GLASS : wall);
        for (int h = 0; h < 4; h++) s.box(x - 1 + h, 5 + h, z - 1, x + 7 - h, 5 + h, z + 7, roof);
        s.set(x + 3, 1, z, SPRUCE_PLANKS);
    }

    private void mill(int x, int z) {
        for (int h = 1; h <= 17; h++) { double w = 6 - h * 0.19; s.hoop(x, h, z, w, 1.5, h < 6 ? BRICKS : h % 6 == 0 ? WHITE_CONCRETE : DARK_OAK_PLANKS); }
        s.hoop(x, 6, z, 8, 2.2, SPRUCE_PLANKS);
        for (int h = 0; h < 5; h++) s.disc(x, 18 + h, z, 3.4 - h * 0.6, GREEN_CONCRETE);
        s.box(x, 18, z - 5, x, 18, z - 2, DARK_OAK_LOG);
        for (int arm = 0; arm < 4; arm++) for (int k = 1; k <= 14; k++) {
            double a = Math.PI / 4 + arm * Math.PI / 2;
            int px = x + (int) Math.round(Math.cos(a) * k), ph = 18 + (int) Math.round(Math.sin(a) * k);
            s.set(px, ph, z - 6, DARK_OAK_LOG);
            if (k > 3) for (int w = 1; w <= 2; w++) s.set(px + (int) Math.round(-Math.sin(a) * w), ph + (int) Math.round(Math.cos(a) * w), z - 6, k % 3 == 0 ? OAK_PLANKS : WHITE_WOOL);
        }
        for (int h = 3; h < 17; h += 5) s.set(x, h, z - 5 + h / 8, REDSTONE_LAMP);
    }

    private void tulips() {
        Material[] bulbs = {RED_TULIP, ORANGE_TULIP, PINK_TULIP, WHITE_TULIP}, soil = {RED_WOOL, ORANGE_WOOL, PINK_WOOL, WHITE_WOOL, YELLOW_WOOL, PURPLE_WOOL};
        for (int x = -56; x <= -28; x++) for (int z = -2; z <= 84; z++) {
            if (d(x, z) < 13 || Math.hypot(x + 66, z - 38) < 15 || z > 74 && x < -58) continue;
            int row = Math.floorDiv(z, 3);
            if (Math.floorMod(z, 3) == 2) { s.set(x, 0, z, GRASS_BLOCK); s.set(x, 1, z, AIR); continue; }
            s.set(x, 0, z, GRASS_BLOCK);
            if (row % 3 == 0) s.set(x, 1, z, bulbs[Math.floorMod(row / 3, 4)]); else { s.set(x, 0, z, soil[Math.floorMod(row, 6)]); s.set(x, 1, z, AIR); }
        }
    }

    /** Parasols, striped huts and boats where the sand meets the sea. */
    private void beach() {
        for (int x = x1 + 4; x < x2 - 3; x += 9) {
            Material m = new Material[]{RED_WOOL, YELLOW_WOOL, LIGHT_BLUE_WOOL, ORANGE_WOOL}[Math.floorMod(x / 9, 4)];
            s.box(x, 1, SEA + 2, x, 3, SEA + 2, OAK_FENCE);
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) s.set(x + a, 4, SEA + 2 + b, (a + b & 1) == 0 ? m : WHITE_WOOL);
        }
        for (int k = 0; k < 5; k++) {
            int x = -96 + k * 44, z = -117;
            for (int a = -4; a <= 4; a++) for (int b = -1; b <= 1; b++) if (Math.abs(a) + Math.abs(b) < 5) { s.set(x + a, 1, z + b, k % 2 == 0 ? WHITE_CONCRETE : RED_CONCRETE); s.set(x + a, 0, z + b, BROWN_CONCRETE); }
            s.box(x, 2, z, x, 10, z, SPRUCE_LOG);
            for (int h = 3; h <= 9; h++) s.box(x + 1, h, z, x + 1 + (9 - h) / 2, h, z, k % 2 == 0 ? ORANGE_WOOL : WHITE_WOOL);
            s.set(x, 11, z, REDSTONE_LAMP);
        }
        // the lighthouse on a pier
        for (int h = 0; h <= 24; h++) s.disc(104, h, -114, 3.2 - h * 0.05, h / 4 % 2 == 0 ? RED_CONCRETE : WHITE_CONCRETE);
        s.hoop(104, 25, -114, 3, 1.3, IRON_BLOCK); s.box(103, 25, -115, 105, 27, -113, REDSTONE_LAMP); s.disc(104, 28, -114, 2.3, RED_CONCRETE);
    }

    /** Tall lamps along the whole road; they burn when the race is at night. */
    private void posts() {
        for (int i = 8; i < line.length; i += 15) for (int side = -1; side <= 1; side += 2) {
            double[] w = way(i);
            int x = (int) Math.round(line[i][0] - w[1] * side * 9.3), z = (int) Math.round(line[i][1] + w[0] * side * 9.3);
            if (d(x, z) < WALL + 0.9) continue;
            int from = 1;
            while (from < 11 && !s.block(x, from, z).isEmpty()) from++;
            if (from > 5) continue;
            s.box(x, from, z, x, from + 7, z, LIGHT_GRAY_CONCRETE);
            int ix = (int) Math.round(line[i][0] - w[1] * side * 7.2), iz = (int) Math.round(line[i][1] + w[0] * side * 7.2);
            s.box(Math.min(x, ix), from + 8, Math.min(z, iz), Math.max(x, ix), from + 8, Math.max(z, iz), REDSTONE_LAMP);
        }
    }

    public void setUp(Circuit c) {
        setUp(c, 3, STRAIGHT, new double[]{0.14, 0.27, 0.41, 0.55, 0.68, 0.82}, new double[]{0.055, 0.345, 0.725}, new double[]{0.19, 0.46, 0.62, 0.95});
        bendSign(by(89, -73), "TARZANBOCHT");
        bendSign(by(-3, -53), "HUGENHOLTZ");
        bendSign(by(76, 69), "SCHEIVLAK");
        bendSign(by(-9, 71), "MASTERSBOCHT");
        bendSign(by(43, 56), "BOCHT 10");
        bendSign(by(-19, -43), "HANS ERNST");
        bendSign(by(-91, -53), "ARIE LUYENDIJK");
        c.setSigns(java.util.List.copyOf(signs()));
        c.setScreen(spot(8, 19, -72, -0.8, -0.6));
        c.setPodium(spot(-28, 10, -71, 0, -1));
        c.setIndoor(false);
    }
}
