package nl.kmc.tgttos.managers;

import nl.kmc.game.api.Scenery;
import nl.kmc.tgttos.models.MapKit;
import nl.kmc.tgttos.models.Obstacle;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static nl.kmc.game.api.TestArenaKit.fill;
import static nl.kmc.game.api.TestArenaKit.stand;
import static org.bukkit.Material.*;

/** Builds the six KMC maps of TGTTOS in the air, side by side. Each has its own look and its own way of getting to the chickens. The track runs along +x. */
public final class ShowMaps {

    private static final int APART = 64;

    private final MapManager maps;
    private final World w;
    private final int x0, y, z0;
    private Random rnd;
    private Scenery s;

    public ShowMaps(MapManager maps, Location anchor) {
        this.maps = maps;
        w = anchor.getWorld();
        x0 = anchor.getBlockX() - 60;
        y = anchor.getBlockY() - 20;
        z0 = anchor.getBlockZ() - APART * 5 / 2;
    }

    /** @return a place to look at the first map */
    public Location build() {
        fields(z0); cliffs(z0 + APART); lava(z0 + 2 * APART); blossom(z0 + 3 * APART); ice(z0 + 4 * APART); carousel(z0 + 5 * APART);
        return stand(w, x0 - 2, y + 1, z0, -90);
    }

    // ── The maps ──────────────────────────────────────────────────────────────

    /** Floating fields far apart: build your own bridge. */
    private void fields(int z) {
        rnd = new Random(11);
        s = new Scenery(w, 11);
        List<Location> cps = new ArrayList<>();
        start(x0, y, z, GRASS_BLOCK, MOSS_BLOCK, OAK_LOG);
        int[] shift = {-4, 5, -2};
        for (int i = 0; i < 3; i++) {
            int cx = x0 + 30 + i * 27, cz = z + shift[i];
            s.isle(cx, y, cz, 8, new Material[]{GRASS_BLOCK, GRASS_BLOCK, MOSS_BLOCK}, new Material[]{DIRT, COARSE_DIRT, STONE});
            fill(w, cx - 2, y, cz - 6, cx + 2, y, cz - 4, FARMLAND);
            for (int x = cx - 2; x <= cx + 2; x++) for (int d = cz - 6; d <= cz - 4; d++)
                w.getBlockAt(x, y + 1, d).setBlockData(WHEAT.createBlockData("[age=7]"), false);
            s.tree(cx - 3, y + 1, cz + 5, OAK_LOG, OAK_LEAVES);
            s.lamp(cx + 5, y + 1, cz - 2, OAK_FENCE, LANTERN);
            cps.add(stand(w, cx, y + 1, cz, -90));
        }
        islets(z, GRASS_BLOCK, DIRT, OAK_LOG, OAK_LEAVES);
        coop(x0 + 113, y, z, GRASS_BLOCK, OAK_FENCE);
        commit("zwevende_akkers", "Zwevende Akkers", z, y, 113, y, MapKit.BRIDGE, cps, List.of(), 6, y - 14);
    }

    /** Pillars that get higher and higher: blow yourself up with wind charges. */
    private void cliffs(int z) {
        rnd = new Random(12);
        s = new Scenery(w, 12);
        List<Location> cps = new ArrayList<>();
        start(x0, y, z, POLISHED_DEEPSLATE, DEEPSLATE_TILES, COPPER_BLOCK);
        int h = 0;
        for (int i = 0; i < 7; i++) {
            h += 4;
            int cx = x0 + 15 + i * 13, cz = z + (i % 2 == 0 ? -3 : 3);
            s.isle(cx, y + h, cz, i == 3 ? 6 : 5, new Material[]{TUFF_BRICKS, POLISHED_TUFF, CHISELED_TUFF}, new Material[]{TUFF, DEEPSLATE, COBBLED_DEEPSLATE});
            fill(w, cx, y + h - 22, cz, cx, y + h - 5, cz, OXIDIZED_COPPER);
            fill(w, cx + 3, y + h + 1, cz + 2, cx + 3, y + h + 4, cz + 2, CUT_COPPER);
            w.getBlockAt(cx + 3, y + h + 5, cz + 2).setType(LIGHTNING_ROD, false);
            w.getBlockAt(cx + 3, y + h, cz + 2).setType(SEA_LANTERN, false);
            if (i % 2 == 1) cps.add(stand(w, cx, y + h + 1, cz, -90));
        }
        for (int i = 0; i < 26; i++) {                                    // thunder clouds
            int cx = x0 + rnd.nextInt(125), cy = y + 34 + rnd.nextInt(14), cz = z + rnd.nextInt(50) - 25;
            for (int j = 0; j < 40; j++) w.getBlockAt(cx + rnd.nextInt(9), cy + rnd.nextInt(2), cz + rnd.nextInt(6)).setType(rnd.nextInt(3) == 0 ? LIGHT_GRAY_STAINED_GLASS : GRAY_STAINED_GLASS, false);
        }
        coop(x0 + 107, y + h, z, POLISHED_DEEPSLATE, DARK_OAK_FENCE);
        commit("stormkliffen", "Stormkliffen", z, y, 107, y + h, MapKit.WIND, cps, List.of(), 5, y - 14);
    }

    /** Jump off a tower above a volcano and glide through the rings. */
    private void lava(int z) {
        rnd = new Random(13);
        s = new Scenery(w, 13);
        int up = y + 48;
        start(x0, up, z, BLACKSTONE, POLISHED_BLACKSTONE, GILDED_BLACKSTONE);
        for (int d = 1; d < 58; d++) fill(w, x0 - 5, up - d, z - 3, x0 - 1, up - d, z + 3, d % 9 == 0 ? GILDED_BLACKSTONE : d % 3 == 0 ? BASALT : BLACKSTONE);
        int mid = y + 24;
        s.isle(x0 + 78, mid, z, 9, new Material[]{BLACKSTONE, BASALT, POLISHED_BLACKSTONE}, new Material[]{BASALT, NETHERRACK, MAGMA_BLOCK});
        s.gate(x0 + 78, mid + 1, z, 6, 7, SHROOMLIGHT);
        List<Obstacle> rings = new ArrayList<>();
        int[][] r = {{18, 41, 0}, {36, 36, 7}, {54, 31, -5}, {98, 18, 5}, {116, 13, -5}, {134, 7, 0}};
        for (int[] p : r) rings.add(new Obstacle(Obstacle.Kind.RING, x0 + p[0], y + p[1], z + p[2] + 0.5, -90, 4, 80, 0));
        for (int i = 0; i < 38; i++) {                                    // columns of rock, some with lava running down
            int cx = x0 + 12 + rnd.nextInt(130), side = rnd.nextBoolean() ? 1 : -1, cz = z + side * (13 + rnd.nextInt(13));
            int high = y - 14 + rnd.nextInt(52), rad = 1 + rnd.nextInt(3);
            for (int cy = y - 16; cy <= high; cy++) {
                int q = Math.max(1, rad - (cy > high - 6 ? 1 : 0));
                for (int a = -q; a <= q; a++) for (int b = -q; b <= q; b++)
                    if (a * a + b * b <= q * q + 1) w.getBlockAt(cx + a, cy, cz + b).setType(rnd.nextInt(14) == 0 ? MAGMA_BLOCK : rnd.nextInt(3) == 0 ? BLACKSTONE : BASALT, false);
                if (i % 3 == 0) w.getBlockAt(cx, cy, cz - side * (rad + 1)).setType(LAVA, false);
            }
        }
        for (int a = -2; a <= 150; a++) for (int b = -28; b <= 28; b++)   // the lake
            w.getBlockAt(x0 + a, y - 17, z + b).setType(rnd.nextInt(6) == 0 ? MAGMA_BLOCK : rnd.nextInt(7) == 0 ? SHROOMLIGHT : BLACKSTONE, false);
        coop(x0 + 154, y, z, BLACKSTONE, CRIMSON_FENCE);
        commit("lavavlucht", "Lavavlucht", z, up, 154, y, MapKit.ELYTRA, List.of(stand(w, x0 + 78, mid + 1, z, -90)), rings, 9, y - 12);
    }

    /** Narrow bridges full of hammers, and everybody has a stick to push with. */
    private void blossom(int z) {
        rnd = new Random(14);
        s = new Scenery(w, 14);
        Material[] top = {CHERRY_PLANKS, CHERRY_PLANKS, STRIPPED_CHERRY_LOG}, under = {CHERRY_WOOD, CALCITE, DIORITE};
        start(x0, y, z, CHERRY_PLANKS, PINK_CONCRETE, CHERRY_LOG);
        List<Obstacle> hammers = new ArrayList<>();
        int[] plaza = {38, 74};
        for (int cx : plaza) {
            s.isle(x0 + cx, y, z, 9, top, under);
            for (int e = -1; e <= 1; e += 2) {
                s.tree(x0 + cx, y + 1, z + e * 7, CHERRY_LOG, CHERRY_LEAVES);
                s.lamp(x0 + cx + 6, y + 1, z + e * 4, CHERRY_FENCE, SEA_LANTERN);
            }
        }
        for (int lane = -1; lane <= 1; lane++) bridge(6, 31, z + lane * 5, 1);
        for (int lane = -1; lane <= 1; lane += 2) bridge(45, 67, z + lane * 4, 1);
        bridge(81, 106, z, 2);
        int[] at = {15, 24, 52, 60, 87, 94, 101};
        for (int i = 0; i < at.length; i++) {
            int hx = x0 + at[i];
            for (int e = -1; e <= 1; e += 2) fill(w, hx, y - 3, z + e * 10, hx, y + 13, z + e * 10, STRIPPED_CHERRY_LOG);
            fill(w, hx, y + 13, z - 10, hx, y + 13, z + 10, CHERRY_LOG);
            int[] lanes = at[i] < 40 ? new int[]{-5, 0, 5} : at[i] < 70 ? new int[]{-4, 4} : new int[]{0};
            for (int l = 0; l < lanes.length; l++)
                hammers.add(new Obstacle(Obstacle.Kind.SWING, hx + 0.5, y + 13, z + lanes[l] + 0.5, -90, 10.4, 76 + 8 * (i % 3), i * 0.2 + l * 0.33));
        }
        islets(z, PINK_CONCRETE_POWDER, CALCITE, CHERRY_LOG, CHERRY_LEAVES);
        coop(x0 + 112, y, z, CHERRY_PLANKS, CHERRY_FENCE);
        commit("bloesembrug", "Bloesembrug", z, y, 112, y, MapKit.PUSH, List.of(stand(w, x0 + 38, y + 1, z, -90), stand(w, x0 + 74, y + 1, z, -90)), hammers, 7, y - 12);
    }

    /** A winding channel of ice, by boat. */
    private void ice(int z) {
        rnd = new Random(15);
        s = new Scenery(w, 15);
        start(x0, y, z, PACKED_ICE, BLUE_ICE, SPRUCE_LOG);
        List<Location> cps = new ArrayList<>();
        for (int i = 6; i <= 138; i++) {
            int x = x0 + i, cz = z + bend(i), half = i < 12 ? 8 - (i - 6) / 2 : 5;
            fill(w, x, y - 1, cz - half - 1, x, y - 1, cz + half + 1, PACKED_ICE);
            for (int d = 2; d < 6; d++) if (half + 1 - d * 2 > 0) fill(w, x, y - d, cz - half - 1 + d * 2, x, y - d, cz + half + 1 - d * 2, rnd.nextInt(4) == 0 ? PACKED_ICE : SNOW_BLOCK);
            fill(w, x, y, cz - half, x, y, cz + half, BLUE_ICE);
            for (int e = -1; e <= 1; e += 2) {
                fill(w, x, y, cz + e * (half + 1), x, y + 1 + (i % 7 == 0 ? 1 : 0), cz + e * (half + 1), i % 7 == 0 ? SEA_LANTERN : SNOW_BLOCK);
                fill(w, x, y, cz + e * (half + 2), x, y + 1, cz + e * (half + 2), SNOW_BLOCK);
            }
            if (i % 22 == 0) {                                            // an arch of ice
                for (int a = 0; a <= 180; a += 6) {
                    int az = cz + (int) Math.round(Math.cos(Math.toRadians(a)) * (half + 2)), ay = y + 1 + (int) Math.round(Math.sin(Math.toRadians(a)) * 8);
                    fill(w, x, ay, az, x + 1, ay, az, a % 30 == 0 ? SEA_LANTERN : PACKED_ICE);
                }
            }
            if (i > 20 && i < 130 && i % 15 == 0) fill(w, x, y + 1, cz + (i % 2 == 0 ? 2 : -2), x + 1, y + 3, cz + (i % 2 == 0 ? 3 : -3), PACKED_ICE);
        }
        for (int i : new int[]{50, 95}) cps.add(stand(w, x0 + i, y + 1, z + bend(i), -90));
        islets(z, SNOW_BLOCK, PACKED_ICE, SPRUCE_LOG, SPRUCE_LEAVES);
        coop(x0 + 144, y, z + bend(138), SNOW_BLOCK, SPRUCE_FENCE);
        commit("ijsrivier", "IJsrivier", z, y, 144, y, MapKit.BOAT, cps, List.of(), 6, y - 12, bend(138));
    }

    private static int bend(int i) { return (int) Math.round(9 * Math.sin((i - 6) / 17.0)); }

    /** A row of spinning carousels: only your legs. */
    private void carousel(int z) {
        rnd = new Random(16);
        s = new Scenery(w, 16);
        Material[][] c = {{RED_CONCRETE, WHITE_CONCRETE}, {ORANGE_CONCRETE, YELLOW_CONCRETE}, {LIME_CONCRETE, WHITE_CONCRETE}, {LIGHT_BLUE_CONCRETE, WHITE_CONCRETE}, {MAGENTA_CONCRETE, PINK_CONCRETE}};
        start(x0, y, z, WHITE_CONCRETE, RED_CONCRETE, QUARTZ_PILLAR);
        List<Obstacle> spin = new ArrayList<>();
        List<Location> cps = new ArrayList<>();
        for (int i = 0; i < c.length; i++) {
            int cx = x0 + 18 + i * 22, r = 7;
            for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++) {
                double d = Math.sqrt(a * a + b * b);
                if (d > r + 0.4) continue;
                int slice = (int) Math.floor((Math.atan2(b, a) + Math.PI) / Math.PI * 6);
                w.getBlockAt(cx + a, y, z + b).setType(d < 1.5 ? GOLD_BLOCK : d > r - 0.7 ? GLOWSTONE : c[i][slice % 2], false);
                if (d < r - 1) w.getBlockAt(cx + a, y - 1, z + b).setType(c[i][0], false);
                if (d < r - 3) w.getBlockAt(cx + a, y - 2, z + b).setType(QUARTZ_BLOCK, false);
            }
            fill(w, cx, y - 9, z, cx, y - 3, z, QUARTZ_PILLAR);
            spin.add(new Obstacle(Obstacle.Kind.SPIN, cx + 0.5, y + 1.45, z + 0.5, -90, 6.8, 100 - i * 10, i * 0.15));
            if (i < 4) fill(w, cx + 10, y, z + (i % 2 == 0 ? -2 : 1), cx + 11, y, z + (i % 2 == 0 ? -1 : 2), GLOWSTONE);      // a jump of two and one of three
            if (i == 1 || i == 3) cps.add(stand(w, cx - 5, y + 1, z, -90));
        }
        fill(w, x0 + 8, y, z - 1, x0 + 9, y, z + 1, WHITE_CONCRETE);
        for (int i = 0; i < 14; i++) {                                    // balloons
            int bx = x0 + rnd.nextInt(110), by = y + 8 + rnd.nextInt(16), bz = z + (rnd.nextBoolean() ? 1 : -1) * (13 + rnd.nextInt(11));
            Material m = c[rnd.nextInt(5)][0];
            for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) for (int h = -2; h <= 3; h++)
                if (a * a + b * b + h * h * 0.7 <= 5.2) w.getBlockAt(bx + a, by + h, bz + b).setType(m, false);
            for (int h = 3; h < 7; h++) w.getBlockAt(bx, by - h, bz).setType(OAK_FENCE, false);
        }
        coop(x0 + 122, y, z, WHITE_CONCRETE, OAK_FENCE);
        commit("draaimolens", "Draaimolens", z, y, 122, y, MapKit.NONE, cps, spin, 3, y - 12);
    }

    // ── Pieces ────────────────────────────────────────────────────────────────

    private void commit(String id, String name, int z, int startY, int length, int endY, MapKit kit, List<Location> cps, List<Obstacle> obstacles, double cpRadius, int voidY) {
        commit(id, name, z, startY, length, endY, kit, cps, obstacles, cpRadius, voidY, 0);
    }

    private void commit(String id, String name, int z, int startY, int length, int endY, MapKit kit, List<Location> cps, List<Obstacle> obstacles, double cpRadius, int voidY, int endShift) {
        var p = maps.getPartial(id);
        p.displayName = name;
        p.world = w;
        p.startSpawns.clear();
        for (int row = 0; row < 4; row++) for (int i = 0; i < 8; i++) p.startSpawns.add(stand(w, x0 + 3 - row * 2, startY + 1, z - 7 + i * 2, -90));
        p.checkpoints.clear();
        p.checkpoints.addAll(cps);
        int fx = x0 + length, fz = z + endShift;
        p.finishPos1 = new Location(w, fx - 2, endY + 1, fz - 5);
        p.finishPos2 = new Location(w, fx + 4, endY + 2, fz + 5);
        p.voidY = voidY;
        p.kit = kit;
        p.obstacles = obstacles;
        p.checkpointRadius = cpRadius;
        p.twists = kit == MapKit.NONE || kit == MapKit.PUSH ? List.of("speed", "dark", "heavy") : kit == MapKit.BRIDGE ? List.of("speed", "leap") : List.of();
        p.variants = List.of("golden", "backstep");
        maps.commitPartial(id);
    }

    /** Small islands beside and below the track, so there is a world around it. */
    private void islets(int z, Material top, Material under, Material log, Material leaves) {
        for (int i = 0; i < 12; i++) {
            int cx = x0 + 4 + i * 11 + rnd.nextInt(5), cz = z + (i % 2 == 0 ? 1 : -1) * (21 + rnd.nextInt(5)), cy = y - 7 + rnd.nextInt(16), r = 2 + rnd.nextInt(2);
            s.isle(cx, cy, cz, r, new Material[]{top}, new Material[]{under});
            if (r == 3 || i % 3 == 0) s.tree(cx, cy + 1, cz, log, leaves);
        }
    }

    private void start(int cx, int cy, int cz, Material floor, Material check, Material post) {
        for (int a = -5; a <= 5; a++) for (int b = -9; b <= 9; b++) {
            boolean line = a == 5;
            w.getBlockAt(cx + a, cy, cz + b).setType(line ? (b % 2 == 0 ? BLACK_CONCRETE : WHITE_CONCRETE) : (a + b) % 4 == 0 ? check : floor, false);
            int deep = (int) Math.round(4 - Math.abs(b) / 3.0);
            for (int h = 1; h <= deep; h++) w.getBlockAt(cx + a, cy - h, cz + b).setType(floor == GRASS_BLOCK ? DIRT : floor, false);
        }
        s.gate(cx + 5, cy + 1, cz, 9, 7, post);
        for (int b = -8; b <= 8; b++) w.getBlockAt(cx + 5, cy + 7, cz + b).setType(b % 2 == 0 ? LIME_CONCRETE : WHITE_CONCRETE, false);
        fill(w, cx - 6, cy, cz - 9, cx - 6, cy + 1, cz + 9, post);
    }

    private void bridge(int from, int to, int cz, int half) {
        for (int i = from; i <= to; i++) {
            fill(w, x0 + i, y, cz - half, x0 + i, y, cz + half, i % 6 == 0 ? STRIPPED_CHERRY_LOG : CHERRY_PLANKS);
            if (i % 6 == 0) fill(w, x0 + i, y - 1, cz, x0 + i, y - 3, cz, CHERRY_LOG);
        }
    }

    /** The finish: a chicken run with a golden gate and a giant chicken behind it. */
    private void coop(int cx, int cy, int cz, Material floor, Material fence) {
        for (int a = -5; a <= 11; a++) for (int b = -7; b <= 7; b++) {
            w.getBlockAt(cx + a, cy, cz + b).setType(a == -5 ? (b % 2 == 0 ? GOLD_BLOCK : BLACK_CONCRETE) : a < 6 && Math.abs(b) < 6 && rnd.nextInt(3) > 0 ? HAY_BLOCK : floor, false);
            for (int h = 1; h <= 4 - Math.abs(b) / 3; h++) w.getBlockAt(cx + a, cy - h, cz + b).setType(floor == GRASS_BLOCK ? DIRT : floor, false);
        }
        for (int a = -4; a <= 5; a++) for (int e = -1; e <= 1; e += 2) w.getBlockAt(cx + a, cy + 1, cz + e * 6).setType(fence, true);
        s.gate(cx - 5, cy + 1, cz, 7, 8, GOLD_BLOCK);
        for (int b = -6; b <= 6; b++) w.getBlockAt(cx - 5, cy + 7, cz + b).setType(b % 2 == 0 ? YELLOW_CONCRETE : WHITE_CONCRETE, false);
        int bx = cx + 6;                                                  // the chicken looks at whoever arrives
        for (int e = -1; e <= 1; e += 2) { fill(w, bx + 2, cy + 1, cz + e, bx + 2, cy + 3, cz + e, YELLOW_CONCRETE); fill(w, bx + 1, cy + 1, cz + e, bx + 1, cy + 1, cz + e, YELLOW_CONCRETE); }
        fill(w, bx, cy + 4, cz - 2, bx + 4, cy + 7, cz + 2, WHITE_CONCRETE);
        for (int e = -1; e <= 1; e += 2) fill(w, bx + 1, cy + 5, cz + e * 3, bx + 3, cy + 7, cz + e * 3, SMOOTH_QUARTZ);
        fill(w, bx - 1, cy + 7, cz - 1, bx + 1, cy + 11, cz + 1, WHITE_CONCRETE);
        for (int e = -1; e <= 1; e += 2) w.getBlockAt(bx - 1, cy + 10, cz + e).setType(BLACK_CONCRETE, false);
        fill(w, bx - 3, cy + 9, cz - 1, bx - 2, cy + 9, cz + 1, ORANGE_CONCRETE);
        fill(w, bx - 2, cy + 7, cz, bx - 2, cy + 8, cz, RED_CONCRETE);
        fill(w, bx - 1, cy + 12, cz, bx + 1, cy + 12, cz, RED_CONCRETE);
        fill(w, bx + 5, cy + 7, cz - 1, bx + 5, cy + 9, cz + 1, WHITE_CONCRETE);
    }

}
