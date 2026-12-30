package nl.kmc.hitw.managers;

import nl.kmc.game.api.ArenaSketch;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;

import java.util.Random;

import static org.bukkit.Material.*;

/**
 * The arena of Hole in the Wall: a television studio. The platform stands on a column of light in a pool, with a full grandstand
 * on every side in the colour the game calls that side, lights in the roof, cameras in the corners and a cube of screens above it all.
 * Everything within {@value #FREE} blocks of the middle is empty from the platform up to the lights: that is where the walls ride.
 */
final class WallStudio {

    static final int FREE = 42;
    private static final int POOL = -14, DECK = -10, BACK = 58, ROOF = 37;
    /** South, west, north and east, as in walls.side-names: blue, red, green and yellow. */
    private static final Material[] SIDE = {BLUE_CONCRETE, RED_CONCRETE, LIME_CONCRETE, YELLOW_CONCRETE}, WOOL = {BLUE_WOOL, RED_WOOL, LIME_WOOL, YELLOW_WOOL},
            GLASS = {LIGHT_BLUE_STAINED_GLASS, RED_STAINED_GLASS, LIME_STAINED_GLASS, YELLOW_STAINED_GLASS};
    /** What the cube of screens shows: a wall with a hole in the shape of somebody who only just fits. */
    private static final String[][] POSE = {
            {"......##.....", "......##.....", "#...######..#", "############.", "....####.....", "....####.....", "....####.....", "...##..##....", "..##....##..."},
            {"......##....#", "......##...##", "..########.#.", ".##.####.##..", "##..####.....", "....####.....", "....#####....", "....##..###..", "....##.....##"},
            {".............", ".............", "...##........", "...##........", ".#######.....", ".##.########.", ".##.####..##.", "....##....##.", "...###...###."},
            {"..#...##...#.", "..##..##..##.", "...########..", ".....####....", ".....####....", "....######...", "...##....##..", "...##....##..", "..###....###."}};

    private final ArenaSketch s;
    private final Random r = new Random(77);

    WallStudio(Location middle) { s = new ArenaSketch(middle); }

    void build() {
        s.clear(BACK + 3, POOL - 2, ROOF);
        pool();
        column();
        for (int t = 0; t < 4; t++) { stand(s.turn(t), t); corner(s.turn(t), t); }
        roof();
        for (int x = -18; x <= 18; x += 3) for (int z = -18; z <= 18; z += 3) s.set(x, 4, z, LIGHT);
        for (int x = -BACK + 2; x < BACK; x += 7) for (int z = -BACK + 2; z < BACK; z += 7) {          // light you cannot see, or a studio without windows is dark
            for (int h : new int[]{5, 17}) if (s.block(x, h, z).isEmpty()) s.set(x, h, z, LIGHT);
            if (s.block(x, POOL + 5, z).isEmpty()) s.set(x, POOL + 5, z, LIGHT);
        }
    }

    // ── Under the platform ────────────────────────────────────────────────────

    private void pool() {
        for (int x = -BACK - 2; x <= BACK + 2; x++) for (int z = -BACK - 2; z <= BACK + 2; z++) {
            double d = Math.hypot(x, z);
            if (d > 41) { s.box(x, POOL - 1, z, x, DECK, z, d < 42.5 ? QUARTZ_BLOCK : (x + z) % 2 == 0 ? GRAY_CONCRETE : LIGHT_GRAY_CONCRETE); if (d < 42.5) s.set(x, DECK, z, (int) (Math.atan2(z, x) * 20) % 3 == 0 ? SEA_LANTERN : WHITE_CONCRETE); continue; }
            boolean ring = Math.abs(d % 9 - 4) < 0.6;
            s.set(x, POOL - 1, z, ring ? SEA_LANTERN : (Math.floorDiv(x, 2) + Math.floorDiv(z, 2)) % 2 == 0 ? CYAN_CONCRETE : LIGHT_BLUE_CONCRETE);
            s.set(x, POOL, z, WATER);
        }
        for (int i = 0; i < 14; i++) {                                       // rubber rings for whoever falls
            double a = i * 2.4, d = 14 + (i * 7) % 22;
            s.hoop((int) (Math.cos(a) * d), POOL + 1, (int) (Math.sin(a) * d), 2.3, 1.2, new Material[]{ORANGE_CONCRETE, PINK_CONCRETE, LIME_CONCRETE, YELLOW_CONCRETE}[i % 4]);
        }
    }

    /** Never wider than what is left of the platform at the end of a round, so nobody lands on it. */
    private void column() {
        for (int h = POOL; h < 0; h++) {
            double wide = h > -4 ? 5 + (h + 4) * 0.8 : h < POOL + 3 ? 6.5 - (h - POOL) * 0.7 : 4.4;
            for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) {
                double d = Math.hypot(x, z);
                if (d > wide) continue;
                int part = (int) Math.floor((Math.atan2(z, x) + Math.PI) / (Math.PI / 8) + h * 0.5);
                s.set(x, h, z, d < wide - 1.2 ? SEA_LANTERN : GLASS[Math.floorMod(part, 4)]);
            }
        }
    }

    // ── Round the pool ────────────────────────────────────────────────────────

    /** The grandstand on one side: fourteen rows of people in the colour of that side, and the name of the game in lights. */
    private void stand(ArenaSketch q, int side) {
        for (int row = 0; row < 14; row++) for (int x = -30; x <= 30; x++) {
            int z = 44 + row, h = DECK + 1 + row;
            boolean stairs = Math.abs(x) == 10 || Math.abs(x) == 11 || Math.abs(x) >= 29;
            q.box(x, DECK, z, x, h - 1, z, GRAY_CONCRETE);
            q.set(x, h, z, stairs ? row % 2 == 0 ? SEA_LANTERN : WHITE_CONCRETE : SIDE[side]);
            if (stairs || row % 2 == 1) continue;
            if (r.nextInt(6) == 0) continue;
            q.set(x, h + 1, z, r.nextInt(10) < 6 ? WOOL[side] : new Material[]{WHITE_WOOL, ORANGE_WOOL, PINK_WOOL, LIGHT_BLUE_WOOL, PURPLE_WOOL}[r.nextInt(5)]);
            if (x % 2 == 0) q.set(x, h + 2, z, new Material[]{TERRACOTTA, WHITE_TERRACOTTA, BROWN_TERRACOTTA, YELLOW_TERRACOTTA}[r.nextInt(4)]);
        }
        q.box(-30, DECK + 1, 43, 30, DECK + 2, 43, SIDE[side]);
        for (int x = -28; x <= 28; x += 4) q.set(x, DECK + 2, 43, SEA_LANTERN);
        // the wall behind it
        for (int x = -BACK; x <= BACK; x++) for (int h = DECK; h <= ROOF; h++) {
            boolean lamp = Math.floorMod(x, 12) == 6 && Math.abs(x) > 30;
            q.set(x, h, BACK + 1, lamp ? SEA_LANTERN : BLACK_CONCRETE);
            q.set(x, h, BACK, lamp ? GLASS[side] : Math.floorMod(x, 12) < 2 ? GRAY_CONCRETE : h % 9 == 0 ? SIDE[side] : BLACK_CONCRETE);
        }
        String[][] font = {{"#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"}, {"#####", "..#..", "..#..", "..#..", "..#..", "..#..", "#####"},
                {"#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."}, {"#...#", "#...#", "#...#", "#.#.#", "#.#.#", "##.##", "#...#"}};
        q.box(-26, 9, BACK - 1, 26, 26, BACK - 1, BLACK_CONCRETE);
        for (int x = -26; x <= 26; x++) for (int h : new int[]{9, 26}) q.set(x, h, BACK - 1, x % 2 == 0 ? OCHRE_FROGLIGHT : SIDE[side]);
        for (int h = 9; h <= 26; h++) for (int x : new int[]{-26, 26}) q.set(x, h, BACK - 1, h % 2 == 0 ? OCHRE_FROGLIGHT : SIDE[side]);
        for (int l = 0; l < 4; l++) for (int row = 0; row < 7; row++) for (int c = 0; c < 5; c++) if (font[l][row].charAt(c) == '#') {
            int x = 22 - l * 12 - c * 2, h = 24 - row * 2;                   // you read it from the platform: left is +x
            q.box(x, h, BACK - 1, x - 1, h - 1, BACK - 1, SEA_LANTERN);
            q.box(x, h, BACK - 2, x - 1, h - 1, BACK - 2, GLASS[side]);
        }
    }

    /** Between two stands: a camera on a crane, loudspeakers, and a screen in the two colours that meet here. */
    private void corner(ArenaSketch q, int side) {
        int next = (side + 3) & 3;                                            // the side at +x
        for (int i = 0; i < 14; i++) for (int h = -4; h <= 20; h++) {
            int x = BACK - 14 + i, z = BACK - i;
            boolean edge = h == -4 || h == 20 || i == 0 || i == 13;
            boolean wave = Math.abs(h - 8 - Math.sin(i * 0.7 + side) * 6) < 1.6 + i % 3;
            q.box(x, h, z, x, h, z + 1, edge ? LIGHT_GRAY_CONCRETE : wave ? WHITE_STAINED_GLASS : i < 7 ? GLASS[side] : GLASS[next]);
            if (!edge) q.set(x + 1, h, z + 1, SEA_LANTERN);
        }
        q.box(37, DECK + 1, 37, 39, DECK + 5, 39, BLACK_CONCRETE);          // the camera: well below the platform
        for (int k = 0; k < 6; k++) q.set(38 - k, DECK + 5 + k / 3, 38 - k, IRON_BLOCK);
        q.box(30, DECK + 6, 30, 34, DECK + 8, 34, GRAY_CONCRETE);
        q.box(29, DECK + 7, 29, 29, DECK + 7, 29, LIGHT_BLUE_STAINED_GLASS);
        q.set(34, DECK + 9, 34, REDSTONE_BLOCK);
        for (int k = 0; k < 5; k++) for (int x = 0; x < 3; x++) {          // loudspeakers
            q.box(48 + x, DECK + 1 + k * 3, 42, 48 + x, DECK + 3 + k * 3, 43, BLACK_CONCRETE);
            q.box(42, DECK + 1 + k * 3, 48 + x, 43, DECK + 3 + k * 3, 48 + x, BLACK_CONCRETE);
        }
        for (int k = 0; k < 5; k++) { q.set(49, DECK + 2 + k * 3, 42, LIGHT_GRAY_CONCRETE); q.set(42, DECK + 2 + k * 3, 49, LIGHT_GRAY_CONCRETE); }
    }

    // ── Above ─────────────────────────────────────────────────────────────────

    private void roof() {
        for (int x = -BACK; x <= BACK; x++) for (int z = -BACK; z <= BACK; z++)
            s.set(x, ROOF, z, Math.floorMod(x, 10) == 0 && Math.floorMod(z, 10) == 0 ? SEA_LANTERN : BLACK_CONCRETE);
        for (double rad : new double[]{18, 36}) for (int k = 0; k < 480; k++) {
            double a = Math.PI * 2 * k / 480;
            int x = (int) Math.round(Math.cos(a) * rad), z = (int) Math.round(Math.sin(a) * rad);
            s.set(x, 29, z, LIGHT_GRAY_CONCRETE);
            s.set(x, 31, z, LIGHT_GRAY_CONCRETE);
            if (k % 12 < 3) s.set(x, 30, z, IRON_BLOCK);
            if (k % 20 < 4) { s.set(x, 28, z, BLACK_CONCRETE); s.set(x, 27, z, k / 20 % 2 == 0 ? OCHRE_FROGLIGHT : PEARLESCENT_FROGLIGHT); }
        }
        for (int t = 0; t < 4; t++) {
            var q = s.turn(t);
            for (int z = 7; z < BACK; z++) { q.set(0, 29, z, LIGHT_GRAY_CONCRETE); q.set(0, 31, z, LIGHT_GRAY_CONCRETE); if (z % 3 == 0) q.set(0, 30, z, IRON_BLOCK); }
            // one face of the cube of screens
            q.box(-7, 20, 7, 7, 32, 7, BLACK_CONCRETE);
            for (int x = -6; x <= 6; x++) for (int row = 0; row < 11; row++) {
                String line = row > 0 && row < 10 ? POSE[t][row - 1] : ".............";
                boolean hole = line.charAt(x + 6) == '#';
                q.set(x, 31 - row, 7, hole ? BLACK_CONCRETE : GLASS[(t + 2) & 3]);
                q.set(x, 31 - row, 6, hole ? BLACK_CONCRETE : SEA_LANTERN);
            }
            q.box(-7, 33, 7, 7, 33, 7, SIDE[t]);
            q.box(-7, 19, 7, 7, 19, 7, SIDE[t]);
        }
        s.box(-6, 19, -6, 6, 19, 6, BLACK_CONCRETE);
        s.box(-6, 33, -6, 6, 33, 6, BLACK_CONCRETE);
        s.box(-1, 34, -1, 1, ROOF - 1, 1, IRON_BLOCK);
    }
}
