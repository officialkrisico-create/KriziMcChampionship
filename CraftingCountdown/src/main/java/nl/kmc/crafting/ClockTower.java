package nl.kmc.crafting;

import nl.kmc.game.api.ArenaSketch;
import org.bukkit.Location;
import org.bukkit.Material;

import java.util.Random;

import static org.bukkit.Material.*;

/**
 * The arena of Crafting Countdown: inside a clock tower. The floor is the face of a giant clock with a pile at every hour, the
 * eight counters stand between the hours with the plot of a workshop behind each, and wheels as high as a house turn on the walls and lie under the glass in the
 * middle. The big bell hangs over it all.
 */
final class ClockTower {

    static final int PILES = 16, STALLS = 23;
    private static final int WALL = 46, LOW = -15, TOP = 42;

    private final ArenaSketch s;
    private final Random r = new Random(12);

    ClockTower(Location middle) { s = new ArenaSketch(middle); }

    /** The place of hour 1 to 12 (12 lies in the north, as on a map). */
    static int[] hour(int n, double far) { double a = Math.PI * 2 * n / 12; return new int[]{(int) Math.round(Math.sin(a) * far), (int) Math.round(-Math.cos(a) * far)}; }

    /** The place of stall 0 to 7. */
    static int[] stall(int n, double far) { double a = Math.PI * 2 * (n + 0.5) / 8; return new int[]{(int) Math.round(Math.sin(a) * far), (int) Math.round(-Math.cos(a) * far)}; }

    ArenaSketch build() {
        s.clear(WALL + 2, LOW - 1, TOP + 1);
        tower();
        under();
        face();
        for (int i = 0; i < 8; i++) stall(i);
        bell();
        for (int side = -1; side <= 1; side += 2) { weight(side * 39, -39); weight(side * 39, 39); }
        for (int x = -33; x <= 33; x += 3) for (int z = -33; z <= 33; z += 3) if (Math.hypot(x, z) < 35 && s.block(x, 5, z).isEmpty()) s.set(x, 5, z, LIGHT);
        for (int x = -42; x <= 42; x += 7) for (int z = -42; z <= 42; z += 7) for (int h = LOW + 4; h < TOP; h += 7) if ((h > 6 || Math.hypot(x, z) > 38) && s.block(x, h, z).isEmpty()) s.set(x, h, z, LIGHT);
        return s;
    }

    // ── The clock face ────────────────────────────────────────────────────────

    private void face() {
        for (int x = -37; x <= 37; x++) for (int z = -37; z <= 37; z++) {
            double d = Math.hypot(x, z);
            if (d > 36.4) continue;
            double minute = (Math.atan2(x, -z) / (Math.PI * 2) * 60 + 60) % 60, off = Math.abs(minute - Math.round(minute)) * Math.PI * 2 / 60 * d;
            boolean big = Math.round(minute) % 5 == 0;
            Material m = d <= 3.2 ? GOLD_BLOCK
                    : d < 10.5 ? (int) d == 6 ? QUARTZ_BLOCK : LIGHT_GRAY_STAINED_GLASS
                    : d < 11.5 ? GOLD_BLOCK
                    : d < 27 ? d > 25 && off < (big ? 1.1 : 0.55) ? BLACK_CONCRETE : (int) (d / 2) % 2 == 0 ? SMOOTH_QUARTZ : WHITE_CONCRETE
                    : d < 28 ? GOLD_BLOCK
                    : d < 34.4 ? DARK_OAK_PLANKS : d < 35.4 ? GOLD_BLOCK : POLISHED_BLACKSTONE;
            s.set(x, 0, z, m);
            if (d > 35.4) { s.set(x, 1, z, POLISHED_BLACKSTONE_BRICKS); s.set(x, 2, z, IRON_BARS); s.set(x, 3, z, IRON_BARS); }
            if (d > 34.4) s.box(x, -4, z, x, -1, z, d > 35.4 ? POLISHED_BLACKSTONE : CUT_COPPER);
        }
        hand(-Math.PI / 6 * 0.4, 9, 1.3);                                     // five to twelve
        hand(-Math.PI / 6, 11, 0.8);
        for (int n = 1; n <= 12; n++) number(n);
    }

    private void hand(double a, double far, double wide) {
        for (double d = -2; d <= far; d += 0.3) for (double o = -wide; o <= wide; o += 0.3)
            if (Math.abs(o) <= wide * Math.min(1, (far - d) / 2.5)) s.set((int) Math.round(Math.sin(a) * d + Math.cos(a) * o), 0, (int) Math.round(-Math.cos(a) * d + Math.sin(a) * o), BLACK_CONCRETE);
        s.disc(0, 0, 0, 1.5, GOLD_BLOCK);
    }

    private static final String[] DIGIT = {"###,#.#,#.#,#.#,###", ".#.,##.,.#.,.#.,###", "###,..#,###,#..,###", "###,..#,.##,..#,###", "#.#,#.#,###,..#,..#", "###,#..,###,..#,###", "###,#..,###,#.#,###", "###,..#,..#,.#.,.#.", "###,#.#,###,#.#,###", "###,#.#,###,..#,###"};

    private void number(int n) {
        int[] at = hour(n, 31);
        String t = String.valueOf(n);
        int left = at[0] - (t.length() * 4 - 1) / 2;
        for (int k = 0; k < t.length(); k++) {
            String[] rows = DIGIT[t.charAt(k) - '0'].split(",");
            for (int row = 0; row < 5; row++) for (int c = 0; c < 3; c++) if (rows[row].charAt(c) == '#') s.set(left + k * 4 + c, 0, at[1] - 2 + row, OCHRE_FROGLIGHT);
        }
    }

    // ── The stalls ────────────────────────────────────────────────────────────

    private void stall(int i) {
        int[] at = stall(i, STALLS);
        Material a = new Material[]{RED_WOOL, ORANGE_WOOL, YELLOW_WOOL, LIME_WOOL, LIGHT_BLUE_WOOL, BLUE_WOOL, PURPLE_WOOL, PINK_WOOL}[i];
        // the workshop itself is not of blocks: it is built during the game
        Plot plot = plot(i);
        for (int x = -8; x <= 8; x++) for (int z = -2; z <= Blueprint.BACK; z++) {
            boolean yard = z >= Blueprint.FRONT && Math.abs(x) <= Blueprint.HALF;
            if (!yard && (z >= Blueprint.FRONT || Math.abs(x) > (z == 0 ? 5 : 4) && z != -1)) continue;
            var b = plot.block(x, -1, z);
            if (Math.hypot(b.getX() - s.block(0, 0, 0).getX(), b.getZ() - s.block(0, 0, 0).getZ()) > 34.4) continue;
            b.setType(yard ? (x + z & 1) == 0 ? POLISHED_ANDESITE : SMOOTH_STONE : z == -1 && Math.abs(x) <= 8 ? a : z == 0 && x == 0 ? GOLD_BLOCK : SPRUCE_PLANKS, false);
        }
    }

    /** The ground of stall 0 to 7, as the game lays it out. */
    Plot plot(int i) { int[] at = stall(i, STALLS); return new Plot(s.at(at[0], 1, at[1]), s.at(0, 1, 0)); }

    // ── The tower ─────────────────────────────────────────────────────────────

    private void tower() {
        for (int t = 0; t < 4; t++) {
            var q = s.turn(t);
            for (int x = -WALL; x <= WALL; x++) for (int h = LOW; h <= TOP; h++) {
                boolean beam = Math.floorMod(x, 23) == 0 || Math.abs(x) >= WALL - 1 || h == -2 || h == 34 || h == LOW + 1;
                Material m = beam ? STRIPPED_DARK_OAK_LOG : r.nextInt(9) == 0 ? CRACKED_STONE_BRICKS : Math.floorMod(h, 6) == 0 ? POLISHED_ANDESITE : STONE_BRICKS;
                q.set(x, h, WALL, m);
                if (beam && (Math.floorMod(x, 23) == 0)) q.set(x, h, WALL - 1, DARK_OAK_LOG);
            }
            if (t % 2 == 0) window(q); else wheels(q);
            for (int x : new int[]{-30, 30}) for (int h : new int[]{8, 26}) { q.box(x - 1, h, WALL - 1, x + 1, h + 4, WALL - 1, GOLD_BLOCK); q.box(x, h + 1, WALL - 1, x, h + 3, WALL - 1, OCHRE_FROGLIGHT); }
        }
        for (int x = -WALL; x <= WALL; x++) for (int z = -WALL; z <= WALL; z++) {
            s.set(x, LOW, z, (x + z) % 5 == 0 ? DEEPSLATE_TILES : DEEPSLATE_BRICKS);
            s.set(x, TOP, z, Math.floorMod(x, 6) == 0 ? DARK_OAK_LOG : SPRUCE_PLANKS);
            if (Math.floorMod(x, 23) == 0 || Math.floorMod(z, 23) == 0) s.box(x, TOP - 2, z, x, TOP - 1, z, DARK_OAK_LOG);
        }
    }

    /** The dial you see from inside: milk glass with the light of the town behind it. */
    private void window(ArenaSketch q) {
        int ch = 18;
        for (int x = -16; x <= 16; x++) for (int h = -16; h <= 16; h++) {
            double d = Math.hypot(x, h);
            if (d > 16.3) continue;
            double hour = (Math.atan2(-x, h) / (Math.PI * 2) * 12 + 12) % 12, off = Math.abs(hour - Math.round(hour)) * Math.PI * 2 / 12 * d;
            boolean mark = d > 10.5 && d < 14 && off < 0.9;
            q.set(x, ch + h, WALL, SEA_LANTERN);
            q.set(x, ch + h, WALL - 1, d > 14.6 ? GOLD_BLOCK : mark ? BLACK_CONCRETE : WHITE_STAINED_GLASS);
        }
        // seen from the back the hands run the other way round
        for (double d = -2; d < 12; d += 0.3) for (double o = -0.6; o <= 0.6; o += 0.6) { double a = Math.PI / 6; put(q, Math.sin(a) * d + Math.cos(a) * o, ch + Math.cos(a) * d - Math.sin(a) * o); if (d < 8) { a = Math.PI / 6 * 0.1; put(q, Math.sin(a) * d + Math.cos(a) * o * 1.6, ch + Math.cos(a) * d - Math.sin(a) * o * 1.6); } }
        q.blob(0, ch, WALL - 2, 1.6, 1.6, 0.9, GOLD_BLOCK);
    }

    private static void put(ArenaSketch q, double x, double h) { q.set((int) Math.round(x), (int) Math.round(h), WALL - 1, BLACK_CONCRETE); q.set((int) Math.round(x), (int) Math.round(h), WALL - 2, BLACK_CONCRETE); }

    private void wheels(ArenaSketch q) {
        wheel(q, -13, 18, 13, 24, GOLD_BLOCK, CUT_COPPER, 0);
        wheel(q, 12, 24, 10, 18, WAXED_CUT_COPPER, GOLD_BLOCK, 0.5);
        wheel(q, 15, 5, 8, 14, IRON_BLOCK, POLISHED_BLACKSTONE, 0.3);
        wheel(q, 33, 15, 9, 16, GOLD_BLOCK, IRON_BLOCK, 0.2);
        wheel(q, -34, 7, 8, 14, WAXED_CUT_COPPER, IRON_BLOCK, 0.4);
        wheel(q, -34, 29, 7, 12, IRON_BLOCK, GOLD_BLOCK, 0.1);
        wheel(q, 0, -7, 7, 12, WAXED_EXPOSED_CUT_COPPER, GOLD_BLOCK, 0.6);
    }

    /** A toothed wheel against a wall, with five holes in it. */
    private void wheel(ArenaSketch q, int cx, int ch, int size, int teeth, Material m, Material hub, double phase) {
        for (int x = -size - 2; x <= size + 2; x++) for (int h = -size - 2; h <= size + 2; h++) {
            double d = Math.hypot(x, h), a = Math.atan2(h, x) + phase, edge = size + (Math.sin(a * teeth) > 0 ? 1.5 : 0);
            if (d > edge) continue;
            double spoke = Math.abs(Math.sin(a * 2.5)) * d;
            boolean hole = d > size * 0.38 && d < size * 0.74 && spoke > 1.7;
            if (hole) continue;
            int thick = d < size * 0.3 ? 4 : d > size * 0.74 && d < size ? 3 : 2;
            q.box(cx + x, ch + h, WALL - thick, cx + x, ch + h, WALL - 1, d < size * 0.3 ? d < 1.6 ? OCHRE_FROGLIGHT : hub : m);
        }
    }

    /** Under the glass in the middle of the face lies a wheel too. */
    private void under() {
        for (int x = -13; x <= 13; x++) for (int z = -13; z <= 13; z++) {
            double d = Math.hypot(x, z), a = Math.atan2(z, x);
            if (d < 12.8) s.set(x, -6, z, d > 11.6 ? CUT_COPPER : (x + z & 3) == 0 ? OCHRE_FROGLIGHT : POLISHED_BLACKSTONE);
            if (d < 9 + (Math.sin(a * 16) > 0 ? 1.4 : 0) && !(d > 4 && d < 7.4 && Math.abs(Math.sin(a * 2.5)) * d > 1.4)) s.set(x, -3, z, d < 3 ? IRON_BLOCK : WAXED_CUT_COPPER);
            if (d < 12.8 && d > 11.6) s.box(x, -5, z, x, -1, z, CUT_COPPER);
        }
        for (int h = LOW + 1; h < -6; h++) s.disc(0, h, 0, h > -9 ? 6 : 4, h % 3 == 0 ? GOLD_BLOCK : POLISHED_BLACKSTONE);
        for (int a = 0; a < 8; a++) for (int d = 12; d <= 34; d++) for (int h = -3; h <= -1; h++) s.set((int) Math.round(Math.cos(a * Math.PI / 4) * d), h, (int) Math.round(Math.sin(a * Math.PI / 4) * d), DARK_OAK_LOG);
    }

    private void bell() {
        for (int k = 0; k <= 13; k++) {
            double w = k == 0 ? 9.4 : k == 1 ? 8.8 : k < 10 ? 5.2 + Math.pow((10 - k) / 9.0, 2.2) * 3.2 : 5.2 * Math.sqrt(Math.max(0.05, 1 - Math.pow((k - 9) / 4.6, 2)));
            Material m = k == 1 || k == 8 ? RAW_GOLD_BLOCK : GOLD_BLOCK;
            if (k < 12) s.hoop(0, 23 + k, 0, w, 1.8, m); else s.disc(0, 23 + k, 0, w, m);
        }
        s.box(0, 24, 0, 0, 34, 0, IRON_BLOCK);
        s.blob(0, 23, 0, 2.2, 2.2, 2.2, OCHRE_FROGLIGHT);
        s.box(-1, 37, -1, 1, 39, 1, DARK_OAK_LOG);
        for (int a = -WALL + 1; a < WALL; a++) { s.box(a, 38, -1, a, 39, 1, DARK_OAK_LOG); s.box(-1, 38, a, 1, 39, a, DARK_OAK_LOG); }
    }

    /** The weights that drive the clock. */
    private void weight(int x, int z) {
        s.box(x, 10, z, x, TOP - 1, z, IRON_BARS);
        for (int h = -6; h <= 9; h++) s.disc(x, h, z, h == -6 || h == 9 ? 2.2 : 3.2, h % 5 == 0 ? CUT_COPPER : GOLD_BLOCK);
    }
}
