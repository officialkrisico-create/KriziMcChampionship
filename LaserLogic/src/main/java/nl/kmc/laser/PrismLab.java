package nl.kmc.laser;

import nl.kmc.game.api.ArenaSketch;
import org.bukkit.Location;
import org.bukkit.Material;

import java.util.Random;

import static org.bukkit.Material.*;

/**
 * The arena of Laser Logic: a laboratory in space. A cannon as long as a bus shoots white light into a prism that floats over the
 * hall, and seven colours fan out over everybody's heads. Eight teams work in eight bays, each in its own colour; planets hang
 * behind the high windows.
 */
final class PrismLab {

    /** The corner of each board (11 x 9) seen from the middle: x, z. */
    static final int[][] BOARDS = {{-34, -24}, {-14, -24}, {6, -24}, {26, -24}, {-34, 16}, {-14, 16}, {6, 16}, {26, 16}};
    private static final int X = 46, Z = 32, TOP = 32;
    private static final String[] COLOUR = {"RED", "ORANGE", "YELLOW", "LIME", "LIGHT_BLUE", "BLUE", "PURPLE", "PINK"};

    private final ArenaSketch s;
    private final Random r = new Random(7);

    PrismLab(Location middle) { s = new ArenaSketch(middle); }

    private static Material of(int i, String what) { return Material.valueOf(COLOUR[Math.floorMod(i, 8)] + "_" + what); }

    ArenaSketch build() {
        for (int x = -X - 2; x <= X + 2; x++) for (int z = -Z - 2; z <= Z + 2; z++) for (int h = -3; h <= TOP + 1; h++) if (!s.block(x, h, z).isEmpty()) s.set(x, h, z, AIR);
        hall();
        for (int i = 0; i < 8; i++) bay(i);
        cannon();
        light();
        prism();
        for (int x = -45; x <= 45; x += 3) for (int z = -30; z <= 30; z += 3) if (s.block(x, 5, z).isEmpty()) s.set(x, 5, z, LIGHT);
        for (int x = -44; x <= 44; x += 4) for (int z = -30; z <= 30; z += 4) for (int h : new int[]{14, 23}) if (s.block(x, h, z).isEmpty()) s.set(x, h, z, LIGHT);
        return s;
    }

    private void hall() {
        for (int x = -X; x <= X; x++) for (int z = -Z; z <= Z; z++) {
            boolean seam = Math.floorMod(x, 10) == 0 || Math.floorMod(z, 8) == 0, lane = Math.abs(z) == 11, mid = Math.abs(z) < 11;
            s.set(x, -1, z, BLACK_CONCRETE);
            s.set(x, 0, z, lane ? SEA_LANTERN : seam ? GRAY_CONCRETE : mid ? LIGHT_GRAY_CONCRETE : WHITE_CONCRETE);
            // the roof is a window to the stars
            boolean rib = Math.floorMod(x, 23) == 0 || Math.floorMod(z, 16) == 0;
            s.set(x, TOP, z, rib ? IRON_BLOCK : r.nextInt(45) == 0 ? SEA_LANTERN : BLACK_CONCRETE);
        }
        // seven coloured lines lead over the floor from the prism to the bays
        for (int i = 0; i < 7; i++) for (int x = 6; x < X - 6; x++) s.set(x, 0, i - 3, of(i, "CONCRETE"));
        for (int side = -1; side <= 1; side += 2) {
            for (int x = -X; x <= X; x++) for (int h = 1; h < TOP; h++) {
                boolean frame = h < 12 || h > TOP - 3 || Math.floorMod(x, 23) == 0;
                s.set(x, h, side * Z, frame ? h == 11 ? SEA_LANTERN : Math.floorMod(x, 23) == 0 ? IRON_BLOCK : h % 4 == 0 ? LIGHT_GRAY_CONCRETE : WHITE_CONCRETE : r.nextInt(40) == 0 ? SEA_LANTERN : BLACK_CONCRETE);
            }
            for (int z = -Z; z <= Z; z++) for (int h = 1; h < TOP; h++) s.set(side * X, h, z, Math.floorMod(z, 8) == 0 ? IRON_BLOCK : h % 6 == 0 ? CYAN_CONCRETE : h % 2 == 0 ? GRAY_CONCRETE : LIGHT_GRAY_CONCRETE);
        }
        planet(-24, 20, -Z, 8, new Material[]{ORANGE_TERRACOTTA, YELLOW_TERRACOTTA, WHITE_TERRACOTTA, ORANGE_CONCRETE}, true);
        planet(26, 22, -Z, 5, new Material[]{BLUE_CONCRETE, LIGHT_BLUE_CONCRETE, CYAN_CONCRETE, BLUE_CONCRETE}, false);
        planet(22, 20, Z, 8, new Material[]{BLUE_CONCRETE, LIME_CONCRETE, BLUE_CONCRETE, LIGHT_BLUE_CONCRETE}, false);
        planet(-27, 22, Z, 5, new Material[]{RED_CONCRETE, RED_TERRACOTTA, ORANGE_TERRACOTTA, RED_TERRACOTTA}, true);
    }

    private void planet(int cx, int ch, int z, int size, Material[] band, boolean ring) {
        int in = z < 0 ? 1 : -1;
        for (int x = -size * 2; x <= size * 2; x++) for (int h = -size; h <= size; h++) {
            double d = Math.hypot(x, h), wave = h + Math.sin(x * 0.5) * 1.4, e = Math.hypot(x / 2.0, (h - x * 0.18) * 2.2);
            if (d <= size) s.set(cx + x, ch + h, z, band[Math.floorMod((int) Math.floor(wave / 2), band.length)]);
            if (ring && e > size * 0.72 && e < size * 0.98 && (h < x * 0.18 || d > size)) s.set(cx + x, ch + h, z + in, YELLOW_STAINED_GLASS);
        }
    }

    // ── The bays ──────────────────────────────────────────────────────────────

    private static final String[] DIGIT = {"", ".#.,##.,.#.,.#.,###", "###,..#,###,#..,###", "###,..#,.##,..#,###", "#.#,#.#,###,..#,..#", "###,#..,###,..#,###", "###,#..,###,#.#,###", "###,..#,..#,.#.,.#.", "###,#.#,###,#.#,###"};

    private void bay(int i) {
        int bx = BOARDS[i][0], bz = BOARDS[i][1], mid = bx + 4, side = bz < 0 ? -1 : 1;
        // the floor of the board with a rim in the colour of the bay
        for (int x = bx - 1; x <= bx + 11; x++) for (int z = bz - 1; z <= bz + 9; z++)
            s.set(x, 0, z, x < bx || x > bx + 10 || z < bz || z > bz + 8 ? of(i, "CONCRETE") : SMOOTH_QUARTZ);
        // low walls between the bays
        for (int x : new int[]{mid - 10, mid + 10}) for (int z = 13; z < Z; z++) {
            s.box(x, 1, side * z, x, 1, side * z, IRON_BLOCK);
            s.box(x, 2, side * z, x, 3, side * z, z == 13 ? IRON_BLOCK : LIGHT_GRAY_STAINED_GLASS);
            if (z == 13) { s.set(x, 4, side * z, IRON_BLOCK); s.set(x, 5, side * z, SEA_LANTERN); }
        }
        // against the back wall: tubes with glowing liquid, screens and the number of the bay
        for (int k = -1; k <= 1; k += 2) {
            int x = mid + k * 7;
            for (int h = 1; h <= 9; h++) s.disc(x, h, side * 29, 1.5, h == 1 || h == 9 ? IRON_BLOCK : of(i, "STAINED_GLASS"));
            s.box(x, 2, side * 29, x, 8, side * 29, SEA_LANTERN);
        }
        s.box(mid - 4, 2, side * (Z - 1), mid + 4, 9, side * (Z - 1), BLACK_CONCRETE);
        String[] rows = DIGIT[i + 1].split(",");
        for (int row = 0; row < 5; row++) for (int c = 0; c < 3; c++) if (rows[row].charAt(c) == '#') s.set(mid + (side > 0 ? 1 - c : c - 1), 8 - row, side * (Z - 1), SEA_LANTERN);
        for (int row = 0; row < 5; row++) for (int k = -1; k <= 1; k += 2) s.box(mid + k * 3, 4 + row, side * (Z - 1), mid + k * (3 + (row * 7 + i) % 2), 4 + row, side * (Z - 1), row % 2 == 0 ? of(i, "CONCRETE") : BLACK_CONCRETE);
        for (int x = mid - 4; x <= mid + 4; x++) { s.set(x, 1, side * (Z - 1), IRON_BLOCK); s.set(x, 1, side * (Z - 2), (x & 1) == 0 ? of(i, "CONCRETE") : GRAY_CONCRETE); }
    }

    // ── The light ─────────────────────────────────────────────────────────────

    private void cannon() {
        for (int x = -X + 1; x <= -20; x++) {
            int k = x + X;
            double w = k < 12 ? 5.4 : k < 18 ? 4.2 : k == 25 || k == 26 ? 3.6 : 2.6;
            boolean ring = k % 5 == 0 && k < 24;
            for (int z = -7; z <= 7; z++) for (int h = -7; h <= 7; h++) {
                double d = Math.hypot(z, h);
                if (d <= w + (ring ? 0.9 : 0) && (d > 1.3 || k < 3)) s.set(x, 14 + h, z, ring ? d > w - 0.6 ? REDSTONE_BLOCK : IRON_BLOCK : k < 12 ? d > w - 1.2 && Math.abs(h) < 2 ? ORANGE_STAINED_GLASS : LIGHT_GRAY_CONCRETE : k > 23 ? BLACK_CONCRETE : WHITE_CONCRETE);
            }
        }
        for (int side = -1; side <= 1; side += 2) for (int x = -43; x <= -35; x += 8) s.box(x, 1, side * 4, x, 10, side * 4, IRON_BLOCK);
    }

    private void light() {
        for (int x = -28; x <= -5; x++) for (int z = -1; z <= 1; z++) for (int h = 13; h <= 15; h++) s.set(x, h, z, z == 0 && h == 14 ? SEA_LANTERN : WHITE_STAINED_GLASS);
        for (int x = 3; x < X; x++) for (int i = 0; i < 7; i++) {
            double t = (x - 3) / (double) (X - 4), h = 14 + (3 - i) * (0.8 + 2.1 * t);
            int a = (int) Math.round(h - (0.4 + 0.75 * t)), b = (int) Math.round(h + 0.3 + 0.75 * t);
            for (int k = a; k <= b; k++) { s.set(x, k, 0, SEA_LANTERN); s.set(x, k, 1, of(i, "STAINED_GLASS")); s.set(x, k, -1, of(i, "STAINED_GLASS")); }
        }
        // where the colours hit the wall
        for (int z = -9; z <= 9; z++) for (int h = -10; h <= 10; h++) { double d = Math.hypot(z, h); if (d < 10.4) s.set(X - 1, 14 + h, z, d > 9 ? GOLD_BLOCK : Math.abs(z) < 3 ? s.block(X - 1, 14 + h, 0).isEmpty() ? BLACK_CONCRETE : s.block(X - 1, 14 + h, 1).getType() : BLACK_CONCRETE); }
    }

    private void prism() {
        int low = 6, high = 23;
        for (int h = low; h <= high; h++) {
            double half = 10.0 * (high - h) / (high - low);
            for (int x = -10; x <= 10; x++) for (int z = -4; z <= 4; z++) {
                if (Math.abs(x) > half + 0.4) continue;
                boolean face = Math.abs(x) > half - 1.1 || h == low, end = Math.abs(z) == 4;
                if (face && end) s.set(x, h, z, SEA_LANTERN);
                else if ((face || end) && s.block(x, h, z).isEmpty()) s.set(x, h, z, end ? LIGHT_BLUE_STAINED_GLASS : WHITE_STAINED_GLASS);
            }
        }
        // the ring that keeps it in the air
        for (int x = -13; x <= 13; x++) for (int z = -9; z <= 9; z++) { double d = Math.hypot(x / 13.0, z / 9.0); if (d <= 1 && d > 0.86) s.set(x, 28, z, (x + z & 3) == 0 ? CYAN_CONCRETE : IRON_BLOCK); }
        for (int side = -1; side <= 1; side += 2) { s.box(side * 12, 29, 0, side * 12, TOP - 1, 0, IRON_BLOCK); s.box(0, 24, side * 0, 0, 27, 0, LIGHT_BLUE_STAINED_GLASS); s.box(0, 29, side * 8, 0, TOP - 1, side * 8, IRON_BLOCK); }
    }
}
