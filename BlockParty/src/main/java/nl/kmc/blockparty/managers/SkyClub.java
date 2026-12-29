package nl.kmc.blockparty.managers;

import nl.kmc.game.api.ArenaSketch;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;

import java.util.Random;

/**
 * The night club in the sky around the dance floor of Block Party. The floor (39 by 39 blocks, about 48 per player with 32
 * players) hangs free; the terraces around it are too far away and too high to jump to. One side is the stage with the DJ
 * booth, walls of speakers and a screen of light, the opposite side the terrace for who is out, left and right stand
 * the equalizers. A glitter ball hangs over the middle from a square of lights, and the city lies far below.
 */
public final class SkyClub {

    /** Half the size of the dance floor. */
    public static final int HALF = 19;
    private static final int EDGE = 27, DECK = 5, OUT = 36, TRUSS = 22;
    private static final Material BLACK = Material.BLACK_CONCRETE, LIGHT = Material.SEA_LANTERN;
    private static final Material[] NEON = {Material.MAGENTA_STAINED_GLASS, Material.LIGHT_BLUE_STAINED_GLASS, Material.PURPLE_STAINED_GLASS, Material.PINK_STAINED_GLASS};
    private static final Material[] BARS = {Material.LIME_STAINED_GLASS, Material.LIME_STAINED_GLASS, Material.YELLOW_STAINED_GLASS, Material.ORANGE_STAINED_GLASS, Material.RED_STAINED_GLASS};

    private final ArenaSketch s;

    public SkyClub(Location middle) { s = new ArenaSketch(middle); }

    public Location build() {
        s.clear(OUT + 4, -34, 36);
        for (int t = 0; t < 4; t++) deck(s.turn(t), NEON[t % 2]);
        lounge(s);                       // south, where the camera of who is out starts
        equalizer(s.turn(1));
        stage(s.turn(2));                // north
        equalizer(s.turn(3));
        truss();
        ball();
        city();
        return s.stand(0, 1, 6);
    }

    public Location terrace() { return s.stand(0, DECK + 1, 29); }

    private static void lit(ArenaSketch q, int x, int h, int z, Material glass, int dz) {
        q.set(x, h, z, glass);
        q.set(x, h, z + dz, LIGHT);
    }

    /** A terrace: dark tiles with a grid of light, a thick neon edge and a glass rail. */
    private static void deck(ArenaSketch q, Material neon) {
        for (int x = -OUT; x <= OUT; x++) for (int z = EDGE; z <= OUT; z++) {
            boolean dots = Math.floorMod(x, 5) == 0 && Math.floorMod(z, 4) == 0;
            q.set(x, DECK, z, dots ? NEON[2] : (x + z) % 2 == 0 ? BLACK : Material.POLISHED_BLACKSTONE);
            q.set(x, DECK - 1, z, dots ? LIGHT : BLACK);
        }
        for (int x = -EDGE; x <= EDGE; x++) {
            lit(q, x, DECK, EDGE, neon, 1);
            lit(q, x, DECK - 1, EDGE, neon, 1);
            q.set(x, DECK - 2, EDGE + 1, BLACK);
            q.set(x, DECK + 1, EDGE, Material.TINTED_GLASS);
        }
        for (int x = -OUT; x <= OUT; x++) { q.set(x, DECK + 1, OUT, BLACK); q.set(x, DECK + 2, OUT, Math.floorMod(x, 3) == 0 ? LIGHT : neon); }
        // the underside runs to a point, so the terraces float
        for (int k = 1; k <= 5; k++) q.box(-OUT + k * 3, DECK - 1 - k, EDGE + 1 + k, OUT - k * 3, DECK - 1 - k, OUT - k, k % 2 == 0 ? Material.PURPLE_CONCRETE : BLACK);
        // palms of light in the corners
        for (int h = 1; h <= 7; h++) q.set(31, DECK + h, 31, h % 2 == 0 ? Material.PURPLE_CONCRETE : BLACK);
        for (int k = 1; k <= 4; k++) for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
            q.set(31 + d[0] * k, DECK + 8 - (k > 2 ? k - 2 : 0), 31 + d[1] * k, k == 4 ? LIGHT : neon);
    }

    /** Bar and seats for the people who watch. */
    private static void lounge(ArenaSketch q) {
        for (int x = -22; x <= -10; x++) { q.set(x, DECK + 1, 33, Material.CRIMSON_PLANKS); q.set(x, DECK + 2, 33, Material.CRIMSON_SLAB); }
        for (int h = 1; h <= 4; h++) for (int x = -22; x <= -10; x++) q.set(x, DECK + h, 35, h % 2 == 0 ? BARS[Math.floorMod(x, 5)] : BLACK);
        for (int x = 9; x <= 23; x += 5) {
            for (int k = 0; k < 3; k++) q.stair(x + k, DECK + 1, 33, Material.CRIMSON_STAIRS, BlockFace.SOUTH, false);
            q.set(x + 1, DECK + 1, 31, Material.CRIMSON_FENCE);
            q.set(x + 1, DECK + 2, 31, Material.PEARLESCENT_FROGLIGHT);
        }
        q.box(-5, DECK + 1, 35, 5, DECK + 7, 35, BLACK);
        String[] heart = {".xx.xx.", "xxxxxxx", "xxxxxxx", ".xxxxx.", "..xxx..", "...x..."};
        for (int r = 0; r < heart.length; r++) for (int i = 0; i < 7; i++) if (heart[r].charAt(i) == 'x') {
            q.set(i - 3, DECK + 7 - r, 34, NEON[3]); q.set(i - 3, DECK + 7 - r, 35, LIGHT);
        }
    }

    /** The stage: DJ booth, two walls of speakers and a big screen with a picture of light. */
    private static void stage(ArenaSketch q) {
        q.box(-13, DECK + 1, 29, 13, DECK + 1, 35, BLACK);
        for (int x = -13; x <= 13; x++) lit(q, x, DECK + 1, 29, NEON[Math.floorMod(x, 3)], 1);
        // the booth
        q.box(-3, DECK + 2, 30, 3, DECK + 3, 30, BLACK);
        for (int x = -3; x <= 3; x++) lit(q, x, DECK + 2, 30, x % 2 == 0 ? NEON[0] : NEON[1], 1);
        q.set(-2, DECK + 4, 30, Material.JUKEBOX); q.set(2, DECK + 4, 30, Material.JUKEBOX); q.set(0, DECK + 4, 30, Material.NOTE_BLOCK);
        // speakers
        for (int sx = -1; sx <= 1; sx += 2) for (int k = 0; k < 3; k++) {
            int x = sx * 10, h = DECK + 3 + k * 4;
            q.box(x - 2, h - 1, 31, x + 2, h + 2, 33, BLACK);
            for (int dx = -1; dx <= 1; dx++) for (int dh = -1; dh <= 1; dh++) q.set(x + dx, h + dh, 31, dx == 0 && dh == 0 ? NEON[k % 2] : Material.GRAY_CONCRETE);
            q.set(x, h, 32, LIGHT);
        }
        // the screen: waves of colour with a star in the middle
        for (int x = -26; x <= 26; x++) for (int h = DECK + 1; h <= DECK + 17; h++) {
            double dy = h - DECK - 10, d = Math.hypot(x, dy), a = Math.atan2(dy, x);
            boolean frame = Math.abs(x) == 26 || h == DECK + 17 || h == DECK + 1;
            Material m = frame ? BLACK : d < 4.6 + 2 * Math.cos(5 * (a - Math.PI / 2)) ? Material.YELLOW_STAINED_GLASS
                    : NEON[(int) Math.floorMod(Math.round(d / 2.2 + 0.6 * Math.sin(a * 6)), 4)];
            q.set(x, h, 35, m);
            q.set(x, h, 36, frame ? BLACK : LIGHT);
        }
    }

    /** Bars from green to red, high and low like music. */
    private static void equalizer(ArenaSketch q) {
        int[] high = {4, 7, 11, 8, 13, 16, 12, 15, 10, 14, 9, 6, 8, 5};
        for (int i = 0; i < high.length; i++) for (int k = 0; k < high[i]; k++) for (int w = 0; w < 2; w++) {
            int x = -21 + i * 3 + w;
            q.set(x, DECK + 1 + k, 34, k % 4 == 3 ? BLACK : BARS[Math.min(4, k / 4)]);
            q.set(x, DECK + 1 + k, 35, k % 4 == 3 ? BLACK : LIGHT);
        }
        for (int x = -20; x <= 20; x += 8) {                              // tables
            q.set(x, DECK + 1, 30, Material.CRIMSON_FENCE);
            q.set(x, DECK + 2, 30, Material.PEARLESCENT_FROGLIGHT);
        }
    }

    /** A square of beams above the edge of the floor, on four masts, with spotlights that hang down. */
    private void truss() {
        for (int t = 0; t < 4; t++) {
            var q = s.turn(t);
            for (int x = -EDGE - 2; x <= EDGE + 2; x++) for (int h = 0; h < 2; h++)
                if (h == 0 || Math.floorMod(x, 2) == 0) q.set(x, TRUSS + h, EDGE + 2, Material.LIGHT_GRAY_CONCRETE);
            q.box(EDGE + 2, DECK + 1, EDGE + 2, EDGE + 2, TRUSS, EDGE + 2, Material.LIGHT_GRAY_CONCRETE);
            for (int x = -24; x <= 24; x += 6) { q.set(x, TRUSS - 1, EDGE + 2, BLACK); q.set(x, TRUSS - 2, EDGE + 1, BLACK); q.set(x, TRUSS - 3, EDGE + 1, NEON[Math.floorMod(x / 6, 4)]); q.set(x, TRUSS - 2, EDGE, LIGHT); }
            for (int z = 5; z <= EDGE + 1; z++) q.set(0, TRUSS, z, Material.LIGHT_GRAY_CONCRETE);
        }
    }

    /** The glitter ball. */
    private void ball() {
        int h = 17, n = 4;
        Material[] mirror = {Material.WHITE_CONCRETE, LIGHT, Material.LIGHT_GRAY_CONCRETE, Material.LIGHT_BLUE_STAINED_GLASS, Material.WHITE_CONCRETE, Material.PINK_STAINED_GLASS};
        Random r = new Random(5);
        for (int x = -n; x <= n; x++) for (int y = -n; y <= n; y++) for (int z = -n; z <= n; z++) {
            double d = Math.sqrt(x * x + y * y + z * z);
            if (d <= n + 0.4 && d > n - 1) s.set(x, h + y, z, mirror[r.nextInt(mirror.length)]);
        }
        s.box(-1, h, -1, 1, h, 1, LIGHT);
        for (int t = 0; t < 4; t++) s.turn(t).box(0, TRUSS, 0, 0, TRUSS, 5, Material.LIGHT_GRAY_CONCRETE);
    }

    /** Roofs with lit windows far below, so you look down on a city between the colours. */
    private void city() {
        Random r = new Random(9);
        for (int x = -33; x <= 33; x += 11) for (int z = -33; z <= 33; z += 11) {
            int w = 2 + r.nextInt(3), top = -28 + r.nextInt(12);
            s.box(x - w, -34, z - w, x + w, top, z + w, Material.GRAY_CONCRETE);
            for (int h = -33; h < top; h += 2) for (int k = -w; k <= w; k++) for (int t = 0; t < 4; t++) if (r.nextInt(3) > 0)
                s.set(x + (t == 0 ? k : t == 1 ? -k : t == 2 ? w : -w), h, z + (t == 0 ? w : t == 1 ? -w : k), r.nextInt(4) == 0 ? Material.SEA_LANTERN : Material.OCHRE_FROGLIGHT);
            for (int k = -w; k <= w; k++) { s.set(x + k, top, z - w, NEON[r.nextInt(2)]); s.set(x + k, top, z + w, NEON[r.nextInt(2)]); }
            s.set(x, top + 1, z, Material.REDSTONE_BLOCK);
        }
    }
}
