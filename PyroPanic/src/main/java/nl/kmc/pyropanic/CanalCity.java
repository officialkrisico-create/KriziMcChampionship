package nl.kmc.pyropanic;

import nl.kmc.game.api.ArenaSketch;
import nl.kmc.game.api.Scenery;
import org.bukkit.Location;
import org.bukkit.Material;

import java.util.Random;

import static org.bukkit.Material.*;

/**
 * The arena of Pyro Panic: New Year's Eve in an old Dutch city. The roof floats above a warehouse full of fireworks; round it lie
 * a canal with boats and bridges, two rows of canal houses with snow on their gables, a church with its clock at midnight, a windmill,
 * a Christmas tree and a square with an oliebollen stall. Nothing but the four launchers comes within reach of the roof: who falls, falls.
 */
final class CanalCity {

    private static final int G = -24, OUT = 64;          // the street, and how far the city goes on
    private static final Material[] BRICK = {BRICKS, RED_TERRACOTTA, BROWN_TERRACOTTA, GRAY_TERRACOTTA, WHITE_TERRACOTTA, ORANGE_TERRACOTTA, CYAN_TERRACOTTA, YELLOW_TERRACOTTA, GREEN_TERRACOTTA};

    private final ArenaSketch s;
    private final int half;
    private final Random r = new Random(3112);

    /** {@code half}: tiles of the roof on each side of the middle. */
    CanalCity(Location middle, int half) { s = new ArenaSketch(middle); this.half = half; }

    void build() {
        s.clear(OUT, -30, 46);
        streets();
        warehouse();
        for (int t = 0; t < 4; t++) { row(s.turn(t), 38, 10, 13, 5); row(s.turn(t), 52, 10, 23, 6); launcher(s.turn(t)); quay(s.turn(t)); }
        church(s);
        windmill(s.turn(1));
        tree(s.turn(2));
        market(s.turn(3));
        for (int x = -half; x <= half; x += 3) for (int z = -half; z <= half; z += 3) s.set(x, 4, z, LIGHT);   // you must see the tiles, also at night
    }

    private void streets() {
        for (int x = -OUT; x <= OUT; x++) for (int z = -OUT; z <= OUT; z++) {
            int m = Math.max(Math.abs(x), Math.abs(z));
            s.set(x, G - 1, z, STONE);
            if (m >= 23 && m <= 32) { s.set(x, G - 1, z, m == 23 || m == 32 ? STONE_BRICKS : (x * 7 + z * 3) % 41 == 0 ? SEA_LANTERN : PRISMARINE_BRICKS); s.set(x, G, z, m == 23 || m == 32 ? STONE_BRICKS : WATER); continue; }
            s.set(x, G, z, r.nextInt(5) < 2 ? SNOW_BLOCK : r.nextInt(4) == 0 ? BRICKS : MUD_BRICKS);
        }
    }

    // ── The warehouse and its roof ────────────────────────────────────────────

    /** Its walls end six blocks below the tiles, so whoever falls is out before landing; the attic is open and full of rockets. */
    private void warehouse() {
        int top = -6;
        for (int h = G + 1; h <= top; h++) for (int i = -half; i <= half; i++) for (int t = 0; t < 4; t++) {
            var q = s.turn(t);
            int floor = Math.floorMod(h - top, 7), col = Math.floorMod(i + half, 6);
            boolean window = floor >= 2 && floor <= 5 && col >= 2 && col <= 4, frame = floor >= 1 && col >= 1 && col <= 5 && !window;
            q.set(i, h, half, h == top ? POLISHED_DEEPSLATE : floor == 0 ? SMOOTH_STONE : window ? col == 3 || floor == 4 ? WHITE_CONCRETE : OCHRE_FROGLIGHT : frame ? RED_NETHER_BRICKS : BRICKS);
            if (window && col != 3 && floor != 4) { q.set(i, h, half - 1, OCHRE_FROGLIGHT); q.set(i, h, half, YELLOW_STAINED_GLASS); }
        }
        s.box(-half + 1, top - 4, -half + 1, half - 1, top - 4, half - 1, SPRUCE_PLANKS);
        for (int t = 0; t < 4; t++) {                                        // KMC on every side, in lights
            var q = s.turn(t);
            q.box(-15, -13, half + 1, 1, -7, half + 1, BLACK_CONCRETE);
            String[][] kmc = {{"#..#", "#.#.", "##..", "#.#.", "#..#"}, {"#...#", "##.##", "#.#.#", "#...#", "#...#"}, {".###", "#...", "#...", "#...", ".###"}};
            int left = 14;
            for (String[] l : kmc) {
                for (int row = 0; row < 5; row++) for (int c = 0; c < l[row].length(); c++) if (l[row].charAt(c) == '#') q.set(-(left - c), -8 - row, half + 1, OCHRE_FROGLIGHT);
                left -= l[0].length() + 1;
            }
            for (int i = 0; i < 9; i++) {                                    // rockets as big as a tree, standing in the attic
                int x = -12 + i * 3, high = 3;
                Material m = new Material[]{RED_CONCRETE, BLUE_CONCRETE, LIME_CONCRETE, YELLOW_CONCRETE, MAGENTA_CONCRETE}[(i + t) % 5];
                q.box(x, top - 3, half - 3, x, top - 4 + high, half - 3, m);
                q.set(x, top - 3, half - 3, WHITE_CONCRETE);
            }
        }
    }

    /** The shells of the game come from one block above this pipe; the top is a single block, too far to jump to. */
    private void launcher(ArenaSketch q) {
        int z = half + 6;
        q.box(-2, G + 1, z - 2, 2, G + 6, z + 2, POLISHED_BLACKSTONE);
        q.box(-1, G + 7, z - 1, 1, -8, z + 1, POLISHED_BLACKSTONE_BRICKS);
        for (int h = G + 9; h < -8; h += 4) for (int x = -1; x <= 1; x++) for (int d = -1; d <= 1; d++) if (x != 0 || d != 0) q.set(x, h, z + d, x == 0 || d == 0 ? SHROOMLIGHT : GOLD_BLOCK);
        q.box(0, -7, z, 0, -1, z, GRAY_CONCRETE);
        q.set(0, 0, z, REDSTONE_BLOCK);
    }

    // ── The city ──────────────────────────────────────────────────────────────

    private void row(ArenaSketch q, int z, int depth, int high, int more) {
        for (int x = -37; x < 36; ) {
            int wide = Math.min(37 - x, 7 + 2 * r.nextInt(2));
            if (wide < 7) break;
            house(q, x, z, wide, depth, high + r.nextInt(more + 1), BRICK[r.nextInt(BRICK.length)], r.nextInt(3));
            x += wide;
        }
    }

    /** A canal house: tall windows with white frames, a door, a hoist, and a stepped, a pointed or a bell gable. */
    private void house(ArenaSketch q, int x, int z, int wide, int deep, int high, Material wall, int gable) {
        int base = G + 1, e = wide - 1, eaves = base + high;
        for (int h = base; h <= eaves; h++) for (int i = 0; i < wide; i++) {
            q.set(x + i, h, z, wall);
            q.set(x + i, h, z + deep - 1, wall);
        }
        q.box(x, base, z, x, eaves, z + deep - 1, wall);
        q.box(x + e, base, z, x + e, eaves, z + deep - 1, wall);
        boolean snow = r.nextInt(3) > 0;
        for (int i = 0; i <= wide / 2; i++) {                                // the roof, with its ridge away from you
            int h = eaves + 1 + i;
            for (int side : new int[]{x + i, x + e - i}) q.box(side, h - 1, z + 1, side, h, z + deep - 1, snow ? SNOW_BLOCK : (i & 1) == 0 ? DEEPSLATE_TILES : POLISHED_DEEPSLATE);
            if (i > 0) q.box(x + i, h - 1, z + deep - 1, x + e - i, h - 1, z + deep - 1, wall);
            int extra = gable == 0 ? 1 : gable == 1 ? 0 : i == 1 ? 2 : i > 1 ? 1 : 0;
            q.box(x + i, eaves, z, x + e - i, h + extra, z, wall);
            for (int side : new int[]{x + i, x + e - i}) q.set(side, h + extra, z, QUARTZ_BLOCK);
        }
        q.set(x + wide / 2, eaves + 2 + wide / 2, z, QUARTZ_BLOCK);
        q.set(x + wide / 2, eaves + 1, z - 1, STRIPPED_SPRUCE_LOG);          // the hoist beam
        q.set(x + wide / 2, eaves, z, OCHRE_FROGLIGHT);
        if (z > 45 && (x + 37) % 2 == 0) {                                   // a balcony; a resident comes to stand on every structure void
            q.box(x + 1, eaves - 4, z - 2, x + e - 1, eaves - 4, z - 1, SPRUCE_PLANKS);
            q.box(x + 1, eaves - 3, z - 2, x + e - 1, eaves - 3, z - 2, SPRUCE_FENCE);
            q.set(x + 2, eaves - 3, z - 1, STRUCTURE_VOID);
            q.set(x + e - 2, eaves - 3, z - 1, STRUCTURE_VOID);
        }
        for (int h = base + 4; h + 1 < eaves; h += 4) for (int i = 1; i < e; i += 2) {
            boolean lit = r.nextInt(5) < 3;
            q.box(x + i, h, z, x + i, h + 1, z, lit ? r.nextInt(6) == 0 ? PEARLESCENT_FROGLIGHT : OCHRE_FROGLIGHT : BLACK_STAINED_GLASS);
            q.set(x + i, h - 1, z, WHITE_CONCRETE);
            if (h + 2 < eaves) q.set(x + i, h + 2, z, WHITE_CONCRETE);
        }
        int door = x + 1 + 2 * r.nextInt(wide / 2);
        q.box(door, base, z, door, base + 1, z, new Material[]{GREEN_CONCRETE, BLUE_CONCRETE, RED_CONCRETE, BLACK_CONCRETE}[r.nextInt(4)]);
        for (int i = 1; i < e; i++) if (x + i != door) { q.set(x + i, base + 1, z, r.nextInt(3) == 0 ? BLACK_STAINED_GLASS : OCHRE_FROGLIGHT); }
        q.box(x, base + 2, z, x + e, base + 2, z, WHITE_CONCRETE);
    }

    /** Lamps, bare trees with lights, two bridges and three boats along one side of the canal. */
    private void quay(ArenaSketch q) {
        for (int x : new int[]{-14, 14}) for (int k = -2; k <= 2; k++) for (int z = 22; z <= 33; z++) {
            int h = G + 1 + (z < 24 || z > 31 ? 0 : z < 26 || z > 29 ? 1 : 2);
            q.set(x + k, h, z, Math.abs(k) == 2 ? BRICKS : SNOW_BLOCK);
            if (Math.abs(k) == 2) q.set(x + k, h + 1, z, z % 4 == 0 ? OCHRE_FROGLIGHT : BRICK_WALL);
        }
        for (int x : new int[]{-22, -5, 6, 23}) { q.box(x, G + 1, 34, x, G + 3, 34, POLISHED_BLACKSTONE_WALL); q.set(x, G + 4, 34, OCHRE_FROGLIGHT); }
        for (int x : new int[]{-29, 0, 29}) {
            Material hull = new Material[]{RED_CONCRETE, GREEN_CONCRETE, BLUE_CONCRETE}[r.nextInt(3)];
            for (int k = -4; k <= 4; k++) for (int w = -1; w <= 1; w++) if (Math.abs(k) < 4 || w == 0) q.set(x + k, G + 1, 28 + w, Math.abs(k) == 4 || w != 0 ? hull : SPRUCE_PLANKS);
            q.box(x - 2, G + 2, 27, x + 1, G + 2, 29, OCHRE_FROGLIGHT);
            q.box(x - 2, G + 3, 27, x + 1, G + 3, 29, SNOW_BLOCK);
        }
        for (int x = -11; x <= 11; x++) {                                   // a string of lights over the water
            int h = G + 7 + x * x / 40;
            q.set(x, h, 28, new Material[]{RED_STAINED_GLASS, OCHRE_FROGLIGHT, LIME_STAINED_GLASS, PEARLESCENT_FROGLIGHT}[Math.floorMod(x, 4)]);
        }
    }

    /** A brick tower with a stone top, a green spire and a clock that says almost twelve. */
    private void church(ArenaSketch q) {
        int c = 50;
        q.box(c - 6, G + 1, c + 6, c + 6, G + 20, c + 13, BRICKS);
        for (int i = 0; i <= 6; i++) q.box(c - 6 + i, G + 21 + i, c + 5, c + 6 - i, G + 21 + i, c + 13, i % 2 == 0 ? DEEPSLATE_TILES : SNOW_BLOCK);
        q.box(c - 5, G + 1, c - 5, c + 5, 12, c + 5, BRICKS);
        for (int h : new int[]{G + 10, G + 20, 12}) q.box(c - 6, h, c - 6, c + 6, h, c + 6, SMOOTH_SANDSTONE);
        for (int t = 0; t < 4; t++) for (int h = G + 3; h < -1; h++) if (h != G + 10 && h != G + 20 && Math.floorMod(h - G, 10) > 2 && Math.floorMod(h - G, 10) < 8) for (int k = -3; k <= 3; k += 3)
            around(q, c, t, k, h, 5, OCHRE_FROGLIGHT);
        for (int t = 0; t < 4; t++) for (int a = -5; a <= 5; a++) for (int b = -5; b <= 5; b++) {        // the clock
            double d = Math.hypot(a, b);
            if (d > 5.3) continue;
            boolean hand = a == 0 && b >= 0 && b < 4 || a == 1 && b > 1 && b < 5;
            around(q, c, t, a, 5 + b, 6, hand ? BLACK_CONCRETE : d > 4.4 ? GOLD_BLOCK : SEA_LANTERN);
        }
        for (int h = 13; h <= 20; h++) for (int t = 0; t < 4; t++) for (int k = -4; k <= 4; k++) if (Math.abs(k) > 2 || h > 19) around(q, c, t, k, h, 4, SMOOTH_SANDSTONE);
        q.box(c - 1, 16, c - 1, c + 1, 18, c + 1, GOLD_BLOCK);                 // the bell
        q.box(c - 5, 21, c - 5, c + 5, 21, c + 5, SMOOTH_SANDSTONE);
        for (int h = 22; h <= 39; h++) { double w = 4.6 * Math.pow(1 - (h - 22) / 18.0, 0.8); q.box((int) Math.round(c - w), h, (int) Math.round(c - w), (int) Math.round(c + w), h, (int) Math.round(c + w), h % 6 == 0 ? OXIDIZED_CUT_COPPER : OXIDIZED_COPPER); }
        q.box(c, 40, c, c, 41, c, GOLD_BLOCK);
    }

    /** One of the four faces of something square with its middle at (c, c). */
    private static void around(ArenaSketch q, int c, int t, int k, int h, int far, Material m) {
        switch (t) { case 0 -> q.set(c + k, h, c - far, m); case 1 -> q.set(c - far, h, c - k, m); case 2 -> q.set(c - k, h, c + far, m); default -> q.set(c + far, h, c + k, m); }
    }

    private void windmill(ArenaSketch q) {
        int c = 50;
        for (int h = G + 1; h <= G + 28; h++) { double w = 6.5 - (h - G) * 0.11; q.disc(c, h, c, w, h < G + 8 ? BRICKS : h == G + 8 ? WHITE_CONCRETE : (h - G) % 5 == 0 ? SPRUCE_PLANKS : DARK_OAK_PLANKS); }
        q.hoop(c, G + 8, c, 9, 3, SPRUCE_PLANKS);
        for (int i = 0; i < 5; i++) q.disc(c, G + 29 + i, c, 4.2 - i * 0.8, i % 2 == 0 ? HAY_BLOCK : SNOW_BLOCK);
        for (int h = G + 11; h < G + 27; h += 4) for (int k = -4; k <= 4; k += 8) { q.set(c + k, h, c - 3, OCHRE_FROGLIGHT); q.set(c - 3, h, c + k, OCHRE_FROGLIGHT); }
        // the sails turn in the plane that looks at the middle
        int hub = G + 28;
        for (int k = 1; k <= 5; k++) q.set(c - k, hub, c - k, DARK_OAK_LOG);
        for (int arm = 0; arm < 4; arm++) {
            double a = Math.PI / 2 * arm + 0.5;
            for (double l = 1; l <= 14; l += 0.4) for (double w = 0; w <= (l < 3 ? 0 : 3); w += 0.5) {
                double u = Math.cos(a) * l - Math.sin(a) * w, v = Math.sin(a) * l + Math.cos(a) * w;
                q.set((int) Math.round(c - 5 + u * 0.707), (int) Math.round(hub + v), (int) Math.round(c - 5 - u * 0.707), w == 0 ? DARK_OAK_LOG : ((int) l + (int) w) % 4 == 0 ? OCHRE_FROGLIGHT : WHITE_WOOL);
            }
        }
    }

    private void tree(ArenaSketch q) {
        int c = 50;
        q.disc(c, G, c, 13, SNOW_BLOCK);
        q.box(c - 1, G + 1, c - 1, c + 1, G + 4, c + 1, SPRUCE_LOG);
        var leaf = (org.bukkit.block.data.type.Leaves) SPRUCE_LEAVES.createBlockData();
        leaf.setPersistent(true);
        for (int h = 0; h < 26; h++) {
            double w = (26 - h) * 0.34 + (4 - h % 5) * 0.55;
            int n = (int) Math.ceil(w);
            for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) {
                double d = Math.hypot(x, z);
                if (d > w || d < w - 2.5) continue;
                boolean light = d > w - 1 && Math.floorMod((int) Math.round(Math.atan2(z, x) * 5) + h * 2, 7) == 0;
                if (light) q.set(c + x, G + 5 + h, c + z, new Material[]{OCHRE_FROGLIGHT, PEARLESCENT_FROGLIGHT, SHROOMLIGHT, SEA_LANTERN}[h % 4]); else q.block(c + x, G + 5 + h, c + z).setBlockData(leaf, false);
            }
        }
        for (int k = -2; k <= 2; k++) { q.set(c + k, G + 32, c, GOLD_BLOCK); q.set(c, G + 32 + k, c, GOLD_BLOCK); q.set(c, G + 32, c + k, GOLD_BLOCK); }
        for (int i = 0; i < 9; i++) {                                        // presents
            double a = i * 0.7;
            int x = c + (int) Math.round(Math.cos(a) * 11), z = c + (int) Math.round(Math.sin(a) * 11);
            Material m = new Material[]{RED_CONCRETE, LIGHT_BLUE_CONCRETE, LIME_CONCRETE, PURPLE_CONCRETE}[i % 4];
            q.box(x - 1, G + 1, z - 1, x + 1, G + 2 + i % 2, z + 1, m);
            q.box(x, G + 1, z - 1, x, G + 3 + i % 2, z + 1, YELLOW_CONCRETE);
        }
    }

    /** Market stalls round a bonfire. */
    private void market(ArenaSketch q) {
        int c = 50;
        q.disc(c, G, c, 13, POLISHED_ANDESITE);
        for (int i = 0; i < 5; i++) q.disc(c, G + 1 + i, c, 2.6 - i * 0.5, i == 0 ? DARK_OAK_LOG : i % 2 == 0 ? SHROOMLIGHT : ORANGE_STAINED_GLASS);
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i;
            int x = c + (int) Math.round(Math.cos(a) * 9), z = c + (int) Math.round(Math.sin(a) * 9);
            Material m = new Material[]{RED_WOOL, GREEN_WOOL, BLUE_WOOL, ORANGE_WOOL}[i % 4];
            q.box(x - 2, G + 1, z - 1, x + 2, G + 1, z + 1, SPRUCE_PLANKS);
            for (int k = -2; k <= 2; k += 4) q.box(x + k, G + 2, z, x + k, G + 3, z, SPRUCE_FENCE);
            q.set(x, G + 3, z, OCHRE_FROGLIGHT);
            for (int k = -2; k <= 2; k++) q.box(x + k, G + 4, z - 1, x + k, G + 4, z + 1, (k & 1) == 0 ? m : WHITE_WOOL);
        }
        for (int[] p : new int[][]{{-12, 0}, {0, -12}, {12, 6}, {6, 12}}) new Scenery(s.world(), p[0] + 40L).lamp(q.block(c + p[0], 0, c + p[1]).getX(), s.y(G + 1), q.block(c + p[0], 0, c + p[1]).getZ(), SPRUCE_FENCE, OCHRE_FROGLIGHT);
    }
}
