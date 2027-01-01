package nl.kmc.knockout;

import nl.kmc.game.api.ArenaSketch;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.util.noise.SimplexNoiseGenerator;

import java.util.Random;

import static org.bukkit.Material.*;

/**
 * The ring of Knockout Kings: a square of black stone with glowing cracks that hangs on four giant chains in the crater of a
 * volcano. Stone giants look on from the wall with fire in their eyes and mouths, and lava boils far below; whoever is
 * knocked off is out before touching it.
 */
final class VolcanoRing {

    /** Half the size of the platform: 39 by 39 blocks, about 47 per player with 32 players. */
    static final int HALF = 19;
    private static final int LAKE = -15, RIM = 13, OUT = 58;

    private final ArenaSketch s;
    private final SimplexNoiseGenerator noise = new SimplexNoiseGenerator(31);
    private final Random r = new Random(31);

    VolcanoRing(Location middle) { s = new ArenaSketch(middle); }

    void build() {
        s.clear(OUT, LAKE - 6, 36);
        crater();
        platform();
        for (int t = 0; t < 4; t++) { bumper(s.turn(t)); chain(s.turn(t)); face(s.turn(t)); }
        spikes();
    }

    // ── The platform ──────────────────────────────────────────────────────────

    /** Flat on top but for four rubber posts, rough below. The cracks are glass with light under it: they never burn anybody. */
    private void platform() {
        for (int x = -HALF; x <= HALF; x++) for (int z = -HALF; z <= HALF; z++) {
            int m = Math.max(Math.abs(x), Math.abs(z));
            double crack = Math.abs(noise.noise(x / 17.0 + 5, z / 17.0) + 0.12 * noise.noise(x / 4.0, z / 4.0));
            boolean lit = crack < 0.075 && m < HALF - 1 && m > 5;
            Material top = m <= 3 ? GOLD_BLOCK : m == 4 ? GILDED_BLACKSTONE : m == HALF ? (x + z) % 2 == 0 ? RED_CONCRETE : ORANGE_CONCRETE : m == HALF - 1 ? POLISHED_BLACKSTONE_BRICKS
                    : lit ? crack < 0.035 ? YELLOW_STAINED_GLASS : ORANGE_STAINED_GLASS : m == 11 ? CHISELED_POLISHED_BLACKSTONE : crack < 0.14 ? BASALT
                    : (Math.floorDiv(x, 3) + Math.floorDiv(z, 3)) % 2 == 0 ? POLISHED_DEEPSLATE : DEEPSLATE_TILES;
            s.set(x, 0, z, top);
            s.set(x, -1, z, lit ? SHROOMLIGHT : BLACKSTONE);
            double deep = (1 - Math.pow(m / (double) HALF, 2)) * 5 + noise.noise(x / 4.0, z / 4.0) * 1.5;
            for (int h = 2; h < deep + 1; h++) s.set(x, -h, z, noise.noise(x / 5.0, h, z / 5.0) > 0.55 ? SHROOMLIGHT : h % 3 == 0 ? BASALT : BLACKSTONE);
        }
    }

    /** A rubber post: whoever is knocked against it bounces off. */
    private static void bumper(ArenaSketch q) {
        q.box(-1, 1, 13, 0, 3, 14, SLIME_BLOCK);
        q.box(-1, 4, 13, 0, 4, 14, LIME_CONCRETE);
    }

    /** A chain of links as big as a player, from a corner of the platform up to the edge of the crater. */
    private void chain(ArenaSketch q) {
        q.box(HALF + 1, -2, HALF + 1, HALF + 2, 1, HALF + 2, NETHERITE_BLOCK);
        for (int i = 0; i < 6; i++) {
            int a = HALF + 3 + i * 2, h = i * 2;
            Material m = i % 2 == 0 ? GRAY_CONCRETE : LIGHT_GRAY_CONCRETE;
            if (i % 2 == 0) for (int k = 0; k < 3; k++) { q.set(a + k, h + k, a + k - 1, m); q.set(a + k, h + k, a + k + 1, m); q.set(a + k, h + k + (k == 1 ? 2 : 0), a + k, k == 1 ? AIR : m); }
            else for (int k = 0; k < 3; k++) { q.set(a + k, h + k + 1, a + k, m); q.set(a + k, h + k - 1, a + k, m); if (k != 1) q.set(a + k, h + k, a + k, m); }
        }
    }

    // ── The volcano ───────────────────────────────────────────────────────────

    /** Where the wall starts at this height: a bowl that opens towards the top. */
    private double wall(double angle, int h) {
        return 35 + (h - LAKE) * 0.42 + 2.6 * noise.noise(Math.cos(angle) * 2.2, h / 11.0, Math.sin(angle) * 2.2);
    }

    private void crater() {
        for (int x = -OUT; x <= OUT; x++) for (int z = -OUT; z <= OUT; z++) {
            double d = Math.hypot(x, z), a = Math.atan2(z, x);
            int rim = RIM + (int) Math.round(5 * noise.noise(Math.cos(a) * 3, Math.sin(a) * 3));
            boolean stream = Math.abs(Math.sin(a * 3 + 0.55)) > 0.988;                  // six streams of glowing stone, between the faces
            for (int h = LAKE - 4; h <= rim; h++) {
                double in = d - wall(a, h);
                if (h <= LAKE - 1 && in < 5) { s.set(x, h, z, h == LAKE - 1 ? MAGMA_BLOCK : BLACKSTONE); continue; }
                if (in < 0) { if (h == LAKE) s.set(x, h, z, noise.noise(x / 8.0, z / 8.0) > 0.62 ? BLACKSTONE : LAVA); continue; }
                if (in > 5.5 - Math.max(0, h - RIM + 4) * 0.5) continue;
                s.set(x, h, z, stone(x, h, z, in, stream));
            }
        }
    }

    private Material stone(int x, int h, int z, double in, boolean stream) {
        if (stream && in < 1.7) return switch (r.nextInt(5)) { case 0 -> YELLOW_STAINED_GLASS; case 1 -> MAGMA_BLOCK; case 2 -> ORANGE_CONCRETE; default -> SHROOMLIGHT; };
        double vein = noise.noise(x / 7.0, h / 5.0, z / 7.0);
        if (vein > 0.74) return r.nextInt(3) == 0 ? SHROOMLIGHT : MAGMA_BLOCK;
        double band = Math.sin(h * 0.7 + 3 * noise.noise(x / 16.0, z / 16.0));
        if (h < LAKE + 6 && r.nextInt(6) == 0) return MAGMA_BLOCK;
        return band > 0.55 ? DEEPSLATE : band < -0.6 ? POLISHED_BASALT : vein < -0.6 ? TUFF : BLACKSTONE;
    }

    private static final String[] FACE = {
            "..##########...",
            ".############..",
            "##############.",
            "##==########==#",
            "#oooo=####=oooo",
            "##oooo#..#oooo#",
            "#######..######",
            "######....#####",
            ".####......###.",
            ".#############.",
            ".#~~#~~~~#~~##.",
            ".#~~~~~~~~~~##.",
            "..#~~~~~~~~##..",
            "...##=~~=###...",
            "....#=~~=##....",
            ".....#~~##....."};

    /** The head of a giant in the wall: burning eyes, and a mouth that glows. */
    private void face(ArenaSketch q) {
        int z = 41;
        for (int row = 0; row < FACE.length; row++) for (int i = 0; i < 15; i++) {
            char c = i < FACE[row].length() ? FACE[row].charAt(i) : '.';
            int x = i - 7, h = 12 - row;
            boolean deep = c == '.' && row > 3 && row < 9;
            if (c == '.' && !deep) continue;
            int front = c == '#' || c == '=' ? row == 3 || row == 9 ? z - 2 : z - 1 : z;
            q.box(x, h, front, x, h, z + 6, c == '=' ? POLISHED_DEEPSLATE : DEEPSLATE_TILES);
            if (c == 'o') { q.set(x, h, z, (i + row) % 3 == 0 ? YELLOW_STAINED_GLASS : ORANGE_STAINED_GLASS); q.set(x, h, z + 1, SHROOMLIGHT); }
            if (c == '~') { q.set(x, h, z, row > 12 ? ORANGE_STAINED_GLASS : (i + row) % 2 == 0 ? RED_STAINED_GLASS : ORANGE_STAINED_GLASS); q.set(x, h, z + 1, SHROOMLIGHT); }
        }
        for (int sx = -1; sx <= 1; sx += 2) for (int k = 0; k < 6; k++) q.box(sx * (7 + k / 2), 10 + k, 40 + k / 2, sx * (8 + k / 2), 11 + k, 42, OBSIDIAN);   // horns
        for (int h = LAKE + 1; h <= -4; h++) for (int x = -1; x <= 1; x++) q.set(x, h, 41 - (h < -9 ? 1 : 0), r.nextInt(3) == 0 ? MAGMA_BLOCK : SHROOMLIGHT);    // what runs out of the mouth
    }

    /** Sharp rocks out of the lake, all of them well below the platform and away from its edge. */
    private void spikes() {
        for (int i = 0; i < 18; i++) {
            double a = i * 2.4, d = 23 + (i * 7) % 9;
            int x = (int) Math.round(Math.cos(a) * d), z = (int) Math.round(Math.sin(a) * d), high = 3 + r.nextInt(3);
            for (int k = 0; k <= high; k++) s.disc(x, LAKE + k, z, (high - k) * 0.45, k > high - 2 ? OBSIDIAN : BLACKSTONE);
        }
    }
}
