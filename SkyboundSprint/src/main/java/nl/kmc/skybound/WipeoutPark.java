package nl.kmc.skybound;

import nl.kmc.game.api.ArenaSketch;
import org.bukkit.Location;
import org.bukkit.Material;

import java.util.Random;

import static org.bukkit.Material.*;

/**
 * The course of Skybound Sprint: an obstacle course from a television show above a huge pool of mud, between cliffs with waterfalls. East over the
 * big red balls, along the wall with the fists and over the disc with the sweepers, round the corner under the wrecking balls, back west over the
 * vanishing tiles, down the first slide and along the rings. Then through the doors, east over the rolling logs, the conveyor belt, the floor with
 * the arm of thirty blocks and the rope bridges, over the seesaw, up the climbing wall and the trampolines, and down the slide of a hundred blocks
 * to the finish. Whoever falls lands in the mud. This class builds the blocks; what moves is in {@link SkyboundSprintPlugin}.
 */
final class WipeoutPark {

    /** The middle of the way back (z); the way out is at z = 0. */
    static final int BACK = 37;
    /** The mud: its top layer, and the height below which somebody has fallen in. */
    static final int WATER = -7;
    /** The upper level on the way back. */
    static final int UP = 4;

    /** Checkpoint platforms: x from, x to, z from, z to, height of the floor. */
    static final int[][] CHECKPOINTS = {
            {-35, -27, -9, 9, 0}, {-5, 3, -9, 9, 0}, {29, 39, -9, 7, 0}, {29, 39, 31, 43, 0},
            {10, 20, 30, 44, UP}, {-21, -13, 30, 44, UP}, {-47, -39, 28, 46, 0},
            {-76, -65, 28, 46, 0}, {-76, -65, 68, 84, 0}, {-48, -41, 68, 84, 0}, {-16, -9, 68, 84, 0}, {23, 30, 68, 84, 0}, {47, 58, 68, 84, 0},
            {47, 58, 105, 116, 0}, {47, 58, 139, 150, 8}, {20, 31, 139, 150, 24}};
    static final int[] START = {-72, -58, -9, 9}, FINISH = {-94, -82, 134, 156};
    /** The third row goes east at this z; the logs and the bridges have three lanes. */
    static final int THIRD = 76;
    static final int[] LANES = {71, 76, 81};
    /** The walls with doors on the way to the third row; every wall has four doors. */
    static final int[] DOORS = {51, 57, 63};
    static final int DOORS_X = -76, LOG_X1 = -64, LOG_X2 = -48, BELT_X1 = -40, BELT_X2 = -16, BELT_Z1 = 70, BELT_Z2 = 83, ARM = 7, BRIDGE_X1 = 31, BRIDGE_X2 = 47, SEESAW_X = 53, SEESAW_Z1 = 85, SEESAW_Z2 = 105;
    /** The climbing wall: the first z of the first stone; every next one is three further and one higher. */
    static final int STONES_Z = 118, STONES = 7;
    static final int[] STONES_X = {52, 56};
    /** The trampolines: where their middles are, and how high. */
    static final double[] JUMPS_X = {43.5, 36.5}, JUMPS_Z = {140.5, 149.5};
    static final int[] JUMPS_H = {9, 17};
    static final int LAST = 100, LAST_X = 19, LAST_Z = 145;

    /** The big balls: their middle, x and z; three lanes. */
    static final double[] BALLS_OUT = {-54.5, -49.5, -44.5, -39.5}, LANES_OUT = {-5.5, 0.5, 6.5};
    /** The rings on the way back: where their ropes hang, and how high. */
    static final double[] RINGS = {-50.5, -55.5, -60.5}, LANES_BACK = {31.5, 37.5, 43.5};
    static final double RING_TOP = 8.6;
    /** The fists: where along the wall, by turns to the south and to the north. */
    static final double[] FISTS = {-23.5, -20, -16.5, -13, -9.5};
    static final int DISC = 16;
    static final double[] HAMMERS = {11.5, 16.5, 21.5, 26.5};
    /** The tiles that come and go: the first x and z of every 3x3. */
    static final int[] TILES_X = {5, 0, -5, -10}, TILES_Z = {31, 36, 41};
    static final int SLIDE_FROM = -22, SLIDE_TO = -38;

    private static final Material[] STRIPES = {RED_CONCRETE, WHITE_CONCRETE};
    private static final Material[] CROWD = {RED_WOOL, YELLOW_WOOL, LIME_WOOL, LIGHT_BLUE_WOOL, ORANGE_WOOL, MAGENTA_WOOL, WHITE_WOOL, BLUE_WOOL};

    private final ArenaSketch s;
    private final Random r = new Random(23);

    WipeoutPark(Location middle) { s = new ArenaSketch(middle); }

    ArenaSketch build() {
        empty();
        pool();
        wayOut();
        corner();
        wayBack();
        third();
        up();
        last();
        finish();
        duck(-30, 19);
        letters("KMC", -12, 19);
        stand(-60, 40, -21, -1);
        stand(-60, 40, Z2 + 3, 1);
        hippo(-12, 112);
        cliffs();
        return s;
    }

    /** Takes away what was there before; whole sections of air are skipped. */
    private void empty() {
        Location a = s.at(X1 - 30, -34, Z1 - 44), b = s.at(X2 + 30, 58, Z2 + 44);
        var w = s.world();
        for (int cx = a.getBlockX() >> 4; cx <= b.getBlockX() >> 4; cx++) for (int cz = a.getBlockZ() >> 4; cz <= b.getBlockZ() >> 4; cz++) {
            var snap = w.getChunkAt(cx, cz).getChunkSnapshot(false, false, false);
            for (int y = a.getBlockY(); y <= b.getBlockY(); y++) {
                if (snap.isSectionEmpty((y - w.getMinHeight()) >> 4)) { y |= 15; continue; }
                for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) if (!snap.getBlockType(x, y, z).isAir()) w.getBlockAt((cx << 4) + x, y, (cz << 4) + z).setType(AIR, false);
            }
        }
    }

    /** The height of the last slide, {@code k} blocks from its top. */
    static int drop(int k) { return 23 - k * 23 / (LAST - 1); }
    /** The middle of the last slide there: it winds. */
    static int bend(int k) { return LAST_Z + (int) Math.round(4 * Math.sin(k * 2 * Math.PI / 50)); }

    static int slide(int x) { return Math.max(0, 3 - (SLIDE_FROM - x) / 4); }

    // ── The mud ───────────────────────────────────────────────────────────────

    private static final int X1 = -106, X2 = 68, Z1 = -18, Z2 = 164;
    private static final Material[] MUDDY = {MUD, MUD, MUD, MUD, PACKED_MUD, MUD, MUD, BROWN_CONCRETE_POWDER, MUD, MUD};

    private void pool() {
        for (int x = X1; x <= X2; x++) for (int z = Z1; z <= Z2; z++) {
            boolean rim = x == X1 || x == X2 || z == Z1 || z == Z2;
            if (rim) { s.box(x, WATER - 3, z, x, WATER + 1, z, Math.floorMod(x + z, 6) < 3 ? BLUE_CONCRETE : WHITE_CONCRETE); continue; }
            double swirl = Math.sin(x * 0.21 + Math.sin(z * 0.13) * 2) + Math.cos(z * 0.24 + Math.sin(x * 0.11) * 2);      // wide swirls of dry and wet mud
            s.set(x, WATER - 1, z, PACKED_MUD);
            s.set(x, WATER, z, swirl > 1.45 ? PACKED_MUD : MUDDY[r.nextInt(MUDDY.length)]);
        }
    }

    /** A soft floor with a coloured edge on striped legs in the water. */
    private void deck(int x1, int x2, int z1, int z2, int h, Material floor, Material edge) {
        for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
            boolean e = x == x1 || x == x2 || z == z1 || z == z2;
            s.set(x, h, z, e ? edge : floor);
            s.set(x, h - 1, z, e ? WHITE_CONCRETE : edge);
        }
        for (int x : new int[]{x1 + 1, x2 - 1}) for (int z : new int[]{z1 + 1, z2 - 1}) leg(x, z, h - 2);
    }

    private void leg(int x, int z, int top) { for (int h = WATER - 2; h <= top; h++) s.set(x, h, z, STRIPES[Math.floorMod(h, 4) / 2]); }

    /** The foot of a ball, far below where anybody comes. */
    private void foot(double x, double z) {
        int a = (int) Math.floor(x), b = (int) Math.floor(z);
        s.box(a, WATER - 2, b, a, -4, b, WHITE_CONCRETE);
        s.hoop(a, WATER, b, 1.6, 1.2, YELLOW_CONCRETE);
    }

    private void arch(int x, int z1, int z2, int h, int high, Material m) {
        for (int z : new int[]{z1, z2}) for (int k = h + 1; k <= h + high; k++) s.set(x, k, z, STRIPES[Math.floorMod(k, 4) / 2]);
        for (int z = z1; z <= z2; z++) { s.set(x, h + high, z, m); s.set(x, h + high + 1, z, Math.floorMod(z, 3) == 0 ? SEA_LANTERN : m); }
        for (int z : new int[]{z1, z2}) s.blob(x, h + high + 2, z, 1.2, 1.2, 1.2, YELLOW_CONCRETE);
    }

    // ── The way out ───────────────────────────────────────────────────────────

    private void wayOut() {
        deck(START[0], START[1], START[2], START[3], 0, LIGHT_BLUE_CONCRETE, YELLOW_CONCRETE);
        for (int z = START[2]; z <= START[3]; z++) for (int x = START[1] - 1; x <= START[1]; x++) s.set(x, 0, z, (x + z & 1) == 0 ? WHITE_CONCRETE : BLACK_CONCRETE);
        arch(START[1] - 2, START[2], START[3], 0, 8, LIME_CONCRETE);
        for (double x : BALLS_OUT) for (double z : LANES_OUT) foot(x, z);
        checkpoint(0, YELLOW_CONCRETE);

        // the wall with the fists: a ledge on both sides, and a way over the top for whoever dares
        s.box(-26, -1, -1, -6, UP, 1, YELLOW_CONCRETE);
        for (int side = -1; side <= 1; side += 2) {
            s.box(-26, 0, side * 2, -6, 0, side * 4, WHITE_CONCRETE);
            s.box(-26, -1, side * 2, -6, -1, side * 4, ORANGE_CONCRETE);
            for (int x = -26; x <= -6; x += 5) leg(x, side * 3, -2);
            for (int x = -26; x <= -6; x++) s.set(x, UP - 1, side, Math.floorMod(x, 4) < 2 ? ORANGE_CONCRETE : YELLOW_CONCRETE);
        }
        for (int i = 0; i < FISTS.length; i++) {
            int x = (int) Math.floor(FISTS[i]), side = i % 2 == 0 ? 1 : -1;
            for (int a = -1; a <= 1; a++) for (int h = 1; h <= 3; h++) s.set(x + a, h, side, a == 0 && h == 2 ? RED_CONCRETE : BLACK_CONCRETE);
        }
        s.box(-26, UP, 0, -6, UP, 0, LIME_CONCRETE);
        s.set(-28, 0, 0, PURPLE_GLAZED_TERRACOTTA);
        checkpoint(1, ORANGE_CONCRETE);

        for (int ring = 10; ring > 0; ring--) s.disc(DISC, 0, 0, ring + 0.3, ring % 4 < 2 ? RED_CONCRETE : WHITE_CONCRETE);
        s.disc(DISC, -1, 0, 9.3, BLUE_CONCRETE);
        s.disc(DISC, -2, 0, 5.3, BLUE_CONCRETE);
        for (int h = WATER - 2; h <= -3; h++) s.disc(DISC, h, 0, 2.3, STRIPES[Math.floorMod(h, 4) / 2]);
        s.box(DISC - 1, 1, -1, DISC + 1, 1, 1, GOLD_BLOCK);                                              // the bonus: climb on the hub
        checkpoint(2, LIGHT_BLUE_CONCRETE);
    }

    private void corner() {
        for (int z = 8; z <= 30; z++) for (int x = 33; x <= 35; x++) { s.set(x, 0, z, x == 34 ? WHITE_CONCRETE : LIME_CONCRETE); s.set(x, -1, z, GREEN_CONCRETE); }
        for (int z = 9; z <= 29; z += 5) leg(34, z, -2);
        for (double at : HAMMERS) {                                                                       // a gate for every wrecking ball
            int z = (int) Math.floor(at);
            for (int x : new int[]{24, 44}) for (int h = WATER - 2; h <= 11; h++) s.set(x, h, z, Math.floorMod(h, 4) < 2 ? YELLOW_CONCRETE : BLACK_CONCRETE);
            for (int x = 24; x <= 44; x++) s.set(x, 12, z, Math.floorMod(x, 4) < 2 ? YELLOW_CONCRETE : BLACK_CONCRETE);
            s.set(34, 11, z, POLISHED_BLACKSTONE);
        }
        checkpoint(3, LIME_CONCRETE);
        for (int z = BACK - 2; z <= BACK + 2; z += 2) s.set(30, 0, z, PURPLE_GLAZED_TERRACOTTA);
    }

    // ── The way back ──────────────────────────────────────────────────────────

    private void wayBack() {
        checkpoint(4, PURPLE_CONCRETE);
        Material[] lanes = {MAGENTA_CONCRETE, YELLOW_CONCRETE, LIGHT_BLUE_CONCRETE};
        for (int x : TILES_X) for (int i = 0; i < TILES_Z.length; i++) { s.box(x, UP, TILES_Z[i], x + 2, UP, TILES_Z[i] + 2, lanes[i]); s.set(x + 1, UP, TILES_Z[i] + 1, WHITE_CONCRETE); }
        for (int x = 8; x >= -12; x -= 4) { leg(x, 47, UP - 1); s.set(x, UP, 47, GOLD_BLOCK); }            // the short way: single posts
        checkpoint(5, MAGENTA_CONCRETE);

        for (int x = SLIDE_FROM; x >= SLIDE_TO; x--) {
            int h = slide(x);
            for (int z = 32; z <= 42; z++) { s.set(x, h, z, z == 32 || z == 42 ? WHITE_CONCRETE : BLUE_ICE); s.set(x, h - 1, z, LIGHT_BLUE_CONCRETE); }
            if (Math.floorMod(x, 5) == 0) { leg(x, 32, h - 2); leg(x, 42, h - 2); }
        }
        deck(-32, -29, 46, 49, 1, GOLD_BLOCK, YELLOW_CONCRETE);                                            // the bonus beside the slide
        checkpoint(6, ORANGE_CONCRETE);
        for (double at : RINGS) {                                                                          // a gate for every row of rings
            int x = (int) Math.floor(at);
            for (int z : new int[]{27, 48}) for (int h = WATER + 1; h <= 8; h++) s.set(x, h, z, STRIPES[Math.floorMod(h, 4) / 2]);
            for (int z = 27; z <= 48; z++) s.set(x, 9, z, Math.floorMod(z, 4) < 2 ? RED_CONCRETE : WHITE_CONCRETE);
            for (double z : LANES_BACK) s.set(x, 8, (int) Math.floor(z), GOLD_BLOCK);
        }
        checkpoint(7, RED_CONCRETE);
    }

    // ── The third row: doors, logs, belt, arm, bridges ────────────────────────

    private void third() {
        Material[] house = {MAGENTA_CONCRETE, LIGHT_BLUE_CONCRETE, LIME_CONCRETE};
        deck(DOORS_X, DOORS_X + 11, 47, 67, 0, WHITE_CONCRETE, MAGENTA_CONCRETE);
        for (int i = 0; i < DOORS.length; i++) for (int x = DOORS_X; x < DOORS_X + 12; x++) {
            boolean post = Math.floorMod(x - DOORS_X, 3) == 2;
            if (post) s.box(x, 1, DOORS[i], x, 3, DOORS[i], house[i]);
            s.box(x, 4, DOORS[i], x, 5, DOORS[i], house[i]);
            s.set(x, 6, DOORS[i], post ? SEA_LANTERN : WHITE_CONCRETE);
        }
        checkpoint(8, MAGENTA_CONCRETE);

        for (int z : LANES) for (int x : new int[]{LOG_X1, LOG_X2 - 1}) { leg(x, z, -5); s.box(x, -4, z - 2, x, -4, z + 2, YELLOW_CONCRETE); }
        checkpoint(9, YELLOW_CONCRETE);

        for (int x = BELT_X1; x < BELT_X2; x++) for (int z = BELT_Z1 - 1; z <= BELT_Z2; z++) {
            boolean rail = z == BELT_Z1 - 1 || z == BELT_Z2;
            s.set(x, 0, z, rail ? YELLOW_CONCRETE : GRAY_CONCRETE);
            s.set(x, -1, z, rail ? BLACK_CONCRETE : LIGHT_GRAY_CONCRETE);
            if (rail && Math.floorMod(x, 4) == 0) leg(x, z, -2);
        }
        for (int x : new int[]{BELT_X1, BELT_X2 - 1}) for (int z : new int[]{BELT_Z1 - 1, BELT_Z2}) s.box(x, 1, z, x, 2, z, REDSTONE_BLOCK);
        checkpoint(10, ORANGE_CONCRETE);

        for (int ring = 15; ring > 0; ring--) s.disc(ARM, 0, THIRD, ring + 0.3, ring % 5 < 2 ? BLUE_CONCRETE : ring % 5 == 2 ? WHITE_CONCRETE : LIGHT_BLUE_CONCRETE);
        s.disc(ARM, -1, THIRD, 14.3, BLUE_CONCRETE);
        s.disc(ARM, -2, THIRD, 9.3, BLUE_CONCRETE);
        for (int h = WATER - 2; h <= -3; h++) s.disc(ARM, h, THIRD, 3.3, STRIPES[Math.floorMod(h, 4) / 2]);
        s.box(ARM, 1, THIRD, ARM, 3, THIRD, GOLD_BLOCK);
        s.set(ARM, 4, THIRD, SEA_LANTERN);
        checkpoint(11, LIGHT_BLUE_CONCRETE);

        for (int z : LANES) for (int x : new int[]{BRIDGE_X1 - 1, BRIDGE_X2}) for (int side = -2; side <= 2; side += 4) {
            s.box(x, 1, z + side, x, 3, z + side, STRIPPED_DARK_OAK_WOOD);
            s.set(x, 4, z + side, SEA_LANTERN);
        }
        checkpoint(12, LIME_CONCRETE);
    }

    // ── Up: the seesaw, the climbing wall and the trampolines ─────────────────

    private void up() {
        int mid = (SEESAW_Z1 + SEESAW_Z2) / 2;
        for (int h = WATER; h <= -1; h++) s.box(SEESAW_X - 1 + h / 3, h, mid - 2, SEESAW_X + 1 - h / 3, h, mid + 1, Math.floorMod(h, 2) == 0 ? RED_CONCRETE : WHITE_CONCRETE);
        checkpoint(13, PURPLE_CONCRETE);

        Material[] rock = {STONE, ANDESITE, COBBLESTONE, STONE, MOSSY_COBBLESTONE};
        for (int z = STONES_Z - 1; z < CHECKPOINTS[14][2]; z++) for (int x : new int[]{55, 59}) for (int h = WATER; h <= 11 + Math.floorMod(z * 7, 3); h++) s.set(x, h, z, rock[r.nextInt(rock.length)]);
        checkpoint(14, LIME_CONCRETE);
        checkpoint(15, RED_CONCRETE);
        for (int i = 0; i < JUMPS_X.length; i++) for (int k = 0; k < 4; k++) leg((int) Math.floor(JUMPS_X[i]), (int) Math.floor(JUMPS_Z[0] + k * 3), JUMPS_H[i] - 3);
        for (int h = WATER; h < 22; h += 6) for (int x = CHECKPOINTS[15][0] + 1; x < CHECKPOINTS[15][1]; x++) for (int z : new int[]{CHECKPOINTS[15][2] + 1, CHECKPOINTS[15][3] - 1}) s.set(x, h + 5, z, YELLOW_CONCRETE);
    }

    // ── Down: a slide of a hundred blocks ─────────────────────────────────────

    private void last() {
        Material[] side = {RED_CONCRETE, ORANGE_CONCRETE, YELLOW_CONCRETE, LIME_CONCRETE, LIGHT_BLUE_CONCRETE, PURPLE_CONCRETE};
        for (int k = 0; k < LAST; k++) {
            int x = LAST_X - k, h = drop(k), mid = bend(k);
            Material m = side[k / 5 % side.length];
            for (int z = mid - 5; z <= mid + 5; z++) {
                boolean edge = Math.abs(z - mid) == 5;
                s.set(x, h - 1, z, LIGHT_BLUE_CONCRETE);
                if (edge) s.box(x, h, z, x, h + 2, z, m); else s.set(x, h, z, Math.floorMod(z - mid, 4) == 0 ? WHITE_CONCRETE : BLUE_ICE);
            }
            if (k % 12 == 6) { leg(x, mid - 5, h - 2); leg(x, mid + 5, h - 2); }
            if (k % 25 == 12) {                                                                            // an arch of lights across it
                for (int a = -6; a <= 6; a++) s.set(x, h + 5 + (int) Math.round(Math.sqrt(36 - a * a) * 0.6), mid + a, a % 2 == 0 ? SEA_LANTERN : m);
                for (int e : new int[]{-6, 6}) s.box(x, h - 1, mid + e, x, h + 5, mid + e, m);
            }
        }
    }

    private void checkpoint(int i, Material color) {
        int[] c = CHECKPOINTS[i];
        deck(c[0], c[1], c[2], c[3], c[4], WHITE_CONCRETE, color);
        int cx = Math.floorDiv(c[0] + c[1], 2), cz = Math.floorDiv(c[2] + c[3], 2);
        s.hoop(cx, c[4], cz, 3.3, 1, color);
        for (int side = 0; side < 2; side++) {                                                             // two tubes full of confetti on opposite corners
            int x = c[side], z = c[2 + side];
            s.set(x, c[4] + 1, z, BLACK_CONCRETE);
            s.set(x, c[4] + 2, z, color);
        }
        if (i == 7 || i == 12) return;                                                                     // here people come from the side
        boolean along = i == 2 || i == 3 || i == 13;                                                                 // round the corner people walk along z
        for (int side = -1; side <= 1; side += 2) {                                                        // flags on the corners, out of the way
            int x = along ? side < 0 ? c[0] : c[1] : cx, z = along ? cz : side < 0 ? c[2] : c[3];
            s.box(x, c[4] + 1, z, x, c[4] + 5, z, WHITE_CONCRETE);
            s.box(x, c[4] + 4, z, x + (along ? 0 : 2), c[4] + 5, z + (along ? 2 : 0), color);
            s.set(x, c[4] + 6, z, SEA_LANTERN);
        }
    }

    private void finish() {
        deck(FINISH[0], FINISH[1], FINISH[2], FINISH[3], 0, GOLD_BLOCK, YELLOW_CONCRETE);
        for (int z = FINISH[2]; z <= FINISH[3]; z++) for (int x = FINISH[1] - 1; x <= FINISH[1]; x++) s.set(x, 0, z, (x + z & 1) == 0 ? WHITE_CONCRETE : BLACK_CONCRETE);
        arch(FINISH[1] - 2, FINISH[2], FINISH[3], 0, 9, RED_CONCRETE);
        // a cup as high as a house behind the line
        int x = FINISH[0] - 1, z = LAST_Z;
        s.box(x - 3, -1, z - 4, x, 1, z + 4, RED_CONCRETE);
        s.box(x - 2, 2, z - 1, x - 1, 5, z + 1, GOLD_BLOCK);
        for (int h = 0; h <= 8; h++) s.disc(x - 2, 6 + h, z, 1.6 + Math.sqrt(h) * 1.45, h == 7 ? YELLOW_CONCRETE : GOLD_BLOCK);
        for (int side = -1; side <= 1; side += 2) { s.box(x - 2, 8, z + side * 6, x - 2, 8, z + side * 8, GOLD_BLOCK); s.box(x - 2, 9, z + side * 8, x - 2, 12, z + side * 8, GOLD_BLOCK); s.box(x - 2, 13, z + side * 6, x - 2, 13, z + side * 8, GOLD_BLOCK); }
    }

    // ── Around it ─────────────────────────────────────────────────────────────

    /** A rubber duck of twenty blocks that floats between the way out and the way back. */
    private void duck(int x, int z) {
        s.blob(x, WATER + 4, z, 10, 6, 7, YELLOW_CONCRETE);
        s.blob(x - 9, WATER + 8, z, 3.5, 2.5, 3, YELLOW_CONCRETE);                                         // the tail
        s.blob(x + 6, WATER + 13, z, 5.5, 5.5, 5.5, YELLOW_CONCRETE);
        s.blob(x + 12, WATER + 12, z, 3, 1.2, 2.6, ORANGE_CONCRETE);
        for (int side = -1; side <= 1; side += 2) {
            s.blob(x + 9.5, WATER + 15, z + side * 3.5, 1.4, 1.6, 1.2, WHITE_CONCRETE);
            s.blob(x + 10.4, WATER + 15, z + side * 3.9, 0.8, 1, 0.8, BLACK_CONCRETE);
            s.blob(x - 1, WATER + 5, z + side * 6.5, 5, 2.6, 1.5, ORANGE_CONCRETE);                        // the wings
        }
    }

    private static final String[][] LETTERS = {
            {"X...X", "X..X.", "X.X..", "XX...", "X.X..", "X..X.", "X...X"}, {"X...X", "XX.XX", "X.X.X", "X.X.X", "X...X", "X...X", "X...X"}, {".XXXX", "X....", "X....", "X....", "X....", "X....", ".XXXX"}};

    /** Three letters on a raft, to be read from the stand on the north side; every dot is 2x2. */
    private void letters(String word, int x0, int z) {
        s.box(x0 - 2, WATER, z - 2, x0 + 37, WATER + 1, z + 2, WHITE_CONCRETE);
        Material[] color = {RED_CONCRETE, YELLOW_CONCRETE, LIGHT_BLUE_CONCRETE};
        for (int i = 0; i < word.length(); i++) for (int row = 0; row < 7; row++) for (int col = 0; col < 5; col++) {
            if (LETTERS[i][row].charAt(col) != 'X') continue;
            int x = x0 + (word.length() - 1 - i) * 12 + (4 - col) * 2, h = WATER + 2 + (6 - row) * 2;         // north looks at it from the other side
            s.box(x, h, z - 1, x + 1, h + 1, z - 1, color[i]);
            s.box(x, h, z, x + 1, h + 1, z + 1, BLUE_CONCRETE);
        }
    }

    /** A stand full of people along one side, with a roof and lamps. */
    private void stand(int x1, int x2, int z, int out) {
        for (int row = 0; row < 9; row++) for (int x = x1; x <= x2; x++) {
            int zz = z + out * row, h = WATER + 3 + row;
            boolean stairs = Math.floorMod(x, 17) < 2;
            s.box(x, WATER, zz, x, h, zz, stairs ? LIGHT_GRAY_CONCRETE : row % 2 == 0 ? WHITE_CONCRETE : LIGHT_BLUE_CONCRETE);
            if (!stairs && r.nextInt(10) < 7) {                                                            // somebody in the audience: a shirt and a head
                s.set(x, h + 1, zz, CROWD[r.nextInt(CROWD.length)]);
                if (row % 2 == 0) s.set(x, h + 2, zz, r.nextBoolean() ? STRIPPED_BIRCH_WOOD : r.nextBoolean() ? BROWN_TERRACOTTA : PINK_TERRACOTTA);
            }
        }
        int back = z + out * 9;
        for (int x = x1; x <= x2; x += 20) s.box(x, WATER, back, x, 13, back, WHITE_CONCRETE);
        for (int row = -1; row <= 9; row++) for (int x = x1 - 1; x <= x2 + 1; x++) s.set(x, 13 + (9 - row) / 4, z + out * row, Math.floorMod(x, 8) < 4 ? RED_CONCRETE : WHITE_CONCRETE);
        for (int x = x1 + 5; x <= x2; x += 10) s.set(x, 14, z, SEA_LANTERN);
    }

    /** A hippo that lies in the mud with its mouth wide open. */
    private void hippo(int x, int z) {
        s.blob(x - 10, WATER + 3, z, 17, 9, 11, PURPLE_TERRACOTTA);
        s.blob(x - 10, WATER - 1, z, 18, 4, 12, MUD);
        s.blob(x + 9, WATER + 5, z, 8, 7, 8, PURPLE_TERRACOTTA);
        s.blob(x + 19, WATER + 2, z, 9, 3, 8, PURPLE_TERRACOTTA);                                            // the lower jaw
        s.blob(x + 19, WATER + 4, z, 7.5, 1.3, 6.5, PINK_CONCRETE);
        for (int k = 0; k <= 10; k++) {                                                                    // the upper jaw stands up
            s.blob(x + 12 + k * 0.75, WATER + 9 + k * 1.1, z, 3.5, 3, 7.5, PURPLE_TERRACOTTA);
            s.blob(x + 14.6 + k * 0.75, WATER + 8 + k * 1.1, z, 1.6, 1.6, 5.5, PINK_CONCRETE);
        }
        for (int side = -1; side <= 1; side += 2) {
            s.box(x + 24, WATER + 4, z + side * 4, x + 25, WATER + 7, z + side * 4 + side, WHITE_CONCRETE);    // teeth
            s.box(x + 22, WATER + 14, z + side * 4, x + 22, WATER + 17, z + side * 4 + side, WHITE_CONCRETE);
            s.blob(x + 8, WATER + 14, z + side * 5, 2, 2.2, 2, PURPLE_TERRACOTTA);                              // eyes and ears
            s.blob(x + 9.2, WATER + 14.6, z + side * 5.6, 1.2, 1.3, 1.2, WHITE_CONCRETE);
            s.blob(x + 10.2, WATER + 14.8, z + side * 5.8, 0.7, 0.8, 0.7, BLACK_CONCRETE);
            s.blob(x + 3, WATER + 13, z + side * 6, 1, 2.4, 1.6, PINK_CONCRETE);
        }
    }

    /** Where a waterfall comes down: the side (-1 = west, 1 = east) and its z. */
    private static final int[][] FALLS = {{-1, 18}, {-1, 62}, {-1, 112}, {1, 12}, {1, 56}, {1, 104}, {1, 146}};

    /** High rocks all around with grass on top, and water that falls off them into the mud. */
    private void cliffs() {
        Material[] rock = {STONE, STONE, ANDESITE, STONE, COBBLESTONE, TUFF, MOSSY_COBBLESTONE};
        int wide = 24;
        for (int x = X1 - wide; x <= X2 + wide; x++) for (int z = Z1 - 14 - wide; z <= Z2 + 14 + wide; z++) {
            int dx = Math.max(0, Math.max(X1 - x, x - X2)), dz = Math.max(0, Math.max(Z1 - 14 - z, z - Z2 - 14));      // the stands fit in front of the rocks
            if (dx == 0 && dz == 0) {
                if (z < Z1 || z > Z2) s.box(x, WATER - 2, z, x, WATER, z, z < Z1 && r.nextInt(5) == 0 ? COARSE_DIRT : PACKED_MUD);
                continue;
            }
            double far = Math.hypot(dx, dz);
            if (far > wide + Math.sin(x * 0.3) + Math.cos(z * 0.3)) continue;
            int high = WATER + 1 + (int) cliff(x, z, far);
            boolean water = false;
            for (int[] w : FALLS) {
                if ((w[0] < 0 ? X1 - x : x - X2) <= 0 || Math.abs(z - w[1]) > 4) continue;
                high = Math.max(high, WATER + 26);
                if (Math.abs(z - w[1]) <= 2) { high = WATER + 25; water = true; }
            }
            if (water && dx == 1) {                                                                        // the falling water itself
                for (int h = WATER + 1; h <= WATER + 25; h++) s.set(x, h, z, Material.WATER);
                s.set(x, WATER, z, STONE);
                continue;
            }
            boolean rim = far < 3 || far > wide - 3;
            int from = rim ? WATER - 6 : Math.max(WATER - 6, high - 7);                                       // hollow inside: nobody sees it
            for (int h = from; h < high; h++) s.set(x, h, z, rock[r.nextInt(rock.length)]);
            s.set(x, high, z, water ? Material.WATER : high > WATER + 6 ? GRASS_BLOCK : rock[r.nextInt(rock.length)]);
            if (!water && high > WATER + 6 && r.nextInt(16) == 0) s.set(x, high + 1, z, r.nextInt(3) == 0 ? OAK_LEAVES : SHORT_GRASS);
        }
        int[][] trees = {{X1 - 12, 0}, {X1 - 14, 40}, {X1 - 11, 88}, {X1 - 13, 140}, {X2 + 12, -6}, {X2 + 14, 34}, {X2 + 11, 80}, {X2 + 13, 126}, {-70, Z1 - 26}, {20, Z1 - 24}, {-50, Z2 + 26}, {36, Z2 + 25}};
        for (int[] t : trees) {
            int dx = Math.max(0, Math.max(X1 - t[0], t[0] - X2)), dz = Math.max(0, Math.max(Z1 - 14 - t[1], t[1] - Z2 - 14));
            palm(t[0], t[1], WATER + 1 + (int) cliff(t[0], t[1], Math.hypot(dx, dz)));
        }
    }

    /** How high the rocks are above the mud: steep at the front, with peaks. */
    private static double cliff(int x, int z, double far) {
        double up = Math.min(1, far / 7);
        return up * up * (3 - 2 * up) * (19 + 7 * Math.sin(x * 0.07 + z * 0.05) + 4 * Math.cos(z * 0.13 - x * 0.04)) + 2 * Math.sin(x * 0.5) * Math.cos(z * 0.45) * up + 2;
    }

    private void palm(int x, int z, int ground) {
        double lean = r.nextDouble() * Math.PI * 2;
        int high = 9 + r.nextInt(4), px = x, pz = z;
        for (int k = 1; k <= high; k++) {
            double bend = k * k / (double) (high * high) * 3;
            px = (int) Math.round(x + Math.cos(lean) * bend);
            pz = (int) Math.round(z + Math.sin(lean) * bend);
            s.set(px, ground + k, pz, STRIPPED_JUNGLE_WOOD);
        }
        for (int a = 0; a < 8; a++) for (int k = 1; k <= 5; k++) {
            double an = a * Math.PI / 4 + 0.2;
            s.set((int) Math.round(px + Math.cos(an) * k), ground + high + 1 - k * k / 9, (int) Math.round(pz + Math.sin(an) * k), JUNGLE_LEAVES);
        }
        s.set(px, ground + high + 1, pz, JUNGLE_LEAVES);
        s.set(px + 1, ground + high, pz, BROWN_TERRACOTTA);
    }
}
