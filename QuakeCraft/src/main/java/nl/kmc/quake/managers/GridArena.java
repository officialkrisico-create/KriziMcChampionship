package nl.kmc.quake.managers;

import nl.kmc.game.api.ArenaSketch;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The arena of QuakeCraft inside a computer: a coal-black hall with glowing blue and orange circuits, made for 32 players.
 * Three floors: the ground (h 1), the wide ring with four bridges to the core (h 7) and the upper ring with the top of the
 * core and four nests (h 13). One side is written here and drawn four times, blue and orange in turn, so no corner is better.
 */
public final class GridArena {

    /** Half the size of the floor: 67 by 67 blocks. */
    static final int HALF = 33;
    private static final int WALL = 20, RING = 6, TOP = 12;
    private static final Material DARK = Material.COAL_BLOCK, BLACK = Material.BLACK_CONCRETE, LIGHT = Material.SEA_LANTERN, PAD = Material.LIME_CONCRETE;

    private final ArenaSketch all;
    private final List<Location> spawns = new ArrayList<>();
    private final Map<String, Location> powerups = new LinkedHashMap<>();
    private final List<Location> pads = new ArrayList<>();

    /** The colours of one side: its beams, its light and the light of the other team colour. */
    private record Paint(Material beam, Material glow, Material other) { }
    private static final Paint BLUE = new Paint(Material.BLUE_WOOL, Material.LIGHT_BLUE_STAINED_GLASS, Material.ORANGE_STAINED_GLASS);
    private static final Paint ORANGE = new Paint(Material.ORANGE_WOOL, Material.ORANGE_STAINED_GLASS, Material.LIGHT_BLUE_STAINED_GLASS);

    public GridArena(Location middle) { all = new ArenaSketch(middle); }

    public List<Location> spawns() { return spawns; }
    public Map<String, Location> powerups() { return powerups; }
    /** Where a player stands on a jump pad. */
    public List<Location> pads() { return pads; }

    public Location build() {
        all.clear(HALF + 4, -3, 40);
        all.box(-HALF, -1, -HALF, HALF, 0, HALF, DARK);
        for (int t = 0; t < 4; t++) circuits(all.turn(t), t % 2 == 0 ? BLUE : ORANGE);
        for (int t = 0; t < 4; t++) side(all.turn(t), t % 2 == 0 ? BLUE : ORANGE);
        core();
        for (int t = 0; t < 4; t++) places(all.turn(t), t);
        for (int t = 0; t < 4; t++) skyline(all.turn(t), t % 2 == 0 ? BLUE : ORANGE);
        return all.stand(0, TOP + 1, 4);
    }

    /** A block of light: coloured glass with a lantern behind it. */
    private static void lit(ArenaSketch s, int x, int h, int z, Material glass, int bx, int bh, int bz) {
        s.set(x, h, z, glass);
        s.set(bx, bh, bz, LIGHT);
    }

    // ── The floor ─────────────────────────────────────────────────────────────

    /** Circuit lines that run from the core to the walls, bending in steps; here and there one ends in a white contact. */
    private static void circuits(ArenaSketch s, Paint p) {
        Random r = new Random(41);
        int[] starts = {-6, -2, 3, 7};
        for (int i = 0; i < starts.length; i++) {
            Material glass = i % 2 == 0 ? p.glow : p.other;
            int x = starts[i], z = 6;
            while (z < HALF) {
                int straight = 3 + r.nextInt(5);
                for (int k = 0; k < straight && z < HALF; k++) line(s, x, ++z, glass);
                int bend = r.nextInt(4) == 0 ? 0 : (r.nextBoolean() ? 1 : -1) * (2 + r.nextInt(5));
                if (Math.abs(x + bend) > z - 2) bend = -bend;
                int dir = Integer.signum(bend);
                boolean slanted = r.nextBoolean();
                for (int k = 0; k < Math.abs(bend) && z < HALF; k++) {
                    line(s, x += dir, z, glass);
                    if (slanted && z < HALF) line(s, x, ++z, glass);
                }
                if (r.nextInt(3) == 0 && z < HALF - 2) contact(s, x, z);
            }
        }
        // two branches along the wall to the corners
        for (int dir = -1; dir <= 1; dir += 2) {
            int z = 31;
            for (int x = 9; x < 31; x++) {
                line(s, dir * x, z, dir > 0 ? p.glow : p.other);
                if (x % 7 == 0) line(s, dir * x, z += x % 2 == 0 ? -2 : 2, dir > 0 ? p.glow : p.other);
            }
        }
    }

    private static void line(ArenaSketch s, int x, int z, Material glass) { lit(s, x, 0, z, glass, x, -1, z); }
    private static void contact(ArenaSketch s, int x, int z) { line(s, x, z, Material.WHITE_STAINED_GLASS); line(s, x, z + 1, Material.WHITE_STAINED_GLASS); }

    // ── One side ──────────────────────────────────────────────────────────────

    private void side(ArenaSketch s, Paint p) {
        wall(s, p);
        ring(s, p);
        upper(s, p);
        corner(s, p);
        lane(s, p);
        roof(s, p);
    }

    /** A colonnade in the colour of the side with light behind it; above it an unseen border keeps everybody in. */
    private static void wall(ArenaSketch s, Paint p) {
        int z = HALF + 1;
        s.box(-HALF - 2, -1, z, HALF + 2, WALL, z + 2, BLACK);
        for (int x = -HALF; x <= HALF; x++) {
            int u = Math.floorMod(x, 6);
            if (u == 0) { s.box(x, 1, z, x, WALL - 1, z, p.beam); continue; }
            if (u == 3) for (int h = 13; h <= 17; h++) lit(s, x, h, z, Material.WHITE_STAINED_GLASS, x, h, z + 1);
            lit(s, x, 1, z, p.glow, x, 1, z + 1);
        }
        s.box(-HALF, 10, z, HALF, 11, z, p.beam);
        s.box(-HALF, WALL - 1, z, HALF, WALL, z, p.beam);
        s.box(-HALF - 1, WALL + 1, z, HALF + 1, WALL + 12, z, Material.BARRIER);
    }

    /** The wide ring at h 6 with its bridge to the core, two stairs from the ground and one on to the upper ring. */
    private static void ring(ArenaSketch s, Paint p) {
        beam(s, -22, 22, 18, 22, RING, p);
        // the bridge to the core
        for (int z = 8; z <= 17; z++) for (int x = -2; x <= 2; x++) {
            boolean edge = Math.abs(x) == 2;
            s.set(x, RING, z, edge ? p.beam : z % 4 < 2 ? BLACK : DARK);
            if (edge) s.set(x, RING - 1, z, p.beam);
        }
        // up from the ground: outside the ring to the right, inside it to the left
        climb(s, 2, 1, 23, 25, 1, RING, p);
        s.box(8, RING, 23, 10, RING, 25, BLACK);
        s.box(8, RING, 26, 10, RING, 26, p.beam);
        climb(s, -3, 1, 15, 17, -1, RING, p);
        s.box(-9, RING, 15, -10, RING, 17, BLACK);
        // on to the upper ring, starting on the bridge
        for (int i = 0; i < 6; i++) for (int z = 15; z <= 16; z++) {
            s.stair(3 + i, RING + 1 + i, z, Material.POLISHED_BLACKSTONE_STAIRS, BlockFace.EAST, false);
            s.set(3 + i, RING + i, z, z == 16 ? p.beam : BLACK);
        }
        s.box(9, TOP, 15, 10, TOP, 16, p.beam);
        // pillars and a cross brace under the ring
        for (int sx = -1; sx <= 1; sx += 2) {
            s.box(sx * 7, 1, 19, sx * 7 + 1, RING - 1, 20, BLACK);
            for (int h = 1; h < RING; h++) lit(s, sx * 7, h, 19, h % 3 == 1 ? p.other : BLACK, sx * 7 + 1, h, 19);
        }
        for (int i = 0; i < 5; i++) {
            s.set(11 + i, 1 + i, 22, Material.BLACK_WOOL); s.set(15 - i, 1 + i, 22, Material.BLACK_WOOL);
            s.set(-11 - i, 1 + i, 18, Material.BLACK_WOOL); s.set(-15 + i, 1 + i, 18, Material.BLACK_WOOL);
        }
        // cover on the ring: low blocks and glass you see through but do not shoot through
        s.box(10, RING + 1, 20, 11, RING + 2, 21, p.beam);
        s.box(-11, RING + 1, 19, -10, RING + 1, 20, p.beam);
        s.set(-11, RING + 2, 19, p.beam);
        s.box(-7, RING + 1, 22, -3, RING + 2, 22, p.glow);
        s.box(4, RING + 1, 18, 7, RING + 1, 18, p.glow);
    }

    /** A walkway: striped black in the middle, thick coloured beams along both edges, a line of light underneath. */
    private static void beam(ArenaSketch s, int x1, int x2, int z1, int z2, int h, Paint p) {
        for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
            boolean edge = z == z1 || z == z2;
            s.set(x, h, z, edge ? p.beam : BLACK);
            if (edge) s.set(x, h - 1, z, Math.floorMod(x, 8) == 4 ? LIGHT : p.beam);
        }
        int mid = (z1 + z2) / 2;
        for (int x = x1; x <= x2; x++) if (Math.floorMod(x, 9) < 5) lit(s, x, h, mid, p.glow, x, h - 1, mid);
    }

    /** Black stairs, solid underneath, with a coloured rim. */
    private static void climb(ArenaSketch s, int x, int h, int z1, int z2, int dir, int steps, Paint p) {
        for (int i = 0; i < steps; i++) for (int z = z1; z <= z2; z++) {
            s.stair(x + dir * i, h + i, z, Material.POLISHED_BLACKSTONE_STAIRS, dir > 0 ? BlockFace.EAST : BlockFace.WEST, false);
            for (int k = 1; k < h + i; k++) s.set(x + dir * i, k, z, z == z2 && k == h + i - 1 ? p.beam : Material.BLACK_WOOL);
        }
    }

    /** The narrow ring at h 12 and its bridge to the top of the core. */
    private static void upper(ArenaSketch s, Paint p) {
        for (int x = -14; x <= 14; x++) {
            for (int z = 12; z <= 14; z++) s.set(x, TOP, z, z == 13 ? BLACK : p.beam);
            s.set(x, TOP - 1, 14, p.beam);
        }
        for (int z = 5; z <= 11; z++) for (int x = -1; x <= 1; x++) s.set(x, TOP, z, x == 0 ? BLACK : p.beam);
        s.box(12, 1, 12, 14, TOP - 1, 14, Material.BLACK_WOOL);
        for (int h = 1; h < TOP; h++) if (h % 4 != 0) lit(s, 13, h, 14, p.glow, 13, h, 13);
        s.box(-8, TOP + 1, 14, -5, TOP + 1, 14, p.glow);
        s.box(-12, TOP + 1, 12, -11, TOP + 2, 12, p.beam);
    }

    /** The corner platform with warning stripes and the nest above it. */
    private static void corner(ArenaSketch s, Paint p) {
        for (int x = 16; x <= 26; x++) for (int z = 16; z <= 26; z++) {
            boolean edge = x == 16 && z > 22 || z == 16 && x > 22 || x == 26 || z == 26;
            s.set(x, RING, z, edge || Math.floorMod(x + z, 6) < 3 ? p.beam : BLACK);
            if (edge) s.set(x, RING - 1, z, p.beam);
        }
        s.box(19, 1, 19, 21, RING - 1, 21, Material.BLACK_WOOL);
        s.box(19, RING + 1, 19, 21, TOP - 2, 21, BLACK);
        for (int h = 1; h < TOP - 1; h++) if (h != RING) for (int k = 0; k < 4; k++) if (h % 5 != 0) {
            int[] c = {k == 0 ? 19 : k == 1 ? 21 : 20, k == 2 ? 19 : k == 3 ? 21 : 20};
            lit(s, c[0], h, c[1], k < 2 ? p.glow : p.other, 20, h, 20);
        }
        s.box(18, TOP - 1, 18, 22, TOP - 1, 22, p.beam);
        s.box(18, TOP, 18, 22, TOP, 22, BLACK);
        for (int x = 18; x <= 22; x++) for (int z = 18; z <= 22; z++) if (x == 18 || x == 22 || z == 18 || z == 22) s.set(x, TOP, z, p.beam);
        s.box(22, TOP + 1, 20, 22, TOP + 2, 22, p.glow);
        s.box(20, TOP + 1, 22, 22, TOP + 2, 22, p.glow);
    }

    /** The lane along the wall: a wall of light with a light cycle in front, blocks to hide behind and the guardian or the disc above it. */
    private static void lane(ArenaSketch s, Paint p) {
        for (int x = -19; x <= -7; x++) { s.box(x, 1, 29, x, 2, 29, p.glow); s.set(x, 0, 29, LIGHT); }
        for (int z = 27; z <= 28; z++) { s.box(-19, 1, z, -19, 2, z, p.glow); s.set(-19, 0, z, LIGHT); }
        cycle(s, -6, 29, p);
        int[][] blocks = {{14, 28, 3, 1}, {16, 28, 2, 2}, {27, 14, 2, 2}, {28, 16, 2, 3}, {27, 19, 2, 1}, {29, 29, 3, 3}, {27, 29, 1, 1}, {-27, 8, 2, 2}, {4, 9, 1, 2}, {-5, 10, 1, 1}};
        for (int[] b : blocks) {
            s.box(b[0], 1, b[1], b[0] + b[2] - 1, b[3], b[1] + b[2] - 1, p.beam);
            if (b[2] > 1) s.box(b[0], b[3], b[1], b[0] + b[2] - 1, b[3], b[1] + b[2] - 1, b[3] % 2 == 0 ? BLACK : p.beam);
        }
        if (p == BLUE) guardian(s, p); else emblem(s, p);
    }

    private static void cycle(ArenaSketch s, int x, int z, Paint p) {
        for (int wheel : new int[]{x, x + 4}) { s.set(wheel, 1, z, p.glow); s.set(wheel, 2, z, BLACK); s.set(wheel, 0, z, LIGHT); }
        s.box(x + 1, 1, z, x + 3, 1, z, BLACK);
        s.stair(x + 1, 2, z, Material.POLISHED_BLACKSTONE_STAIRS, BlockFace.EAST, false);
        s.set(x + 2, 2, z, p.glow);
        s.stair(x + 3, 2, z, Material.POLISHED_BLACKSTONE_STAIRS, BlockFace.WEST, false);
    }

    /** A hovering guard on two sides: a head on a beam, with two long legs. */
    private static void guardian(ArenaSketch s, Paint p) {
        for (int sx = -1; sx <= 1; sx += 2) {
            s.box(sx * 6, 13, 27, sx * 9, 22, 30, BLACK);
            s.box(sx * 5, 12, 27, sx * 9, 12, 30, p.beam);
            s.box(sx * 4, 19, 27, sx * 5, 22, 30, BLACK);
            for (int h = 13; h <= 24; h++) lit(s, sx * 7, h, 27, p.other, sx * 7, h, 28);
        }
        s.box(-9, 23, 27, 9, 25, 30, BLACK);
        for (int x = -9; x <= 9; x++) lit(s, x, 24, 27, p.other, x, 24, 28);
        s.box(-3, 20, 27, 3, 22, 30, p.beam);
        s.box(-4, 26, 27, 4, 27, 30, p.beam);
        s.box(-2, 28, 28, 2, 28, 29, BLACK);
        for (int x = -2; x <= 2; x++) lit(s, x, 21, 27, Material.WHITE_STAINED_GLASS, x, 21, 28);
    }

    /** A disc of light against the wall on the other two sides. */
    private static void emblem(ArenaSketch s, Paint p) {
        int z = HALF + 1;
        for (int x = -8; x <= 8; x++) for (int k = -8; k <= 8; k++) {
            double d = Math.sqrt(x * x + k * k);
            if (d > 8.4) continue;
            int h = 11 + k;
            s.set(x, h, z, BLACK);
            if (d > 7.2 || d > 3.6 && d < 4.8) lit(s, x, h, z, d > 7.2 ? p.glow : p.other, x, h, z + 1);
            else if (d < 1.5) lit(s, x, h, z, Material.WHITE_STAINED_GLASS, x, h, z + 1);
        }
    }

    /** Heavy roof beams with the sky between them. */
    private static void roof(ArenaSketch s, Paint p) {
        for (int x : new int[]{-13, 13}) {
            s.box(x - 1, WALL + 1, 14, x + 1, WALL + 2, HALF, p.beam);
            s.box(x, WALL + 1, 15, x, WALL + 1, HALF, BLACK);
            for (int i = 0; i < 6; i++) s.set(x, WALL - i, HALF - 5 + i, Material.BLACK_WOOL);
        }
        s.box(-14, WALL + 1, 12, 14, WALL + 2, 14, p.beam);
        s.box(-12, WALL + 1, 13, 12, WALL + 1, 13, BLACK);
        for (int x = -10; x <= 10; x += 5) s.set(x, WALL + 1, 13, LIGHT);
    }

    // ── The core ──────────────────────────────────────────────────────────────

    /** A tower with a real beam of light in it that shoots out of the roof, between the two platforms. */
    private void core() {
        all.disc(0, RING, 0, 9.3, BLACK);
        for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) {
            double d = Math.sqrt(x * x + z * z);
            Paint p = Math.abs(x) > Math.abs(z) ? ORANGE : BLUE;
            if (d <= 9.3 && d > 8.3) { all.set(x, RING, z, p.beam); all.set(x, RING - 1, z, p.beam); }
            else if (d <= 5.6 && d > 4.6) lit(all, x, RING, z, p.glow, x, RING - 1, z);
        }
        all.disc(0, TOP, 0, 6.3, BLACK);
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
            double d = Math.sqrt(x * x + z * z);
            Paint p = Math.abs(x) > Math.abs(z) ? ORANGE : BLUE;
            if (d <= 6.3 && d > 5.3) { all.set(x, TOP, z, p.beam); all.set(x, TOP - 1, z, p.beam); }
            else if (d <= 3.3 && d > 2.4) lit(all, x, TOP, z, p.other, x, TOP - 1, z);
        }
        for (int h = 1; h < TOP; h++) {
            if (h == RING) continue;
            all.box(-2, h, -2, 2, h, 2, BLACK);
            for (int t = 0; t < 4; t++) lit(all.turn(t), 0, h, 2, t % 2 == 0 ? BLUE.glow : ORANGE.glow, 0, h, 1);
        }
        all.box(-1, -3, -1, 1, -3, 1, Material.IRON_BLOCK);
        all.set(0, -2, 0, Material.BEACON);
        all.box(0, -1, 0, 0, TOP - 1, 0, Material.LIGHT_BLUE_STAINED_GLASS);
        all.set(0, TOP, 0, Material.WHITE_STAINED_GLASS);
        // the ring of light that floats around the beam
        for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d > 9.3 || d <= 6.3) continue;
            all.set(x, WALL + 4, z, d > 8.3 || d <= 7.3 ? (Math.abs(x) > Math.abs(z) ? ORANGE.glow : BLUE.glow) : LIGHT);
        }
    }

    // ── What the game needs ───────────────────────────────────────────────────

    private void places(ArenaSketch s, int t) {
        pad(s, 12, 0, 16, 1);                                     // not right under the ring: that row would bump your head
        pad(s, 13, 0, 26, 1);
        pad(s, 6, RING, 6, 0);
        pad(s, 25, RING, 18, 0);
        pad(s, 18, RING, 25, 0);

        int[][] at = {{-25, 1, 31}, {-12, 1, 31}, {4, 1, 30}, {11, 1, 30}, {22, 1, 31}, {8, 1, 11}, {-7, 1, 12},
                {-9, 7, 21}, {8, 7, 20}, {0, 7, 20}, {24, 7, 24}, {19, 13, 20}};
        for (int[] a : at) spawns.add(s.stand(a[0], a[1], a[2]));

        powerups.put("ring" + (t + 1), plinth(s, 14, RING, 20));
        powerups.put("hoek" + (t + 1), plinth(s, 25, 0, 27));
        if (t % 2 == 0) powerups.put("top" + (t / 2 + 1), plinth(s, 4, TOP, 0));
    }

    private void pad(ArenaSketch s, int x, int floor, int z, int half) {
        for (int dx = -half; dx <= Math.max(half, 0); dx++) for (int dz = -half; dz <= half; dz++) {
            if (floor == 0 && z + dz == 17) continue;
            s.set(x + dx, floor, z + dz, PAD);
            pads.add(s.stand(x + dx, floor + 1, z + dz));
        }
    }

    private static Location plinth(ArenaSketch s, int x, int floor, int z) {
        s.set(x, floor, z, Material.WHITE_STAINED_GLASS);
        s.set(x, floor - 1, z, LIGHT);
        return s.stand(x, floor + 1, z);
    }

    /** The city around the hall: dark towers with lit edges, seen over the walls and from the camera. */
    private static void skyline(ArenaSketch s, Paint p) {
        int[][] towers = {{-30, 46, 3, 26}, {-14, 52, 4, 38}, {3, 45, 2, 18}, {17, 54, 5, 46}, {33, 47, 3, 30}, {46, 46, 4, 40}};
        for (int[] b : towers) {
            int r = b[2];
            s.box(b[0] - r, -20, b[1] - r, b[0] + r, b[3], b[1] + r, BLACK);
            for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) s.box(b[0] + sx * r, -20, b[1] + sz * r, b[0] + sx * r, b[3], b[1] + sz * r, p.beam);
            for (int h = -16; h < b[3]; h += 6) for (int x = -r + 1; x < r; x++) lit(s, b[0] + x, h, b[1] - r, p.glow, b[0] + x, h, b[1] - r + 1);
            s.box(b[0], b[3] + 1, b[1], b[0], b[3] + 5, b[1], LIGHT);
        }
    }
}
