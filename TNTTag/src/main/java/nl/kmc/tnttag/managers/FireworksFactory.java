package nl.kmc.tnttag.managers;

import nl.kmc.game.api.ArenaSketch;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;

import java.util.List;

/**
 * The factory of TNT Tag, for 32 players: a brick hall of 59 by 59 blocks where fireworks are made. In the middle a rocket
 * stands ready on its pad; around it conveyor belts, launching tubes and crates to run around, over and on, and along the
 * walls a walkway with eight ways up and open sides to jump off, so a chase never ends in a dead end. Bursts of fireworks
 * hang still in the sky above the open roof.
 */
public final class FireworksFactory {

    /** Half the size of the floor. */
    public static final int HALF = 29;
    /** The border reaches just past the corners, so the whole hall is in play when a game starts. */
    public static final int BORDER = 44;
    private static final int WALL = 13, WALK = 5, CITY = 62;

    private final ArenaSketch s;

    public FireworksFactory(Location middle) { s = new ArenaSketch(middle); }

    /** Colours of the four corners. */
    private static final Material[][] COLOURS = {
            {Material.RED_CONCRETE, Material.RED_STAINED_GLASS, Material.ORANGE_STAINED_GLASS},
            {Material.BLUE_CONCRETE, Material.LIGHT_BLUE_STAINED_GLASS, Material.WHITE_STAINED_GLASS},
            {Material.LIME_CONCRETE, Material.LIME_STAINED_GLASS, Material.YELLOW_STAINED_GLASS},
            {Material.MAGENTA_CONCRETE, Material.MAGENTA_STAINED_GLASS, Material.PINK_STAINED_GLASS}};

    public Location build() {
        s.clear(CITY, -2, 52);
        floor();
        for (int t = 0; t < 4; t++) side(s.turn(t), COLOURS[t]);
        rocket();
        for (int t = 0; t < 4; t++) city(s.turn(t), COLOURS[t], t);
        clockArms();
        return s.stand(0, 2, 5);
    }

    public List<Location> spawns() { return s.spread(32, 1, 10, 30); }
    public List<Location> powerups() {
        return List.of(s.turn(0).stand(0, 1, 11), s.turn(1).stand(0, 1, 11), s.turn(2).stand(0, 1, 11), s.turn(3).stand(0, 1, 11),
                s.turn(0).stand(0, WALK + 1, 27), s.turn(1).stand(0, WALK + 1, 27), s.turn(2).stand(0, WALK + 1, 27), s.turn(3).stand(0, WALK + 1, 27));
    }
    public Location middle() { return s.stand(0, 2, 5); }
    public Location above() { return s.stand(0, 14, 12); }

    private void floor() {
        for (int x = -HALF; x <= HALF; x++) for (int z = -HALF; z <= HALF; z++) {
            double d = Math.sqrt(x * x + z * z);
            int m = Math.max(Math.abs(x), Math.abs(z));
            Material tile = (Math.floorDiv(x + 2, 5) + Math.floorDiv(z + 2, 5)) % 2 == 0 ? Material.SMOOTH_STONE : Material.POLISHED_ANDESITE;
            if (d < 9.4 && d > 7.6 || m == 24) tile = Math.floorMod(x + z, 4) < 2 ? Material.YELLOW_CONCRETE : Material.BLACK_CONCRETE;
            else if (Math.floorMod(x, 10) == 0 && Math.floorMod(z, 10) == 0 && d > 10) tile = Material.OCHRE_FROGLIGHT;
            s.set(x, 0, z, tile);
            s.set(x, -1, z, Material.STONE_BRICKS);
        }
    }

    private void side(ArenaSketch q, Material[] c) {
        wall(q, c);
        // the walkway along the wall
        for (int x = -HALF; x <= HALF; x++) for (int z = 25; z <= HALF; z++) {
            q.set(x, WALK, z, z == 25 ? Math.floorMod(x, 4) < 2 ? Material.YELLOW_CONCRETE : Material.BLACK_CONCRETE : Material.GRAY_CONCRETE);
            if (z == 27 && Math.floorMod(x, 6) == 0) q.set(x, WALK, z, Material.OCHRE_FROGLIGHT);
        }
        for (int x = -18; x <= 18; x += 9) q.box(x, 1, 26, x, WALK - 1, 26, Material.WAXED_COPPER_BLOCK);
        // two ways up on every side, with a landing
        for (int i = 0; i < WALK; i++) for (int z = 22; z <= 24; z++) {
            step(q, 3 + i, 1 + i, z, BlockFace.EAST);
            step(q, -14 - i, 1 + i, z, BlockFace.WEST);
        }
        q.box(8, WALK, 22, 11, WALK, 24, Material.GRAY_CONCRETE);
        q.box(-19, WALK, 22, -21, WALK, 24, Material.GRAY_CONCRETE);
        q.box(11, 1, 22, 11, WALK - 1, 22, Material.WAXED_COPPER_BLOCK);
        q.box(-21, 1, 22, -21, WALK - 1, 22, Material.WAXED_COPPER_BLOCK);

        belt(q, -17, -5, 15, c);
        belt(q, 6, 16, 18, c);
        tube(q, 15, 11, 6, c);
        tube(q, 9, 13, 3, c);
        tube(q, 20, 14, 4, c);
        // crates: steps up to the walkway in every corner, and some loose ones
        crate(q, 19, 19, 1); crate(q, 21, 19, 2); crate(q, 19, 21, 1); crate(q, 21, 21, 3); crate(q, 23, 21, 4); crate(q, 23, 23, 4);
        crate(q, -9, 19, 1); crate(q, -7, 19, 2); crate(q, 22, 5, 1); crate(q, 22, 7, 2); crate(q, 20, 5, 1);
        // roof beams with lamps
        q.box(-HALF, WALL + 2, 20, HALF, WALL + 3, 21, Material.GRAY_CONCRETE);
        for (int x = -24; x <= 24; x += 8) q.set(x, WALL + 1, 20, Material.SHROOMLIGHT);
        for (int x = -21; x <= 21; x += 3) q.set(x, WALL + 4, 20, Material.WAXED_COPPER_BLOCK);
        burst(q, 21, 27, 21, 7, c);
        // tall chimneys outside the hall
        q.box(-20, -1, HALF + 4, -17, 22, HALF + 7, Material.BRICKS);
        q.box(-20, 18, HALF + 4, -17, 19, HALF + 7, c[0]);
        q.box(-19, 23, HALF + 5, -18, 23, HALF + 6, Material.MAGMA_BLOCK);
    }

    private static void step(ArenaSketch q, int x, int h, int z, BlockFace up) {
        q.stair(x, h, z, Material.POLISHED_BLACKSTONE_STAIRS, up, false);
        for (int k = 1; k < h; k++) q.set(x, k, z, Material.STONE_BRICKS);
    }

    private static void wall(ArenaSketch q, Material[] c) {
        int z = HALF + 1;
        q.box(-HALF - 1, -1, z, HALF + 1, WALL, z, Material.BRICKS);
        q.box(-HALF - 1, WALL + 1, z, HALF + 1, WALL + 1, z, Material.GRAY_CONCRETE);
        q.box(-HALF - 1, WALL + 2, z, HALF + 1, WALL + 16, z, Material.BARRIER);
        for (int x = -24; x <= 24; x += 8) {
            q.box(x - 1, 8, z, x + 1, 11, z, c[1]);                                        // coloured windows with light behind them
            q.box(x - 1, 8, z + 1, x + 1, 11, z + 1, Material.SEA_LANTERN);
            q.box(x + 4, 1, z, x + 4, WALL, z, Material.STRIPPED_DARK_OAK_LOG);
        }
        q.box(-HALF, 12, HALF, HALF, 12, HALF, Material.WAXED_COPPER_BLOCK);               // a pipe along the wall
        for (int x = -24; x <= 24; x += 12) q.box(x, 7 + WALK - 4, HALF, x, 11, HALF, Material.WAXED_CUT_COPPER);
    }

    /** A belt with half-made fireworks on it that runs through a press. */
    private static void belt(ArenaSketch q, int x1, int x2, int z, Material[] c) {
        for (int x = x1; x <= x2; x++) {
            q.set(x, 1, z, Material.SMOOTH_STONE);
            q.set(x, 1, z + 1, Math.floorMod(x, 2) == 0 ? Material.BLACK_CONCRETE : Material.GRAY_CONCRETE);
            q.set(x, 1, z + 2, Material.SMOOTH_STONE);
            if (Math.floorMod(x, 4) == 1) q.set(x, 2, z + 1, Math.floorMod(x, 8) == 1 ? Material.TNT : c[0]);
        }
        int mid = (x1 + x2) / 2;
        for (int dz : new int[]{-1, 3}) q.box(mid, 1, z + dz, mid + 1, 5, z + dz, Material.IRON_BLOCK);
        q.box(mid, 6, z - 1, mid + 1, 7, z + 3, c[0]);
        q.box(mid, 5, z, mid + 1, 5, z + 2, Material.GRAY_CONCRETE);
        q.set(mid, 8, z + 1, Material.OCHRE_FROGLIGHT);
    }

    /** A launching tube in the colour of the corner, open at the top with a glow in it. */
    private static void tube(ArenaSketch q, int x, int z, int height, Material[] c) {
        for (int h = 1; h <= height; h++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            q.set(x + dx, h, z + dz, dx == 0 && dz == 0 && h == height ? Material.SHROOMLIGHT : h == height || h == 1 ? Material.GRAY_CONCRETE : h % 3 == 0 ? Material.WHITE_CONCRETE : c[0]);
    }

    private static void crate(ArenaSketch q, int x, int z, int height) {
        for (int h = 1; h <= height; h++) for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++)
            q.set(x + dx, h, z + dz, h == height ? Material.SPRUCE_PLANKS : (h + dx + dz) % 3 == 0 ? Material.TNT : Material.STRIPPED_SPRUCE_LOG);
    }

    /** Fireworks that hang still in the sky: rays of light that end in a bright point. */
    private static void burst(ArenaSketch q, int cx, int ch, int cz, int size, Material[] c) {
        int rays = 40;
        for (int i = 0; i < rays; i++) {
            double y = 1 - 2 * (i + 0.5) / rays, flat = Math.sqrt(1 - y * y), a = i * 2.399963;
            for (int k = 3; k <= size; k++)
                q.set(cx + (int) Math.round(Math.cos(a) * flat * k), ch + (int) Math.round(y * k), cz + (int) Math.round(Math.sin(a) * flat * k),
                        k == size ? Material.SEA_LANTERN : k > size - 3 ? c[1] : c[2]);
        }
    }

    /** The city around the factory: blocks of flats with lit windows, seen over the wall through the open roof. */
    private static void city(ArenaSketch q, Material[] c, int seed) {
        int[][] blocks = {{-56, 40, 13, 30}, {-41, 46, 11, 41}, {-28, 42, 10, 26}, {-10, 45, 12, 46}, {6, 41, 9, 31}, {18, 46, 13, 38}, {33, 41, 12, 28}};      // x, z, width, height
        Material[] walls = {Material.BRICKS, Material.LIGHT_GRAY_CONCRETE, Material.BROWN_TERRACOTTA, Material.CYAN_TERRACOTTA, Material.POLISHED_DEEPSLATE, Material.WHITE_TERRACOTTA, Material.DEEPSLATE_TILES};
        for (int i = 0; i < blocks.length; i++) {
            int[] b = blocks[i];
            int x1 = b[0], x2 = b[0] + b[2], z1 = b[1], z2 = Math.min(CITY - 1, b[1] + 11), top = b[3] + (seed * 5 + i * 3) % 7 - 3;
            Material wall = walls[(i + seed * 2) % walls.length];
            for (int h = -1; h <= top; h++) for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
                boolean side = x == x1 || x == x2 || z == z1 || z == z2;
                if (!side && h != top) continue;
                int along = x == x1 || x == x2 ? z - z1 : x - x1;
                boolean window = side && h > 2 && h < top - 1 && Math.floorMod(h, 4) >= 2 && Math.floorMod(along, 3) != 0 && !((x == x1 || x == x2) && (z == z1 || z == z2));
                int dice = Math.floorMod((along / 3 * 7 + h / 4 * 13 + i * 5 + seed * 11), 10);
                q.set(x, h, z, !window ? h == top ? Material.GRAY_CONCRETE : wall : dice < 4 ? Material.OCHRE_FROGLIGHT : dice < 7 ? Material.PEARLESCENT_FROGLIGHT : Material.BLACK_STAINED_GLASS);
            }
            int mx = (x1 + x2) / 2, mz = (z1 + z2) / 2;
            if (i % 3 == 0) { q.box(mx - 2, top + 1, mz - 2, mx + 2, top + 4, mz + 2, Material.STRIPPED_SPRUCE_LOG); q.box(mx - 1, top + 5, mz - 1, mx + 1, top + 5, mz + 1, Material.SPRUCE_PLANKS); }     // a water tank
            else if (i % 3 == 1) { q.box(mx, top + 1, mz, mx, top + 7, mz, Material.IRON_BLOCK); q.set(mx, top + 8, mz, Material.REDSTONE_BLOCK); }
            else q.box(x1 + 1, top + 2, z1, x2 - 1, top + 4, z1, c[0]);                                                                                            // a sign
        }
        for (int x = -CITY + 1; x < CITY; x++) for (int z = HALF + 2; z < CITY; z++) if (Math.abs(x) <= z) q.set(x, -2, z, Math.floorMod(x, 16) < 2 || z < 38 ? Material.GRAY_CONCRETE : Material.BLACK_CONCRETE);
    }

    /** Four steel arms from the walls to the clock in the sky, see TagShow. */
    private void clockArms() {
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            double ax = d[0] * 30.0, az = d[1] * 30.0 + (d[1] == 0 ? 5 : 0), bx = d[0] * 5.5, bz = 5 + d[1] * 5.5;
            for (int i = 0; i <= 90; i++) {
                double k = i / 90.0;
                int x = (int) Math.round(ax + (bx - ax) * k), z = (int) Math.round(az + (bz - az) * k), h = (int) Math.round(WALL + 2 + 21 * Math.sin(k * Math.PI / 2));
                s.set(x, h, z, i / 6 % 2 == 0 ? Material.YELLOW_CONCRETE : Material.BLACK_CONCRETE);
                s.set(x, h - 1, z, Material.IRON_BLOCK);
            }
        }
    }

    private void rocket() {
        s.disc(0, 1, 0, 6.4, Material.POLISHED_BLACKSTONE);
        for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d > 6.4 && d <= 7.5) s.set(x, 1, z, Material.SMOOTH_STONE_SLAB);
            else if (d <= 6.4 && d > 5.4) s.set(x, 1, z, Material.OCHRE_FROGLIGHT);
        }
        for (int h = 4; h <= 21; h++) s.disc(0, h, 0, 2.3, h % 6 < 2 ? Material.RED_CONCRETE : Material.WHITE_CONCRETE);
        s.disc(0, 3, 0, 1.5, Material.GRAY_CONCRETE);
        s.disc(0, 2, 0, 1.1, Material.MAGMA_BLOCK);
        double[] nose = {2.3, 1.5, 1.5, 1, 0, 0};
        for (int i = 0; i < nose.length; i++) s.disc(0, 22 + i, 0, nose[i], i > 3 ? Material.SEA_LANTERN : Material.RED_CONCRETE);
        for (int t = 0; t < 4; t++) {
            var q = s.turn(t);
            q.box(0, 2, 3, 0, 7, 3, Material.RED_CONCRETE);
            q.box(0, 2, 4, 0, 5, 4, Material.RED_CONCRETE);
            q.set(0, 14, 2, Material.LIGHT_BLUE_STAINED_GLASS);
            q.set(0, 15, 2, Material.LIGHT_BLUE_STAINED_GLASS);
        }
    }
}
