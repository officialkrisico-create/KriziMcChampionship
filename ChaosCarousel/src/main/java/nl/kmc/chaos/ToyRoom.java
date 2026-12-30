package nl.kmc.chaos;

import nl.kmc.game.api.ArenaSketch;
import org.bukkit.Location;
import org.bukkit.Material;

import java.util.Random;

import static org.bukkit.Material.*;

/**
 * The arena of Chaos Carousel: the bedroom of a giant child, with the carousel as the toy in the middle. A teddy bear as high as a
 * house, letter blocks, a stack of rings, a rocket, a train on its rails and a jack-in-the-box stand round it. The space of the
 * carousel itself stays empty: {@value #FREE} blocks from the middle, from six blocks under the floor up to the ceiling.
 */
final class ToyRoom {

    static final int FREE = 27;
    private static final int G = -28, WALL = 52, TOP = 36;

    private final ArenaSketch s;
    private final Random r = new Random(5);

    ToyRoom(Location middle) { s = new ArenaSketch(middle); }

    void build() {
        s.clear(WALL + 2, G - 1, TOP + 1);
        room();
        musicBox();
        train();
        teddy(-36, -36);
        letters();
        rings(36, -37);
        rocket(-37, 36);
        jack(-43, 0);
        ball(0, G + 8, -43, 7.4);
        duck(4, 43);
        die(43, 6, 4);
        die(41, -6, 3);
        crayons();
        for (int x = -48; x <= 48; x += 8) for (int z = -48; z <= 48; z += 8) for (int h = G + 5; h < TOP; h += 11) if (s.block(x, h, z).isEmpty() && (Math.hypot(x, z) > FREE + 2 || h < -9)) s.set(x, h, z, LIGHT);
    }

    // ── The room ──────────────────────────────────────────────────────────────

    private void room() {
        for (int x = -WALL; x <= WALL; x++) for (int z = -WALL; z <= WALL; z++) {
            int board = Math.floorDiv(z, 6);
            boolean seam = Math.floorMod(z, 6) == 0 || Math.floorMod(x + board * 17, 34) == 0;
            double d = Math.hypot(x, z);
            Material rug = d > 31 ? null : d > 29.5 ? WHITE_WOOL : (int) (d / 4) % 2 == 0 ? LIGHT_BLUE_WOOL : BLUE_WOOL;
            s.set(x, G, z, rug != null ? rug : seam ? SPRUCE_PLANKS : board % 2 == 0 ? OAK_PLANKS : STRIPPED_OAK_LOG);
            double cloud = Math.sin(x * 0.17 + 1) + Math.cos(z * 0.21) + Math.sin((x + z) * 0.11);
            s.set(x, TOP, z, cloud > 0.9 ? WHITE_STAINED_GLASS : LIGHT_BLUE_STAINED_GLASS);      // daylight comes through
        }
        for (int t = 0; t < 4; t++) {
            var q = s.turn(t);
            for (int x = -WALL; x <= WALL; x++) for (int h = G + 1; h < TOP; h++) {
                Material m = h < G + 4 ? WHITE_CONCRETE : h == G + 26 || h == TOP - 1 ? YELLOW_CONCRETE : Math.floorMod(x, 14) < 7 ? LIGHT_BLUE_CONCRETE : LIGHT_BLUE_TERRACOTTA;
                q.set(x, h, WALL, m);
            }
            for (int i = 0; i < 26; i++) star(q, -46 + r.nextInt(93), G + 8 + r.nextInt(52), i % 3 == 0 ? OCHRE_FROGLIGHT : i % 3 == 1 ? WHITE_CONCRETE : PINK_CONCRETE);
        }
        window(s.turn(0));
        window(s.turn(2));
        door(s.turn(1));
    }

    private void star(ArenaSketch q, int x, int h, Material m) {
        if (h > TOP - 4) return;
        q.set(x, h, WALL, m); q.set(x + 1, h, WALL, m); q.set(x - 1, h, WALL, m); q.set(x, h + 1, WALL, m); q.set(x, h - 1, WALL, m);
    }

    private void window(ArenaSketch q) {
        q.box(-17, -10, WALL, 17, 24, WALL, WHITE_CONCRETE);
        for (int x = -15; x <= 15; x++) for (int h = -8; h <= 22; h++) if (Math.abs(x) > 0 && h != 7) q.set(x, h, WALL, h < -3 ? LIME_STAINED_GLASS : h > 16 && x > 8 ? YELLOW_STAINED_GLASS : LIGHT_BLUE_STAINED_GLASS);
        q.box(-24, 25, WALL - 1, 24, 26, WALL - 1, GOLD_BLOCK);
        for (int side = -1; side <= 1; side += 2) for (int i = 0; i < 8; i++) for (int h = -16; h <= 24; h++) {
            int fold = i % 2, x = side * (15 + i + (h > 0 && h < 12 ? 1 : 0));
            q.set(x, h, WALL - 1 - fold, i % 4 < 2 ? RED_WOOL : ORANGE_WOOL);
        }
    }

    private void door(ArenaSketch q) {
        q.box(-11, G + 1, WALL, 11, 14, WALL, WHITE_CONCRETE);
        q.box(-9, G + 1, WALL, 9, 12, WALL, STRIPPED_BIRCH_LOG);
        for (int k = 0; k < 2; k++) for (int side = -1; side <= 1; side += 2) q.box(side * 2, G + 5 + k * 18, WALL, side * 7, G + 18 + k * 18, WALL, BIRCH_PLANKS);
        blob(q, -7, -7, WALL - 1, 1.6, 1.6, 1.6, GOLD_BLOCK);
        q.box(-9, G + 1, WALL, 9, G + 1, WALL, OCHRE_FROGLIGHT);
    }

    // ── Under the carousel ────────────────────────────────────────────────────

    /** The carousel floats above its music box; the box ends well below the point where you are out. */
    private void musicBox() {
        for (int h = G + 1; h <= -10; h++) {
            int k = h - G;
            double w = k < 4 ? 17 : k > 15 ? 17 - (17 - k) * 0.2 : 15;
            for (int x = -17; x <= 17; x++) for (int z = -17; z <= 17; z++) {
                double d = Math.hypot(x, z);
                if (d > w || d < w - 2 && h < -10) continue;
                int part = Math.floorMod((int) Math.floor((Math.atan2(z, x) + Math.PI) / (Math.PI / 12)), 24);
                s.set(x, h, z, h == -10 ? d > w - 2 ? GOLD_BLOCK : Math.floorMod((int) d, 4) == 0 ? OCHRE_FROGLIGHT : PINK_CONCRETE : k < 4 || k > 15 ? GOLD_BLOCK : k == 4 || k == 15 ? WHITE_CONCRETE
                        : part % 6 < 3 ? PINK_CONCRETE : k > 6 && k < 13 && part % 6 == 4 ? PEARLESCENT_FROGLIGHT : MAGENTA_CONCRETE);
            }
        }
        for (int k = 0; k < 7; k++) { s.box(17 + k, G + 9, -1, 17 + k, G + 10, 1, GOLD_BLOCK); }                 // the key to wind it up
        for (int a = -7; a <= 7; a++) for (int b = -7; b <= 7; b++) for (int side = -1; side <= 1; side += 2) { double d = Math.hypot(a - side * 4, b); if (d < 4.2 && d > 2) s.set(24, G + 9 + b, a, GOLD_BLOCK); }
    }

    private void train() {
        for (int k = 0; k < 900; k++) {
            double a = Math.PI * 2 * k / 900;
            for (double d : new double[]{27, 30}) s.set((int) Math.round(Math.cos(a) * d), G + 1, (int) Math.round(Math.sin(a) * d), IRON_BLOCK);
            if (k % 18 < 5) for (double d = 26; d <= 31; d += 0.5) { var at = new int[]{(int) Math.round(Math.cos(a) * d), (int) Math.round(Math.sin(a) * d)}; if (s.block(at[0], G + 1, at[1]).isEmpty()) s.set(at[0], G + 1, at[1], SPRUCE_PLANKS); }
        }
        Material[] car = {RED_CONCRETE, LIME_CONCRETE, YELLOW_CONCRETE, PURPLE_CONCRETE, ORANGE_CONCRETE};
        for (int i = 0; i < car.length; i++) {
            double a = 0.75 + i * 0.33, cos = Math.cos(a), sin = Math.sin(a);
            for (double l = -3.6; l <= 3.6; l += 0.5) for (double w = -2; w <= 2; w += 0.5) {
                int x = (int) Math.round(cos * (28.5 + w) - sin * l), z = (int) Math.round(sin * (28.5 + w) + cos * l);
                s.set(x, G + 2, z, BLACK_CONCRETE);
                s.box(x, G + 3, z, x, G + (i == 0 ? 6 : 5), z, car[i]);
                if (i == 0 && l > 1) s.box(x, G + 7, z, x, G + 9, z, l > 3 ? car[0] : BLUE_CONCRETE);
                if (i == 0 && l > 0.9) s.set(x, G + 10, z, YELLOW_CONCRETE);
                if (i == 0 && l < -2 && l > -3.1 && Math.abs(w) < 0.6) { s.box(x, G + 7, z, x, G + 9, z, BLACK_CONCRETE); s.set(x, G + 10, z, GOLD_BLOCK); }
                if (i > 0 && (l + w) % 1 == 0) s.set(x, G + 6, z, new Material[]{PINK_WOOL, LIGHT_BLUE_WOOL, WHITE_WOOL, ORANGE_WOOL}[r.nextInt(4)]);
            }
        }
    }

    // ── The toys ──────────────────────────────────────────────────────────────

    private static void blob(ArenaSketch q, double x, double h, double z, double rx, double rh, double rz, Material m) {
        for (int a = (int) Math.floor(x - rx); a <= x + rx; a++) for (int b = (int) Math.floor(h - rh); b <= h + rh; b++) for (int c = (int) Math.floor(z - rz); c <= z + rz; c++) {
            double d = Math.pow((a - x) / rx, 2) + Math.pow((b - h) / rh, 2) + Math.pow((c - z) / rz, 2);
            if (d <= 1.02) q.set(a, b, c, m);
        }
    }

    /** A bear that sits in the corner and looks at the carousel. Everything is given along ({@code f}) and across ({@code o}) the way it looks. */
    private void teddy(int x, int z) {
        double fx = -Math.signum(x) * 0.707, fz = -Math.signum(z) * 0.707, ox = -fz, oz = fx;
        class Part { void at(double f, double o, double h, double w, double high, Material m) { blob(s, x + fx * f + ox * o, G + h, z + fz * f + oz * o, w, high, w, m); } }
        Part p = new Part();
        p.at(0, 0, 11, 10, 11.5, BROWN_WOOL);
        p.at(4.2, 0, 11, 7.2, 8.5, STRIPPED_OAK_WOOD);
        for (int o = -1; o <= 1; o += 2) {
            p.at(8, o * 7.5, 4.5, 4.6, 4.6, BROWN_WOOL);                     // feet
            p.at(11, o * 7.8, 5, 3, 3.2, STRIPPED_OAK_WOOD);
            p.at(4, o * 10, 14, 3.6, 5.5, BROWN_WOOL);                       // arms
            p.at(-1, o * 6.8, 36, 3.4, 3.4, BROWN_WOOL);                     // ears
            p.at(1, o * 6.8, 36, 2.2, 2.2, PINK_WOOL);
        }
        p.at(0, 0, 29, 8.6, 8, BROWN_WOOL);
        p.at(6.6, 0, 27, 3.9, 3.2, STRIPPED_OAK_WOOD);
        p.at(9.8, 0, 28.6, 1.7, 1.2, BLACK_CONCRETE);
        for (int o = -1; o <= 1; o += 2) { p.at(7.2, o * 3.4, 31.6, 1.5, 1.6, BLACK_CONCRETE); p.at(8.4, o * 3, 32.3, 0.6, 0.6, WHITE_CONCRETE); }
        for (int o = -1; o <= 1; o += 2) p.at(7.4, o * 3, 21, 2.6, 2, RED_WOOL);
        p.at(8.4, 0, 21, 1.3, 1.3, ORANGE_WOOL);
    }

    private static final String[][] KMC = {{"#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#"}, {"#...#", "##.##", "#.#.#", "#.#.#", "#...#", "#...#", "#...#"}, {".####", "#....", "#....", "#....", "#....", "#....", ".####"}};

    /** A tower of three letter blocks, not quite straight: K, M and C from top to bottom. */
    private void letters() {
        block(38, G + 1, 38, 2, LIME_CONCRETE);
        block(37, G + 14, 39, 1, BLUE_CONCRETE);
        block(38, G + 27, 37, 0, RED_CONCRETE);
    }

    private void block(int cx, int h, int cz, int letter, Material colour) {
        s.box(cx - 6, h, cz - 6, cx + 6, h + 12, cz + 6, BIRCH_PLANKS);
        for (int i = -6; i <= 6; i++) for (int k = 0; k <= 12; k++) for (int side = -1; side <= 1; side += 2) {
            boolean frame = Math.abs(i) >= 5 || k <= 1 || k >= 11;
            if (frame) { s.set(cx + i, h + k, cz + side * 6, colour); s.set(cx + side * 6, h + k, cz + i, colour); s.set(cx + i, h + (side < 0 ? 0 : 12), cz + k - 6, colour); }
        }
        for (int row = 0; row < 7; row++) for (int c = 0; c < 5; c++) if (KMC[letter][row].charAt(c) == '#') {
            s.set(cx - 2 + c, h + 9 - row, cz + 6, colour);
            s.set(cx + 2 - c, h + 9 - row, cz - 6, colour);                 // towards the carousel
            s.set(cx - 6, h + 9 - row, cz - 2 + c, colour);
            s.set(cx + 6, h + 9 - row, cz + 2 - c, colour);
        }
    }

    private void rings(int x, int z) {
        Material[] c = {RED_CONCRETE, ORANGE_CONCRETE, YELLOW_CONCRETE, LIME_CONCRETE, LIGHT_BLUE_CONCRETE, BLUE_CONCRETE, PURPLE_CONCRETE};
        s.disc(x, G + 1, z, 13, WHITE_CONCRETE);
        s.box(x - 1, G + 1, z - 1, x + 1, G + 38, z + 1, WHITE_CONCRETE);
        for (int i = 0; i < c.length; i++) for (int k = 0; k < 5; k++) s.disc(x, G + 2 + i * 5 + k, z, 12.4 - i * 1.3 - (k == 0 || k == 4 ? 1.3 : k == 2 ? -0.4 : 0), c[i]);
        blob(s, x, G + 39, z, 3.4, 3.4, 3.4, RED_CONCRETE);
    }

    private void rocket(int x, int z) {
        for (int h = 0; h < 44; h++) {
            double w = h < 6 ? 5 + h * 0.4 : h < 28 ? 7.4 : 7.4 * Math.sqrt(Math.max(0, 1 - Math.pow((h - 28) / 16.0, 2)));
            Material m = h < 3 ? GRAY_CONCRETE : h > 32 ? RED_CONCRETE : h == 12 || h == 13 || h == 27 ? RED_CONCRETE : WHITE_CONCRETE;
            s.disc(x, G + 5 + h, z, w, m);
        }
        for (int f = 0; f < 4; f++) for (int h = 0; h < 16; h++) { double far = 6 + (16 - h) * 0.45, a = Math.PI / 2 * f; for (double d = 5; d <= far; d += 0.5) for (int k = -1; k <= 1; k++) s.set((int) Math.round(x + Math.cos(a) * d - Math.sin(a) * k), G + 1 + h, (int) Math.round(z + Math.sin(a) * d + Math.cos(a) * k), RED_CONCRETE); }
        double fx = -Math.signum(x) * 0.707, fz = -Math.signum(z) * 0.707;
        for (int h : new int[]{G + 25}) { blob(s, x + fx * 6, h, z + fz * 6, 3.6, 3.6, 3.6, LIGHT_GRAY_CONCRETE); blob(s, x + fx * 7.6, h, z + fz * 7.6, 2.8, 2.6, 2.8, LIGHT_BLUE_STAINED_GLASS); }
        for (int k = 0; k < 4; k++) s.disc(x, G + 1 + k, z, 1 + k, k < 2 ? OCHRE_FROGLIGHT : SHROOMLIGHT);
    }

    /** A box with a clown on a spring. */
    private void jack(int x, int z) {
        s.box(x - 6, G + 1, z - 6, x + 6, G + 12, z + 6, PURPLE_CONCRETE);
        for (int i = -6; i <= 6; i++) for (int h = 0; h < 12; h++) {
            boolean edge = Math.abs(i) == 6 || h == 0 || h == 11, dot = Math.floorMod(i, 4) == 0 && h % 4 == 2;
            Material m = edge ? YELLOW_CONCRETE : dot ? LIME_CONCRETE : PURPLE_CONCRETE;
            s.set(x + 6, G + 1 + h, z + i, m); s.set(x + i, G + 1 + h, z + 6, m); s.set(x + i, G + 1 + h, z - 6, m);
        }
        for (double a = 0; a < Math.PI * 9; a += 0.08) s.set((int) Math.round(x + Math.cos(a) * 3), (int) Math.round(G + 13 + a / 2.2), (int) Math.round(z + Math.sin(a) * 3), IRON_BLOCK);
        int h = G + 31;
        blob(s, x, h, z, 5.6, 5.6, 5.6, WHITE_CONCRETE);
        blob(s, x + 5.4, h, z, 1.6, 1.6, 1.6, RED_CONCRETE);
        for (int o = -1; o <= 1; o += 2) { blob(s, x + 4.6, h + 2, z + o * 2.4, 1.2, 1.4, 1.1, BLUE_CONCRETE); blob(s, x, h + 1, z + o * 5.6, 2.8, 2.8, 2.8, ORANGE_WOOL); }
        for (int o = -3; o <= 3; o++) s.set(x + 5, h - 3 + (Math.abs(o) == 3 ? 1 : 0), z + o, RED_CONCRETE);
        for (int k = 0; k < 7; k++) s.disc(x, h + 5 + k, z, 3.6 - k * 0.5, k % 2 == 0 ? LIME_CONCRETE : YELLOW_CONCRETE);
        blob(s, x, h + 12, z, 1.5, 1.5, 1.5, RED_WOOL);
    }

    private void ball(int x, int h, int z, double w) {
        int n = (int) Math.ceil(w);
        Material[] c = {RED_CONCRETE, WHITE_CONCRETE, BLUE_CONCRETE, WHITE_CONCRETE, YELLOW_CONCRETE, WHITE_CONCRETE};
        for (int a = -n; a <= n; a++) for (int b = -n; b <= n; b++) for (int d = -n; d <= n; d++) if (a * a + b * b + d * d <= w * w)
            s.set(x + a, h + b, z + d, Math.hypot(a, b - d * 0.4) < 1.6 ? WHITE_CONCRETE : c[Math.floorMod((int) Math.floor((Math.atan2(b, a) + Math.PI) / (Math.PI / 3)), 6)]);
    }

    private void duck(int x, int z) {
        blob(s, x, G + 6, z, 8, 5.4, 5.4, YELLOW_CONCRETE);
        blob(s, x + 6.5, G + 9, z, 3, 2.5, 3, YELLOW_CONCRETE);
        blob(s, x - 4, G + 14, z, 4.4, 4.4, 4.4, YELLOW_CONCRETE);
        blob(s, x - 8.6, G + 13.4, z, 2.2, 1, 2, ORANGE_CONCRETE);
        blob(s, x + 1, G + 7, z - 5, 4, 2.4, 1.2, YELLOW_TERRACOTTA);
        for (int o = -1; o <= 1; o += 2) blob(s, x - 6.6, G + 15.4, z + o * 2.8, 1, 1, 1, BLACK_CONCRETE);
    }

    private void die(int x, int z, int half) {
        int top = G + 1 + 2 * half, mid = G + 1 + half, d = half - 1;
        s.box(x - half, G + 1, z - half, x + half, top, z + half, WHITE_CONCRETE);
        int[][] five = {{0, 0}, {d - 1, d - 1}, {-d + 1, d - 1}, {d - 1, -d + 1}, {-d + 1, -d + 1}};
        for (int[] p : five) { s.set(x - half, mid + p[1], z + p[0], BLACK_CONCRETE); if (p[0] != 0) s.set(x + p[0], top, z + p[1], BLACK_CONCRETE); }
        for (int k = -1; k <= 1; k++) for (int side = -1; side <= 1; side += 2) s.set(x + k * (d - 1), mid + k * (d - 1), z + side * half, BLACK_CONCRETE);
    }

    private void crayons() {
        Material[] c = {RED_CONCRETE, LIME_CONCRETE, ORANGE_CONCRETE, PURPLE_CONCRETE};
        for (int i = 0; i < 4; i++) {
            int z = 14 + i * 4;
            for (int k = 0; k < 15; k++) for (int a = -1; a <= 1; a++) for (int b = 0; b <= 2; b++) if (k < 11 || k < 13 && Math.abs(a) + Math.abs(b - 1) < 2 || a == 0 && b == 1)
                s.set(-49 + k, G + 1 + b, z + a, k == 2 || k == 8 ? BLACK_CONCRETE : c[i]);
        }
    }
}
