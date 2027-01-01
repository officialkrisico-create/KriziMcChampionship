package nl.kmc.bingo.lands;

import java.util.*;

/**
 * The map: five by five lands that lie exactly as the squares of the card, with a camp that floats over the middle. North is the top row of
 * the card and west its first column. Everything follows from the seed; the drawing is made once.
 */
public final class LandMap {

    public static final int SIDE = 34, GROUND = 64, CAMP = 101, CAMP_RADIUS = 17;

    public final long seed;
    public final Canvas world = new Canvas();
    private final List<Land> lands;
    private final Random r;

    public LandMap(long seed) {
        this.seed = seed;
        r = new Random(seed);
        lands = new ArrayList<>(List.of(Land.values()));
        Collections.shuffle(lands, r);
        for (int i = 0; i < 25; i++) ground(i);
        for (int i = 0; i < 25; i++) decorate(i);
        for (int i = 0; i < 25; i++) plaza(i);
        camp();
    }

    public Land land(int square) { return lands.get(square); }
    public static int centerX(int square) { return (square % 5 - 2) * SIDE; }
    public static int centerZ(int square) { return (square / 5 - 2) * SIDE; }

    /** The square this column belongs to, or -1 for the sea around it. */
    public static int squareAt(int x, int z) {
        int c = Math.floorDiv(x + Canvas.HALF, SIDE), d = Math.floorDiv(z + Canvas.HALF, SIDE);
        return c < 0 || c > 4 || d < 0 || d > 4 ? -1 : d * 5 + c;
    }

    /** Where the cannon drops you, and the pad that shoots you back to the camp. */
    public static int[] landing(int square) { return new int[]{centerX(square), centerZ(square) + 7}; }
    public static int[] pad(int square) { return new int[]{centerX(square), centerZ(square) + 12}; }
    /** The middle of the plate of this square on the map in the camp. */
    public static int[] plate(int square) { return new int[]{(square % 5 - 2) * 4, (square / 5 - 2) * 4}; }

    /** The square whose plate is under these feet in the camp, or -1. */
    public static int plateAt(double x, double z) {
        for (int i = 0; i < 25; i++) if (Math.abs(x - plate(i)[0] - 0.5) <= 1.5 && Math.abs(z - plate(i)[1] - 0.5) <= 1.5) return i;
        return -1;
    }

    /** What the card asks for: one item of every land. */
    public List<Land.Find> card(Random rnd) { return lands.stream().map(l -> l.finds.get(rnd.nextInt(l.finds.size()))).toList(); }

    // ── The ground ────────────────────────────────────────────────────────────

    private double wave(double x, double z) {
        double a = seed % 97, b = seed % 61;
        return 0.5 + 0.22 * Math.sin(x * 0.21 + a) + 0.18 * Math.cos(z * 0.24 + b) + 0.1 * Math.sin((x + z) * 0.43 + b);
    }

    private static double off(int u, int v) { return Math.hypot(Math.max(0, Math.abs(u) - 4), Math.max(0, Math.abs(v - 9) - 6)); }

    private int height(Land l, int x, int z, int u, int v) {
        double edge = Math.max(0, Math.min(1, (15 - Math.max(Math.abs(u), Math.abs(v))) / 6.0));
        return GROUND + (int) Math.round(l.hills * 1.5 * wave(x, z) * edge * Math.min(1, off(u, v) / 5));
    }

    private void ground(int i) {
        Land l = lands.get(i);
        for (int u = -17; u < 17; u++) for (int v = -17; v < 17; v++) {
            int x = centerX(i) + u, z = centerZ(i) + v, h = height(l, x, z, u, v);
            world.set(x, Canvas.MIN_Y, z, "bedrock");
            world.box(x, Canvas.MIN_Y + 1, z, x, h - 4, z, "stone");
            world.box(x, h - 3, z, x, h - 1, z, l.under);
            boolean road = u == -17 || u == 16 || v == -17 || v == 16;
            world.set(x, h, z, road ? (x + z & 3) == 0 ? "chiseled_stone_bricks" : "stone_bricks" : l.top);
        }
        int x = centerX(i) - 17, z = centerZ(i) - 17;
        world.box(x, GROUND + 1, z, x, GROUND + 3, z, "dark_oak_fence");
        world.set(x, GROUND + 4, z, "lantern");
    }

    private void plaza(int i) {
        int cx = centerX(i), cz = centerZ(i);
        for (int x = cx - 3; x <= cx + 3; x++) for (int z = cz + 4; z <= cz + 15; z++) {
            for (int y = GROUND + 1; y < CAMP - 14; y++) world.set(x, y, z, "air");
            double d = Math.hypot(x - cx, z - cz - 7);
            world.set(x, GROUND, z, d <= 2.3 ? d <= 1.1 ? "red_concrete" : "white_concrete" : "smooth_stone");
        }
        int[] p = pad(i);
        world.disc(p[0], GROUND, p[1], 1.5, "gold_block");
        world.set(p[0], GROUND, p[1], "sea_lantern");
        for (int k = -1; k <= 1; k += 2) { world.box(cx + k * 3, GROUND + 1, cz + 15, cx + k * 3, GROUND + 2, cz + 15, "polished_blackstone_wall"); world.set(cx + k * 3, GROUND + 3, cz + 15, "lantern"); }
    }

    private void camp() {
        for (int d = 0; d < 13; d++) world.disc(0, CAMP - 1 - d, 0, CAMP_RADIUS * Math.sqrt(1 - d / 13.0) - (d > 0 ? 0.6 : 0), d == 0 ? "spruce_planks" : d < 3 ? "dirt" : "stone", d == 0 ? "spruce_planks" : d < 3 ? "dirt" : "andesite");
        for (int x = -11; x <= 11; x++) for (int z = -11; z <= 11; z++) if (Math.max(Math.abs(x), Math.abs(z)) <= 10) world.set(x, CAMP - 1, z, "polished_blackstone");
        for (int i = 0; i < 25; i++) {
            int[] p = plate(i);
            String top = lands.get(i).top;
            world.box(p[0] - 1, CAMP - 1, p[1] - 1, p[0] + 1, CAMP - 1, p[1] + 1, top.contains("sand") ? "smooth_" + (top.equals("sand") ? "sandstone" : "red_sandstone") : top.equals("sculk") ? "sculk" : top);
        }
        for (int k = 0; k < 40; k++) {                                     // a railing with a lantern here and there
            double a = k * Math.PI / 20;
            int x = (int) Math.round(Math.cos(a) * 16), z = (int) Math.round(Math.sin(a) * 16);
            world.set(x, CAMP, z, k % 5 == 0 ? "dark_oak_log" : "dark_oak_slab");
            if (k % 5 == 0) world.set(x, CAMP + 1, z, "lantern");
        }
        for (int k = 0; k < 4; k++) {                                      // tents outside the map
            int sx = k == 0 ? 1 : k == 1 ? -1 : 0, sz = k == 2 ? 1 : k == 3 ? -1 : 0;
            String wool = new String[]{"red_wool", "blue_wool", "yellow_wool", "green_wool"}[k];
            for (int t = -2; t <= 2; t++) for (int h = 0; h < 3; h++) for (int s = -1; s <= 1; s += 2) {
                int w = s * (2 - h), dx = sx * (13 + 0) + (sx == 0 ? w : 0) + (sx != 0 ? 0 : 0), dz = sz * 13 + (sz == 0 ? w : 0);
                world.set(dx + (sx != 0 ? sx * (Math.abs(t) > 1 ? 0 : t) : 0), CAMP + h, dz + (sz != 0 ? sz * (Math.abs(t) > 1 ? 0 : t) : 0), h == 2 ? "white_wool" : wool);
            }
        }
    }

    // ── What stands on it ─────────────────────────────────────────────────────

    private int cx, cz;                                                   // of the land that is being drawn

    /** Puts something on the ground of this land; u, v from its middle. */
    private void on(int u, int v, String block) {
        int y = surface(u, v) + 1;
        world.air(cx + u, y, cz + v, block);
    }

    private int surface(int u, int v) { return world.top(cx + u, cz + v, GROUND + 9); }

    private interface Put { void at(int u, int v); }

    /** Runs this on {@code n} different spots, off the roads, off the plaza and off what already stands there. */
    private void scatter(int n, int edge, double free, Put put) {
        Land l = lands.get(squareAt(cx, cz));
        for (int i = 0, tries = 0; i < n && tries < n * 30; tries++) {
            int u = r.nextInt(edge * 2 + 1) - edge, v = r.nextInt(edge * 2 + 1) - edge;
            if (off(u, v) < free) continue;
            int y = height(l, cx + u, cz + v, u, v);
            if (!world.kind(cx + u, y, cz + v).equals(l.top) || !world.empty(cx + u, y + 1, cz + v)) continue;
            put.at(u, v);
            i++;
        }
    }

    private void tree(int u, int v, String log, String leaf, int tall, double wide) {
        int y = surface(u, v);
        world.ball(cx + u, y + tall, cz + v, wide, leaf);
        world.ball(cx + u + 1, y + tall - 1.5, cz + v - 1, wide * 0.8, leaf);
        world.box(cx + u, y + 1, cz + v, cx + u, y + tall, cz + v, log);
    }

    private void mushroom(int u, int v, int tall, double wide, String cap, String dots, String stem) {
        int y = surface(u, v);
        for (int x = (int) -wide; x <= wide; x++) for (int z = (int) -wide; z <= wide; z++) for (int h = 0; h <= wide * 0.7; h++) {
            double d = Math.sqrt(x * x + z * z + h * h * 2.0);
            if (d <= wide && d > wide - 1.6) world.set(cx + u + x, y + tall + h, cz + v + z, r.nextInt(7) == 0 ? dots : cap);
        }
        world.box(cx + u, y + 1, cz + v, cx + u, y + tall + (int) (wide * 0.7) - 1, cz + v, stem);
    }

    private void spike(int u, int v, double lean, int tall, double wide, String... of) {
        double a = r.nextDouble() * Math.PI * 2;
        int y = surface(u, v);
        world.line(cx + u, y, cz + v, cx + u + Math.cos(a) * lean, y + tall, cz + v + Math.sin(a) * lean, wide, 0.4, of);
    }

    /** Ore in lumps that stick out of the ground, so nobody has to dig. */
    private void lumps(int n, double size, String stone, String... ore) {
        int[] k = {0};
        scatter(n, 13, 2.5, (u, v) -> {
            int y = surface(u, v);
            world.ball(cx + u, y, cz + v, size, stone, ore[k[0] % ore.length], stone, ore[k[0]++ % ore.length]);
        });
    }

    private void pool(double u, double v, double ru, double rv, int deep, String fluid) {
        for (int x = (int) -ru; x <= ru; x++) for (int z = (int) -rv; z <= rv; z++) {
            double d = Math.hypot(x / ru, z / rv);
            int px = cx + (int) u + x, pz = cz + (int) v + z;
            if (d > 1 || off((int) u + x, (int) v + z) < 1.5) continue;
            for (int y = GROUND + 1; y < GROUND + 12; y++) world.set(px, y, pz, "air");
            int down = (int) Math.max(1, Math.round(deep * Math.sqrt(1 - d * d)));
            for (int y = GROUND; y > GROUND - down; y--) world.set(px, y, pz, fluid);
        }
    }

    private void decorate(int i) {
        cx = centerX(i); cz = centerZ(i);
        int G = GROUND;
        switch (lands.get(i)) {
            case FOREST -> {
                world.line(cx - 7, G, cz - 6, cx - 7, G + 12, cz - 6, 2.2, 1.4, "oak_log");
                for (int k = 0; k < 5; k++) { double a = k * 1.26; world.line(cx - 7, G + 8 + k % 3, cz - 6, cx - 7 + Math.cos(a) * 6, G + 13, cz - 6 + Math.sin(a) * 6, 0.5, 0.5, "oak_log"); world.egg(cx - 7 + Math.cos(a) * 6, G + 14, cz - 6 + Math.sin(a) * 6, 4, 2.6, 4, 0.55, "oak_leaves[persistent=true]"); }
                world.egg(cx - 7, G + 16, cz - 6, 5, 3, 5, 0.6, "oak_leaves[persistent=true]");
                scatter(9, 13, 4, (u, v) -> tree(u, v, "oak_log", "oak_leaves[persistent=true]", 5 + r.nextInt(3), 2.5));
                scatter(34, 14, 1.5, (u, v) -> on(u, v, "sweet_berry_bush[age=3]"));
                scatter(60, 15, 1, (u, v) -> on(u, v, r.nextBoolean() ? "short_grass" : "fern"));
            }
            case CHERRY -> {
                for (int k = -1; k <= 1; k += 2) { world.box(cx + k * 5, G + 1, cz - 8, cx + k * 5, G + 9, cz - 8, "red_concrete"); world.set(cx + k * 5, G + 1, cz - 8, "black_concrete"); }
                world.box(cx - 7, G + 7, cz - 8, cx + 7, G + 7, cz - 8, "red_concrete");
                world.box(cx - 8, G + 10, cz - 8, cx + 8, G + 10, cz - 8, "red_concrete"); world.box(cx - 9, G + 11, cz - 9, cx + 9, G + 11, cz - 7, "black_concrete");
                scatter(11, 13, 4, (u, v) -> tree(u, v, "cherry_log", "cherry_leaves[persistent=true]", 5 + r.nextInt(3), 3.2));
                scatter(70, 15, 1, (u, v) -> on(u, v, "pink_petals[flower_amount=4]"));
            }
            case DESERT -> {
                for (int h = 0; h < 10; h++) world.box(cx - 13 + h, G + h, cz - 14 + h, cx + 7 - h, G + h, cz + 4 - h - (h == 0 ? 0 : 0), h % 3 == 2 ? "orange_terracotta" : "smooth_sandstone");
                world.box(cx - 3, G + 10, cz - 5, cx - 3, G + 10, cz - 5, "gold_block");
                world.box(cx - 4, G + 1, cz - 2, cx - 2, G + 3, cz + 3, "air");
                scatter(26, 14, 2, (u, v) -> { int y = surface(u, v); if (free4(u, y + 1, v)) world.box(cx + u, y + 1, cz + v, cx + u, y + 2 + r.nextInt(2), cz + v, "cactus"); });
                scatter(30, 14, 1.5, (u, v) -> on(u, v, "dead_bush"));
            }
            case BADLANDS -> {
                String[] band = {"orange_terracotta", "terracotta", "orange_terracotta", "yellow_terracotta", "red_terracotta", "orange_terracotta", "white_terracotta"};
                for (int[] t : new int[][]{{-10, -9, 5, 13}, {9, -10, 6, 10}, {-11, 8, 3, 7}, {11, 6, 3, 9}}) for (int h = 0; h < t[3]; h++) world.disc(cx + t[0], G + h, cz + t[1], t[2] - h * t[2] * 0.045, band[h % band.length]);
                for (int k = 0; k <= 20; k++) { double a = Math.PI * k / 20; world.ball(cx + Math.cos(a) * 9 - 1, G + 10 + Math.sin(a) * 4, cz - 10, 1.4, band[k % band.length]); }
                lumps(9, 1.8, "red_sandstone", "gold_ore");
            }
            case SNOW -> {
                int x = cx - 7, z = cz - 6;                                 // a snowman as high as a house
                world.ball(x, G + 4, z, 4.6, "white_wool"); world.ball(x, G + 10, z, 3.3, "white_wool"); world.ball(x, G + 14.5, z, 2.4, "white_wool");
                world.disc(x, G + 17, z, 2.8, "black_concrete"); world.box(x - 1, G + 18, z - 1, x + 1, G + 20, z + 1, "black_concrete");
                world.line(x, G + 14, z + 2, x, G + 14, z + 5, 0.5, 0.5, "orange_concrete"); world.set(x - 1, G + 15, z + 2, "coal_block"); world.set(x + 1, G + 15, z + 2, "coal_block");
                for (int k = 0; k < 3; k++) world.set(x, G + 8 + k * 2, z + 3, "coal_block");
                pool(9, -7, 6, 6, 1, "blue_ice");
                for (int k = 0; k < 7; k++) spike(6 + r.nextInt(8), -13 + r.nextInt(12), 2, 5 + r.nextInt(6), 1.3, "blue_ice", "packed_ice");
                scatter(8, 13, 4, (u, v) -> { int y = surface(u, v); for (int h = 0; h < 6; h++) world.disc(cx + u, y + 2 + h, cz + v, (6 - h) * 0.45, h % 2 == 0 ? "spruce_leaves[persistent=true]" : "snow_block"); world.set(cx + u, y + 1, cz + v, "spruce_log"); });
            }
            case JUNGLE -> {
                for (int h = 0; h < 9; h++) world.box(cx - 13 + h, G + h, cz - 14 + h, cx + 3 - h, G + h, cz + 2 - h, r.nextInt(2) == 0 ? "mossy_cobblestone" : "mossy_stone_bricks");
                world.box(cx - 6, G + 1, cz - 5, cx - 4, G + 8, cz + 2, "air"); for (int h = 0; h < 9; h++) world.box(cx - 6, G + h, cz + 2 - h, cx - 4, G + h, cz + 2 - h, "stone_bricks");
                scatter(10, 13, 4, (u, v) -> { tree(u, v, "jungle_log", "jungle_leaves[persistent=true]", 8 + r.nextInt(5), 3.3); });
                scatter(22, 14, 2, (u, v) -> on(u, v, "melon"));
                scatter(60, 15, 1, (u, v) -> on(u, v, "fern"));
            }
            case BAMBOO -> {
                int x = cx - 7, z = cz - 6;                                 // a pagoda
                for (int f = 0; f < 4; f++) {
                    int w = 5 - f, y = G + 1 + f * 5;
                    for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) world.box(x + s * w, y, z + t * w, x + s * w, y + 3, z + t * w, "bamboo_block");
                    world.box(x - w - 2, y + 4, z - w - 2, x + w + 2, y + 4, z + w + 2, "red_concrete"); world.box(x - w, y + 4, z - w, x + w, y + 4, z + w, "bamboo_planks");
                    world.set(x, y + 3, z, "lantern[hanging=true]");
                }
                world.box(x, G + 21, z, x, G + 24, z, "gold_block");
                scatter(130, 14, 2, (u, v) -> { int y = surface(u, v); world.box(cx + u, y + 1, cz + v, cx + u, y + 6 + r.nextInt(7), cz + v, "bamboo[age=1,leaves=none]"); });
            }
            case MUSHROOM -> {
                mushroom(-8, -7, 9, 8, "red_mushroom_block", "white_wool", "mushroom_stem");
                mushroom(9, -9, 6, 5.5, "red_mushroom_block", "white_wool", "mushroom_stem");
                mushroom(11, 4, 5, 4.5, "brown_mushroom_block", "brown_mushroom_block", "mushroom_stem");
                mushroom(-11, 8, 4, 4, "red_mushroom_block", "white_wool", "mushroom_stem");
                scatter(34, 14, 1.5, (u, v) -> on(u, v, "brown_mushroom"));
            }
            case CRYSTAL -> {
                for (int k = 0; k < 6; k++) { double a = k * 1.05; world.line(cx - 6, G, cz - 6, cx - 6 + Math.cos(a) * 7, G + 9 + k * 2, cz - 6 + Math.sin(a) * 7, 2, 0.5, "amethyst_block", "purple_stained_glass"); }
                world.line(cx - 6, G, cz - 6, cx - 6, G + 20, cz - 6, 2.8, 0.5, "amethyst_block", "amethyst_block", "magenta_stained_glass");
                scatter(9, 13, 3, (u, v) -> spike(u, v, 3, 4 + r.nextInt(5), 1.2, "amethyst_block", "purple_stained_glass"));
                scatter(26, 14, 1.5, (u, v) -> on(u, v, "amethyst_cluster"));
            }
            case VOLCANO -> {
                for (int h = 0; h < 15; h++) { double w = 12 - h * 0.62; world.disc(cx - 4, G + h, cz - 6, w, "basalt", "blackstone", "smooth_basalt"); if (h > 6) world.disc(cx - 4, G + h, cz - 6, w - 2.5, h < 13 ? "lava" : "air"); }
                for (int k = 0; k < 4; k++) { double a = 0.5 + k * 1.6; for (int h = 13; h > 0; h--) { double w = 12 - h * 0.62; world.ball(cx - 4 + Math.cos(a) * w, G + h, cz - 6 + Math.sin(a) * w, 0.9, "magma_block"); } }
                lumps(10, 1.7, "blackstone", "gilded_blackstone", "magma_block");
            }
            case CRIMSON -> {
                int x = cx - 6, z = cz - 9;                                 // a portal of giants
                for (int h = 0; h <= 16; h++) for (int w = -6; w <= 6; w++) { boolean rim = Math.abs(w) > 4 || h < 2 || h > 14; world.set(x + w, G + h, z, rim ? "crying_obsidian" : "purple_stained_glass"); }
                scatter(9, 13, 4, (u, v) -> fungus(u, v, "crimson_stem", "nether_wart_block"));
                scatter(40, 14, 1, (u, v) -> on(u, v, "crimson_roots"));
            }
            case WARPED -> {
                mushroom(-7, -7, 13, 8, "warped_wart_block", "shroomlight", "warped_stem");
                scatter(9, 13, 4, (u, v) -> fungus(u, v, "warped_stem", "warped_wart_block"));
                scatter(40, 14, 1, (u, v) -> on(u, v, "warped_roots"));
            }
            case END -> {
                for (int k = 0; k < 3; k++) { int x = cx - 10 + k * 9, z = cz - 10 + k % 2 * 4, h = 12 + k * 4; world.line(x, G, z, x, G + h, z, 2.2, 2.2, "obsidian"); world.set(x, G + h + 3, z, "bedrock"); world.set(x, G + h + 4, z, "end_rod"); }
                for (int s = -1; s <= 1; s += 2) world.box(cx + s * 11 - 2, G + 1, cz - 1, cx + s * 11 + 2, G + 6, cz + 3, "purpur_block");
                scatter(16, 13, 3, (u, v) -> { int y = surface(u, v), h = 3 + r.nextInt(5); world.box(cx + u, y + 1, cz + v, cx + u, y + h, cz + v, "chorus_plant[up=true,down=true]"); for (int k = 0; k < 2; k++) { int s = r.nextBoolean() ? 1 : -1; world.set(cx + u + s, y + 2 + k, cz + v, "chorus_plant[" + (s > 0 ? "west" : "east") + "=true,up=true]"); } });
            }
            case FARM -> {
                int x = cx - 11, z = cz - 11;                               // a windmill
                for (int h = 0; h < 14; h++) world.disc(x, G + 1 + h, z, 3.6 - h * 0.1, h % 5 == 4 ? "spruce_planks" : "white_concrete"); for (int h = 0; h < 5; h++) world.disc(x, G + 15 + h, z, 4 - h, "dark_oak_planks");
                for (int k = 0; k < 4; k++) { double a = 0.4 + k * Math.PI / 2; world.line(x + 1, G + 13, z + 4, x + 1 + Math.cos(a) * 9, G + 13 + Math.sin(a) * 9, z + 4, 0.5, 0.5, "stripped_oak_log"); for (int q = 3; q < 9; q++) world.set((int) Math.round(x + 1 + Math.cos(a) * q - Math.sin(a)), (int) Math.round(G + 13 + Math.sin(a) * q + Math.cos(a)), z + 4, "white_wool"); }
                String[] crop = {"wheat[age=7]", "carrots[age=7]", "potatoes[age=7]", "wheat[age=7]"};
                for (int u = -14; u <= 14; u++) for (int v = -15; v <= 14; v++) {
                    if (off(u, v) < 1.5 || !world.empty(cx + u, G + 1, cz + v)) continue;
                    if (Math.floorMod(u, 8) == 0) world.set(cx + u, G, cz + v, Math.floorMod(v, 5) == 0 ? "dirt_path" : "water"); else { world.set(cx + u, G, cz + v, "farmland[moisture=7]"); world.set(cx + u, G + 1, cz + v, crop[Math.floorMod(Math.floorDiv(u, 8), 4)]); }
                }
            }
            case PUMPKIN -> {
                int x = cx - 5, z = cz - 6;                                 // a pumpkin you could live in, with a face
                world.egg(x, G + 6, z, 8, 7, 7.5, 0.84, "orange_concrete", "orange_concrete", "orange_terracotta"); world.line(x, G + 13, z, x + 2, G + 17, z, 1.2, 0.8, "green_concrete");
                for (int s = -1; s <= 1; s += 2) for (int h = 0; h < 3; h++) world.box(x + s * 3 - (2 - h) / 2, G + 8 + h, z + 4, x + s * 3 + (2 - h) / 2, G + 8 + h, z + 9, "shroomlight");
                for (int w = -4; w <= 4; w++) world.box(x + w, G + 4 + (Math.abs(w) > 2 ? 1 : 0), z + 5, x + w, G + 4 + (Math.abs(w) > 2 ? 1 : 0) + (w & 1), z + 9, "shroomlight");
                scatter(34, 14, 1.5, (u, v) -> on(u, v, "pumpkin"));
                scatter(14, 13, 2, (u, v) -> { int y = surface(u, v); world.box(cx + u, y + 1, cz + v, cx + u + 1, y + 1 + r.nextInt(2), cz + v, "hay_block"); });
            }
            case LAGOON -> {
                pool(0, -4, 15, 12, 7, "water");
                for (int x = -14; x <= 14; x++) for (int z = -15; z <= 7; z++) {
                    int y = GROUND; while (world.kind(cx + x, y, cz + z).equals("water")) y--;
                    if (GROUND - y < 2) continue;
                    int k = r.nextInt(9);
                    if (k < 2) world.box(cx + x, y + 1, cz + z, cx + x, y + 1 + r.nextInt(2), cz + z, k == 0 ? "bubble_coral_block" : "fire_coral_block");
                    else if (k == 2 && GROUND - y > 3) { world.box(cx + x, y + 1, cz + z, cx + x, GROUND - 2, cz + z, "kelp_plant"); world.set(cx + x, GROUND - 1, cz + z, "kelp[age=25]"); }
                }
                ship(cx - 1, G + 1, cz - 6);
            }
            case TEMPLE -> {
                for (int h = 0; h < 5; h++) world.box(cx - 14 + h * 2, G + h, cz - 15 + h, cx + 10 - h * 2, G + h, cz + 3 - h * 2, h % 2 == 0 ? "prismarine_bricks" : "dark_prismarine");
                for (int x = -8; x <= 4; x += 3) for (int z = -13; z <= -5; z += 8) { world.box(cx + x, G + 5, cz + z, cx + x, G + 11, cz + z, "prismarine_bricks"); world.set(cx + x, G + 8, cz + z, "sea_lantern"); }
                for (int h = 0; h < 5; h++) world.box(cx - 10 + h, G + 12 + h, cz - 14 + h, cx + 6 - h, G + 12 + h, cz - 4 - h, h == 4 ? "sea_lantern" : "prismarine_bricks");
                for (int s = -1; s <= 1; s += 2) { world.line(cx + s * 12, G, cz + 8, cx + s * 12, G + 7, cz + 8, 1.2, 1.2, "prismarine_bricks"); world.ball(cx + s * 12, G + 9, cz + 8, 1.8, "sea_lantern"); }
            }
            case SWAMP -> {
                pool(-6, -7, 9, 8, 2, "water"); pool(10, 6, 5, 8, 2, "water"); pool(9, -10, 5, 4, 2, "water");
                for (int x = -16; x < 16; x++) for (int z = -16; z < 16; z++) if (world.kind(cx + x, G, cz + z).equals("water") && r.nextInt(5) == 0) world.air(cx + x, G + 1, cz + z, "lily_pad");
                for (int[] t : new int[][]{{-11, -11}, {-3, -13}, {-12, 6}, {12, -3}, {6, -5}}) {
                    for (int k = 0; k < 5; k++) world.line(cx + t[0] + Math.cos(k * 1.26) * 3, G, cz + t[1] + Math.sin(k * 1.26) * 3, cx + t[0], G + 5, cz + t[1], 0.5, 0.5, "mangrove_roots");
                    world.box(cx + t[0], G + 4, cz + t[1], cx + t[0], G + 10, cz + t[1], "mangrove_log"); world.egg(cx + t[0], G + 11, cz + t[1], 4.5, 2, 4.5, 0.4, "mangrove_leaves[persistent=true]");
                }
                int x = cx - 6, z = cz - 7;                                 // the hut of the witch on legs
                for (int s = -2; s <= 2; s += 4) for (int t = -2; t <= 2; t += 4) world.box(x + s, G - 1, z + t, x + s, G + 4, z + t, "spruce_log");
                world.box(x - 3, G + 5, z - 3, x + 3, G + 5, z + 3, "spruce_planks"); world.box(x - 2, G + 6, z - 2, x + 2, G + 8, z + 2, "spruce_planks"); world.box(x - 1, G + 6, z - 1, x + 1, G + 8, z + 3, "air"); for (int h = 0; h < 5; h++) world.disc(x, G + 9 + h, z, 4 - h * 0.9, "purple_terracotta");
            }
            case MINE -> {
                for (int x = -14; x <= 12; x++) for (int z = -16; z <= -3; z++) { int h = (int) Math.round((12 - Math.abs(x + 1) * 0.6) * Math.min(1, (-z - 2) / 5.0)); for (int y = 1; y <= h; y++) { int k = r.nextInt(14); world.set(cx + x, G + y, cz + z, k == 0 ? "coal_ore" : k == 1 ? "iron_ore" : k == 2 ? "copper_ore" : k < 6 ? "andesite" : "stone"); } }
                world.box(cx - 3, G + 1, cz - 16, cx + 1, G + 4, cz - 1, "air"); for (int z = -15; z <= -3; z += 4) { world.box(cx - 4, G + 1, cz + z, cx - 4, G + 4, cz + z, "oak_log"); world.box(cx + 2, G + 1, cz + z, cx + 2, G + 4, cz + z, "oak_log"); world.box(cx - 4, G + 5, cz + z, cx + 2, G + 5, cz + z, "oak_planks"); world.set(cx - 1, G + 4, cz + z, "lantern[hanging=true]"); }
                for (int z = -15; z <= 2; z++) world.set(cx - 1, G + 1, cz + z, "rail");
                lumps(11, 1.9, "stone", "coal_ore", "iron_ore", "copper_ore");
            }
            case GEMS -> {
                String[] ore = {"diamond_ore", "emerald_ore", "lapis_ore"};
                for (int k = 0; k < 3; k++) { int x = cx - 11 + k * 10, z = cz - 9 + k % 2 * 3, h = 13 + k % 2 * 6; for (int y = 0; y <= h; y++) world.disc(x, G + y, z, 5.0 * (1 - y / (h + 2.0)) + 0.4, "stone", y % 3 == 0 ? ore[k] : "stone", "andesite"); world.box(x, G + h, z, x, G + h + 2, z, new String[]{"diamond_block", "emerald_block", "lapis_block"}[k]); }
                lumps(9, 1.6, "stone", ore);
            }
            case BONES -> {
                for (int k = 0; k < 6; k++) for (int s = -1; s <= 1; s += 2) for (int t = 0; t <= 12; t++) { double a = Math.PI * t / 24; int z = cz - 14 + k * 3; world.set((int) Math.round(cx - 4 + s * Math.cos(a) * 8), (int) Math.round(G + Math.sin(a) * 11), z, "bone_block"); world.set((int) Math.round(cx - 4 + s * Math.cos(a) * 8), (int) Math.round(G + Math.sin(a) * 11) + 1, z, "bone_block"); }
                world.box(cx - 4, G + 11, cz - 15, cx - 4, G + 12, cz + 2, "bone_block[axis=z]");
                world.egg(cx + 10, G + 3, cz - 8, 4.5, 4, 4.5, 0.6, "bone_block"); for (int s = -1; s <= 1; s += 2) world.box(cx + 10 + s * 2, G + 4, cz - 5, cx + 10 + s * 2 + (s > 0 ? 0 : 0), G + 5, cz - 3, "black_concrete");
                scatter(14, 14, 1.5, (u, v) -> on(u, v, "skeleton_skull[rotation=" + r.nextInt(16) + "]"));
                scatter(12, 14, 1.5, (u, v) -> { on(u, v, "soul_lantern"); });
            }
            case SCULK -> {
                for (int h = 0; h <= 18; h++) for (int w = -7; w <= 7; w++) if (Math.abs(w) > 5 || h > 15) world.box(cx - 5 + w, G + h, cz - 11, cx - 5 + w, G + h, cz - 9, "reinforced_deepslate");
                for (int h = 1; h <= 15; h++) for (int w = -5; w <= 5; w++) if (r.nextInt(3) > 0) world.set(cx - 5 + w, G + h, cz - 10, "cyan_stained_glass");
                scatter(16, 14, 2, (u, v) -> on(u, v, "sculk_sensor")); scatter(10, 13, 2, (u, v) -> on(u, v, "sculk_shrieker"));
                scatter(12, 14, 2, (u, v) -> { on(u, v, "soul_lantern"); });
            }
            case CANDY -> {
                String[] c = {"pink_wool", "lime_wool", "light_blue_wool"};
                for (int k = 0; k < 6; k++) {                               // lollipops
                    int[] p = new int[][]{{-10, -9}, {-1, -12}, {9, -8}, {-12, 3}, {11, 5}, {-5, -4}}[k]; int h = 6 + k % 3 * 3, y = G + h + 5;
                    world.box(cx + p[0], G, cz + p[1], cx + p[0], G + h, cz + p[1], "white_concrete");
                    for (int x = -4; x <= 4; x++) for (int w = -4; w <= 4; w++) { double d = Math.hypot(x, w); if (d < 4.4) world.box(cx + p[0] + x, y + w, cz + p[1], cx + p[0] + x, y + w, cz + p[1] + 1, Math.floorMod((int) (d - Math.atan2(w, x) * 1.3), 3) == 0 ? "white_wool" : c[k % 3]); }
                }
                scatter(8, 13, 3, (u, v) -> { int y = surface(u, v), h = 3 + r.nextInt(3); for (int q = 1; q <= h; q++) world.set(cx + u, y + q, cz + v, q % 2 == 0 ? "red_concrete" : "white_concrete"); });
                scatter(12, 13, 2, (u, v) -> world.ball(cx + u, surface(u, v), cz + v, 1.3, c[r.nextInt(3)]));
            }
            case HONEY -> {
                for (int h = 0; h < 17; h++) { double w = 7.5 * Math.sqrt(1 - Math.pow((h - 7) / 11.0, 2)); world.disc(cx - 5, G + 1 + h, cz - 7, w, h % 3 == 2 ? "honey_block" : "honeycomb_block"); }
                world.egg(cx - 5, G + 6, cz + 0, 2, 2, 3, 0, "black_concrete");
                scatter(9, 13, 2.5, (u, v) -> { int y = surface(u, v); world.box(cx + u, y + 1, cz + v, cx + u, y + 2, cz + v, r.nextBoolean() ? "honeycomb_block" : "honey_block"); });
                scatter(60, 15, 1, (u, v) -> on(u, v, r.nextBoolean() ? "dandelion" : "poppy"));
            }
            case LIBRARY -> {
                for (int s = -1; s <= 1; s += 2) for (int x = 0; x <= 10; x++) { int y = G + 1 + (int) Math.round(Math.sqrt(x) * 1.1); world.box(cx - 3 + s * (x + 1), y, cz - 13, cx - 3 + s * (x + 1), y, cz - 1, "white_concrete"); world.box(cx - 3 + s * (x + 1), G + 1, cz - 13, cx - 3 + s * (x + 1), y - 1, cz - 1, x == 10 ? "brown_concrete" : "smooth_quartz"); for (int z = -11; z <= -3; z += 2) if (x > 1 && x < 10) world.set(cx - 3 + s * (x + 1), y, cz + z, "black_concrete"); }
                world.line(cx + 5, G + 5, cz - 6, cx + 11, G + 18, cz - 9, 0.9, 0.4, "red_concrete");
                scatter(13, 13, 2.5, (u, v) -> { int y = surface(u, v); world.box(cx + u, y + 1, cz + v, cx + u + 1, y + 2 + r.nextInt(2), cz + v, "bookshelf"); });
                scatter(20, 14, 1.5, (u, v) -> on(u, v, "candle[candles=4,lit=true]"));
            }
        }
    }

    private boolean free4(int u, int y, int v) { return world.empty(cx + u + 1, y, cz + v) && world.empty(cx + u - 1, y, cz + v) && world.empty(cx + u, y, cz + v + 1) && world.empty(cx + u, y, cz + v - 1) && world.empty(cx + u + 1, y + 1, cz + v) && world.empty(cx + u - 1, y + 1, cz + v); }

    private void fungus(int u, int v, String stem, String cap) {
        int y = surface(u, v), h = 6 + r.nextInt(5);
        for (int k = 0; k < 3; k++) world.disc(cx + u, y + h - 1 + k, cz + v, 3.2 - k, cap);
        for (int k = 0; k < 4; k++) world.set(cx + u + (k < 2 ? k * 4 - 2 : 0), y + h - 2, cz + v + (k > 1 ? k * 4 - 10 : 0), stem.startsWith("crimson") ? "glowstone" : "shroomlight");
        world.box(cx + u, y + 1, cz + v, cx + u, y + h, cz + v, stem);
    }

    private void ship(int x, int y, int z) {
        for (int k = -9; k <= 9; k++) { double w = 3.6 * Math.sqrt(Math.max(0, 1 - Math.pow(k / 9.6, 2))); int up = Math.abs(k) > 6 ? 2 : 0;
            for (int s = (int) -w; s <= w; s++) { world.set(x + k, y - 1, z + s, "spruce_planks"); world.set(x + k, y + 1 + up, z + s, "oak_planks"); if (Math.abs(s) >= (int) w) world.box(x + k, y, z + s, x + k, y + 2 + up, z + s, "dark_oak_planks"); } }
        for (int m = -4; m <= 4; m += 8) { world.box(x + m, y, z, x + m, y + 14, z, "stripped_spruce_log[axis=y]"); for (int h = 5; h <= 13; h++) for (int s = -4; s <= 4; s++) world.set(x + m + 1 + (h > 6 && h < 12 && Math.abs(s) < 3 ? 1 : 0), y + h, z + s, "white_wool"); }
    }
}
