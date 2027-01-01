package nl.kmc.chaos;

import nl.kmc.game.api.ArenaSketch;
import org.bukkit.Location;
import org.bukkit.Material;

import java.util.Random;

import static org.bukkit.Material.*;

/**
 * The arena of Chaos Carousel: a fair at dusk with the carousel high in the middle. This builds what stands still: the ground, the paths,
 * the tents, the lights, the rails and the frames of the eight rides; {@link Fair} moves them during a game. The space of the carousel
 * itself stays empty: {@value #FREE} blocks from the middle, from six blocks under the floor up.
 */
final class Funfair {

    static final int FREE = 30;
    private static final int G = Fair.GROUND, HALF = 62, TOP = 40;

    private final ArenaSketch s;
    private final Location middle;
    private final Random r = new Random(7);

    Funfair(Location middle) { this.middle = middle; s = new ArenaSketch(middle); }

    void build() {
        s.clear(HALF, G - 1, TOP);
        ground();
        new ToyRoom(middle).musicBox();
        rails();
        for (Fair.Ride ride : Fair.Ride.values()) frame(ride);
        tents();
        lights();
    }

    private interface Spot { void set(double out, double side, int h, Material m); }

    /** Places blocks by the way a ride sees it: outwards from its middle, sideways, height. */
    private Spot at(Fair.Ride ride) {
        double c = Math.cos(ride.angle()), q = Math.sin(ride.angle());
        return (out, side, h, m) -> s.set((int) Math.round(c * (Fair.FAR + out) - q * side), h, (int) Math.round(q * (Fair.FAR + out) + c * side), m);
    }

    private static void box(Spot p, double o1, double s1, int h1, double o2, double s2, int h2, Material m) {
        for (double o = o1; o <= o2; o += 0.5) for (double q = s1; q <= s2; q += 0.5) for (int h = h1; h <= h2; h++) p.set(o, q, h, m);
    }

    // ── The ground ────────────────────────────────────────────────────────────

    private void ground() {
        for (int x = -HALF + 1; x < HALF; x++) for (int z = -HALF + 1; z < HALF; z++) {
            double d = Math.hypot(x, z), a = Math.atan2(z, x), spoke = Math.abs(Math.IEEEremainder(a - Math.PI / 8, Math.PI / 4)) * d;
            if (d > HALF - 1) continue;
            boolean path = spoke < 2.6 || Math.abs(d - 30) < 3.2 || d < 19;
            Material m = path ? r.nextInt(5) == 0 ? SMOOTH_SANDSTONE : CUT_SANDSTONE : r.nextInt(6) == 0 ? MOSS_BLOCK : GRASS_BLOCK;
            s.set(x, G, z, m);
            s.set(x, G - 1, z, DIRT);
            if (!path && d < 54 && r.nextInt(26) == 0) s.set(x, G + 1, z, new Material[]{POPPY, DANDELION, PINK_TULIP, SHORT_GRASS, SHORT_GRASS, OXEYE_DAISY}[r.nextInt(6)]);
            if (d > HALF - 3.5) for (int h = 1; h <= 5 + r.nextInt(3); h++) s.set(x, G + h, z, h == 1 && r.nextInt(4) == 0 ? DARK_OAK_LOG : r.nextInt(5) == 0 ? AZALEA_LEAVES : DARK_OAK_LEAVES);
        }
    }

    /** Coloured rails on poles, right round the carousel. */
    private void rails() {
        for (int k = 0; k < 1400; k++) {
            double a = Math.PI * 2 * k / 1400;
            int h = (int) Math.round(Fair.track(a));
            for (double d : new double[]{Fair.TRACK - 1, Fair.TRACK + 1}) s.set((int) Math.round(Math.cos(a) * d), h, (int) Math.round(Math.sin(a) * d), RED_CONCRETE);
            if (k % 12 == 0) for (double d = Fair.TRACK - 1; d <= Fair.TRACK + 1; d += 0.5) s.set((int) Math.round(Math.cos(a) * d), h, (int) Math.round(Math.sin(a) * d), WHITE_CONCRETE);
            if (k % 70 == 35) for (int y = G + 1; y < h; y++) s.set((int) Math.round(Math.cos(a) * Fair.TRACK), y, (int) Math.round(Math.sin(a) * Fair.TRACK), y % 4 == 0 ? WHITE_CONCRETE : LIGHT_BLUE_CONCRETE);
        }
    }

    // ── The rides ─────────────────────────────────────────────────────────────

    private void frame(Fair.Ride ride) {
        Spot p = at(ride);
        switch (ride) {
            case FERRIS -> {
                for (int o = -3; o <= 3; o += 6) for (int h = G + 1; h <= -6; h++) { double w = (-6 - h) * 0.42; for (int side = -1; side <= 1; side += 2) { p.set(o, side * w, h, WHITE_CONCRETE); p.set(o, side * (w + 1), h, h % 3 == 0 ? RED_CONCRETE : WHITE_CONCRETE); } }
                box(p, -3, -1, -7, 3, 1, -5, GOLD_BLOCK);
                box(p, -4, -6, G + 1, 4, 6, G + 1, RED_CONCRETE);
            }
            case SWING -> {
                for (double o = -7; o <= 7; o += 0.5) for (double q = -7; q <= 7; q += 0.5) if (Math.hypot(o, q) < 7) p.set(o, q, G + 1, Math.hypot(o, q) > 6 ? GOLD_BLOCK : MAGENTA_CONCRETE);
                for (int h = G + 2; h <= -10; h++) box(p, -1, -1, h, 1, 1, h, h / 2 % 2 == 0 ? RED_CONCRETE : YELLOW_CONCRETE);
            }
            case DROP -> {
                for (int h = G + 1; h <= 14; h++) box(p, -1, -1, h, 1, 1, h, h % 6 == 0 ? OCHRE_FROGLIGHT : h / 3 % 2 == 0 ? PURPLE_CONCRETE : WHITE_CONCRETE);
                box(p, -2, -2, 15, 2, 2, 16, GOLD_BLOCK);
                box(p, -6, -6, G + 1, 6, 6, G + 1, PURPLE_CONCRETE);
            }
            case SHIP -> {
                for (int o = -4; o <= 4; o += 8) for (int h = G + 1; h <= -9; h++) { double w = (-9 - h) * 0.6; for (int side = -1; side <= 1; side += 2) { p.set(o, side * w, h, DARK_OAK_LOG); p.set(o, side * (w + 1), h, DARK_OAK_LOG); } }
                box(p, -4, -0.5, -9, 4, 0.5, -9, IRON_BLOCK);
                box(p, -4, -12, G + 1, 4, 12, G + 1, BLUE_CONCRETE);
            }
            case STRIKER -> {
                box(p, 0, -2, G + 1, 1, 2, -1, WHITE_CONCRETE);
                for (int h = G + 2; h <= -1; h++) { int k = (h - G) / 5; box(p, -0.5, -1, h, -0.5, 1, h, new Material[]{LIME_CONCRETE, YELLOW_CONCRETE, ORANGE_CONCRETE, RED_CONCRETE, MAGENTA_CONCRETE, PURPLE_CONCRETE}[Math.min(5, k)]); }
                for (double o = -1; o <= 2; o += 0.5) for (double q = -4; q <= 4; q += 0.5) for (int h = 0; h <= 6; h++) if (Math.hypot(q, h - 3) < 3.6) p.set(o, q, h, Math.hypot(q, h - 3) < 1.5 ? RED_CONCRETE : GOLD_BLOCK);
                box(p, -6, -3, G + 1, -2, 3, G + 1, RED_CONCRETE);
            }
            case GHOST -> {
                box(p, -4, -8, G + 1, 7, 8, G + 11, BLACKSTONE);
                box(p, -3, -7, G + 2, 6, 7, G + 10, AIR);
                for (int k = 0; k < 7; k++) box(p, -5 + k * 0.8, -9 + k * 1.3, G + 12 + k, 8 - k * 0.8, 9 - k * 1.3, G + 12 + k, k % 2 == 0 ? PURPLE_TERRACOTTA : BLACK_TERRACOTTA);
                for (int side = -1; side <= 1; side += 2) { box(p, -4, side * 5 - 1, G + 6, -4, side * 5 + 1, G + 8, ORANGE_STAINED_GLASS); box(p, -3, side * 5 - 1, G + 6, -3, side * 5 + 1, G + 8, SHROOMLIGHT); }
                box(p, -4, -2, G + 2, -4, 2, G + 5, RED_CONCRETE);                     // the mouth you go in by
                for (int q = -2; q <= 2; q += 2) { p.set(-4, q, G + 5, WHITE_CONCRETE); p.set(-4, q + 1, G + 2, WHITE_CONCRETE); }
            }
            case CANNON -> {
                box(p, -4, -10, G + 1, 3, -4, G + 1, BLUE_CONCRETE);
                for (double o = -4; o <= 3; o += 1) for (double q = 8; q <= 13; q += 0.5) p.set(o, q, G + 4, WHITE_WOOL);                       // the net
                for (int o = -5; o <= 4; o += 9) for (int q = 8; q <= 13; q += 5) for (int h = G + 1; h <= G + 5; h++) p.set(o, q, h, RED_CONCRETE);
            }
            case CAKE -> {
                for (double o = -8.5; o <= 8.5; o += 0.5) for (double q = -8.5; q <= 8.5; q += 0.5) if (Math.hypot(o, q) < 8.5) { p.set(o, q, G + 1, WHITE_CONCRETE); if (Math.hypot(o, q) > 7.6) p.set(o, q, G + 2, GOLD_BLOCK); }
                for (int i = -6; i <= 6; i++) { int high = 12 - Math.abs(i); for (int h = 1; h <= high; h++) p.set(11, i * 1.4, G + h, h == high ? GOLD_BLOCK : h < 3 ? DARK_OAK_PLANKS : QUARTZ_PILLAR); }   // the pipes of the organ
            }
        }
    }

    // ── Tents, stalls and lights ──────────────────────────────────────────────

    private void tents() {
        Material[] c = {RED_WOOL, BLUE_WOOL, LIME_WOOL, ORANGE_WOOL, PURPLE_WOOL, YELLOW_WOOL, MAGENTA_WOOL, CYAN_WOOL};
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 8 + i * Math.PI / 4;
            for (int side = -1; side <= 1; side += 2) tent((int) Math.round(Math.cos(a + side * 0.155) * 40), (int) Math.round(Math.sin(a + side * 0.155) * 40), 3.4, 4, c[(i * 2 + (side > 0 ? 1 : 0)) % 8]);
            tent((int) Math.round(Math.cos(a) * 54), (int) Math.round(Math.sin(a) * 54), 5.2, 7, c[(i + 3) % 8]);
        }
    }

    private void tent(int x, int z, double wide, int wall, Material m) {
        int n = (int) Math.ceil(wide);
        for (int a = -n; a <= n; a++) for (int b = -n; b <= n; b++) {
            double d = Math.hypot(a, b);
            if (d > wide) continue;
            Material strip = Math.floorMod((int) Math.floor((Math.atan2(b, a) + Math.PI) / (Math.PI / 6)), 2) == 0 ? m : WHITE_WOOL;
            if (d > wide - 1) for (int h = 1; h <= wall; h++) s.set(x + a, G + h, z + b, strip);
            int roof = wall + 1 + (int) Math.round((wide - d) * 1.3);
            s.set(x + a, G + roof, z + b, strip);
            if (d > wide - 1.2) s.set(x + a, G + roof - 1, z + b, strip);
        }
        int top = wall + 2 + (int) Math.round(wide * 1.3);
        s.set(x, G + top, z, OCHRE_FROGLIGHT);
        s.set(x, G + top + 1, z, m);
    }

    /** Strings of lamps between poles along the paths, and light nobody sees under the floor and above the ground. */
    private void lights() {
        for (int i = 0; i < 16; i++) {
            double a = Math.PI / 16 + i * Math.PI / 8;
            int x = (int) Math.round(Math.cos(a) * 27), z = (int) Math.round(Math.sin(a) * 27);
            for (int h = 1; h <= 7; h++) s.set(x, G + h, z, h == 7 ? OCHRE_FROGLIGHT : WHITE_CONCRETE);
            double b = a + Math.PI / 8;
            for (int k = 1; k < 10; k++) {
                double f = k / 10.0, px = Math.cos(a) * 27 * (1 - f) + Math.cos(b) * 27 * f, pz = Math.sin(a) * 27 * (1 - f) + Math.sin(b) * 27 * f;
                s.set((int) Math.round(px), G + 7 - (int) Math.round(8 * f * (1 - f)), (int) Math.round(pz), k % 2 == 0 ? GLOWSTONE : IRON_CHAIN);
            }
        }
        for (int x = -60; x <= 60; x += 6) for (int z = -60; z <= 60; z += 6) {
            double d = Math.hypot(x, z);
            if (d < HALF - 4) for (int h : new int[]{G + 3, G + 11}) if (s.block(x, h, z).isEmpty()) s.set(x, h, z, LIGHT);
        }
        for (int x = -28; x <= 28; x += 4) for (int z = -28; z <= 28; z += 4) if (Math.hypot(x, z) < 29) s.set(x, -2, z, LIGHT);
    }
}
