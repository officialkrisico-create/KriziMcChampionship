package nl.kmc.adventure.managers;

import nl.kmc.adventure.AdventureEscapePlugin;
import nl.kmc.game.api.Scenery;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.type.Slab;

import java.util.Random;

import static nl.kmc.game.api.TestArenaKit.fill;
import static nl.kmc.game.api.TestArenaKit.stand;
import static org.bukkit.Material.*;

/**
 * The KMC circuit for Adventure Escape, a closed lap in the air: speed pads on the straight, a launch over a gap, a climb up the mountain, a flight with an
 * elytra, a canal to shoot through with a trident and a slalom back to the line.
 */
public final class AceTrack {

    private static final int HALF = 5, TOP = 18;

    private final AdventureEscapePlugin plugin;
    private final World w;
    private final int ox, oy, oz;
    private final Scenery scenery;
    private final Random rnd = new Random(5);
    private int drawn;

    public AceTrack(AdventureEscapePlugin plugin, Location anchor) {
        this.plugin = plugin;
        w = anchor.getWorld();
        ox = anchor.getBlockX() - 30; oy = anchor.getBlockY(); oz = anchor.getBlockZ() - 48;
        scenery = new Scenery(w, 5);
    }

    public Location build() {
        world();
        line(-10, 0, 1, 0, 80, 0, 0);
        arc(70, 25, -90, 0, 0, 0);
        line(95, 25, 0, 1, 45, 0, TOP);
        arc(70, 70, 0, 90, TOP, TOP);
        line(70, 95, -1, 0, 6, TOP, TOP);
        line(8, 95, -1, 0, 18, 2, 2);
        arc(-10, 70, 90, 180, 2, 0);
        line(-35, 70, 0, -1, 45, 0, 0);
        arc(-10, 25, 180, 270, 0, 0);
        details();
        arena();
        return stand(w, ox + 8, oy + 1, oz, -90);
    }

    // ── The road ──────────────────────────────────────────────────────────────

    private void line(double x, double z, int dx, int dz, int length, double h1, double h2) {
        for (double i = 0; i <= length; i += 0.5) slice(x + dx * i, z + dz * i, -dz, dx, h1 + (h2 - h1) * i / length);
    }

    private void arc(double cx, double cz, double from, double to, double h1, double h2) {
        int n = 90;
        for (int i = 0; i <= n; i++) {
            double a = Math.toRadians(from + (to - from) * i / n);
            slice(cx + Math.cos(a) * 25, cz + Math.sin(a) * 25, Math.cos(a), Math.sin(a), h1 + (h2 - h1) * i / n);
        }
    }

    /** One slice of road across the track; half heights get a slab, so climbing never needs a jump. */
    private void slice(double x, double z, double nx, double nz, double h) {
        double half = Math.round(h * 2) / 2.0;
        int y = oy + (int) Math.floor(half);
        drawn++;
        for (double o = -HALF; o <= HALF; o += 0.5) {
            int bx = ox + (int) Math.round(x + nx * o), bz = oz + (int) Math.round(z + nz * o);
            boolean curb = Math.abs(o) > HALF - 0.8;
            Material m = curb ? (drawn / 6 % 2 == 0 ? RED_CONCRETE : WHITE_CONCRETE) : Math.abs(o) < 0.4 && drawn / 8 % 2 == 0 ? WHITE_CONCRETE : GRAY_CONCRETE;
            w.getBlockAt(bx, y, bz).setType(m, false);
            w.getBlockAt(bx, y - 1, bz).setType(LIGHT_GRAY_CONCRETE, false);
            if (Math.abs(o) < 3) w.getBlockAt(bx, y - 2, bz).setType(drawn / 6 % 4 == 0 ? SEA_LANTERN : GRAY_CONCRETE, false);
            for (int up = 1; up <= 3; up++) w.getBlockAt(bx, y + up, bz).setType(AIR, false);
            if (half % 1 != 0) {
                Slab slab = (Slab) (curb ? QUARTZ_SLAB : SMOOTH_STONE_SLAB).createBlockData();
                w.getBlockAt(bx, y + 1, bz).setBlockData(slab, false);
            }
        }
    }

    /** A row of effect blocks across the road that runs along x (or along z when {@code alongZ}). */
    private void pads(int x, int h, int z, boolean alongZ, Material m, int half) {
        if (alongZ) fill(w, ox + x - half, oy + h, oz + z, ox + x + half, oy + h, oz + z + 1, m);
        else fill(w, ox + x, oy + h, oz + z - half, ox + x + 1, oy + h, oz + z + half, m);
    }

    private void details() {
        for (int b = -HALF; b <= HALF; b++) for (int a = 0; a < 2; a++)
            w.getBlockAt(ox + a, oy, oz + b).setType((a + b & 1) == 0 ? BLACK_CONCRETE : WHITE_CONCRETE, false);
        // the straight: speed, then a launch over a gap
        pads(24, 0, 0, false, WHITE_GLAZED_TERRACOTTA, 3);
        fill(w, ox + 42, oy - 2, oz - HALF - 1, ox + 53, oy + 3, oz + HALF + 1, AIR);
        pads(39, 0, 0, false, BLUE_GLAZED_TERRACOTTA, 4);
        fill(w, ox + 41, oy, oz - HALF, ox + 41, oy, oz + HALF, ORANGE_CONCRETE);
        // the climb: the short side has mud on it
        pads(95, 0, 24, true, YELLOW_GLAZED_TERRACOTTA, 3);
        fill(w, ox + 91, oy + 9, oz + 47, ox + 93, oy + 9, oz + 47, MAGENTA_GLAZED_TERRACOTTA);
        // the cliff: wings for everybody
        pads(67, TOP, 95, false, LIGHT_BLUE_GLAZED_TERRACOTTA, HALF);
        fill(w, ox + 64, oy + TOP, oz + 95 - HALF, ox + 64, oy + TOP, oz + 95 + HALF, ORANGE_CONCRETE);
        fill(w, ox - 9, oy + 2, oz + 86, ox + 10, oy + 2, oz + 104, SMOOTH_QUARTZ);          // a big place to land
        for (int r = 8; r > 0; r -= 2) for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++)
            if (a * a + b * b <= r * r + 1) w.getBlockAt(ox + 1 + a, oy + 2, oz + 95 + b).setType(r % 4 == 0 ? RED_CONCRETE : WHITE_CONCRETE, false);
        // the canal
        pads(-35, 0, 70, true, GRAY_GLAZED_TERRACOTTA, 4);
        pads(-35, 0, 67, true, LIME_GLAZED_TERRACOTTA, 4);
        fill(w, ox - 41, oy - 5, oz + 28, ox - 29, oy - 1, oz + 64, PRISMARINE_BRICKS);
        fill(w, ox - 41, oy, oz + 28, ox - 29, oy + 1, oz + 64, DARK_PRISMARINE);
        fill(w, ox - 39, oy - 4, oz + 29, ox - 31, oy, oz + 63, WATER);
        fill(w, ox - 39, oy + 1, oz + 28, ox - 31, oy + 1, oz + 64, AIR);
        fill(w, ox - 39, oy, oz + 28, ox - 31, oy, oz + 28, SMOOTH_QUARTZ);
        fill(w, ox - 39, oy, oz + 64, ox - 31, oy, oz + 64, SMOOTH_QUARTZ);
        for (int z = 31; z <= 63; z += 4) fill(w, ox - 39, oy - 5, oz + z, ox - 31, oy - 5, oz + z, SEA_LANTERN);
        for (int z = 36; z <= 60; z += 12) {                                                    // arches over the water
            for (int a = 0; a <= 180; a += 5)
                w.getBlockAt(ox - 35 + (int) Math.round(Math.cos(Math.toRadians(a)) * 6), oy + 1 + (int) Math.round(Math.sin(Math.toRadians(a)) * 6), oz + z).setType(a % 30 == 0 ? SEA_LANTERN : DARK_PRISMARINE, false);
        }
        // the slalom back
        for (int i = 0; i < 2; i++) {
            int x = ox - 9 + i * 6;
            fill(w, x, oy + 1, i == 0 ? oz - HALF : oz, x, oy + 2, i == 0 ? oz : oz + HALF, i == 0 ? RED_CONCRETE : WHITE_CONCRETE);
        }
    }

    // ── The world around it ───────────────────────────────────────────────────

    private void world() {
        Material[] grass = {GRASS_BLOCK, GRASS_BLOCK, MOSS_BLOCK}, earth = {DIRT, STONE, ANDESITE};
        // the mountain in the corner carries the climb
        for (int i = 0; i < 5; i++) scenery.isle(ox + 74 + rnd.nextInt(8), oy + 13 - i * 6, oz + 72 + rnd.nextInt(8), 15 + i * 2, grass, earth);
        for (int i = 0; i < 9; i++) {
            double a = i * 0.7;
            scenery.tree(ox + 76 + (int) (Math.cos(a) * 9), oy + 14, oz + 74 + (int) (Math.sin(a) * 9), SPRUCE_LOG, SPRUCE_LEAVES);
        }
        int[][] isles = {{30, 45, 13}, {5, 45, 8}, {55, 30, 8}, {-60, 45, 9}, {30, 118, 8}, {118, 30, 9}, {20, -24, 9}, {60, -24, 8}, {-28, -8, 7}, {-22, 108, 7}};
        for (int[] p : isles) {
            int h = -5 + rnd.nextInt(7);
            scenery.isle(ox + p[0], oy + h, oz + p[1], p[2], grass, earth);
            for (int i = 0; i < p[2] / 3; i++) {
                double a = i * 2.2 + p[0];
                scenery.tree(ox + p[0] + (int) (Math.cos(a) * p[2] * 0.6), oy + h + 1, oz + p[1] + (int) (Math.sin(a) * p[2] * 0.6), i % 2 == 0 ? OAK_LOG : BIRCH_LOG, i % 2 == 0 ? OAK_LEAVES : BIRCH_LEAVES);
            }
        }
        // stands along the straight
        Material[] seats = {RED_CONCRETE, YELLOW_CONCRETE, LIME_CONCRETE, LIGHT_BLUE_CONCRETE};
        for (int e = -1; e <= 1; e += 2) for (int row = 0; row < 5; row++) {
            fill(w, ox - 2, oy - 2 + row, oz + e * (10 + row), ox + 32, oy + 1 + row, oz + e * (10 + row), SMOOTH_STONE);
            for (int x = -2; x <= 32; x++) w.getBlockAt(ox + x, oy + 1 + row, oz + e * (10 + row)).setType(seats[(x + 2) / 9 % 4], false);
        }
        for (int e = -1; e <= 1; e += 2) for (int x = 0; x <= 30; x += 10) fill(w, ox + x, oy - 12, oz + e * 12, ox + x, oy - 3, oz + e * 12, IRON_BLOCK);
        // the start: a big gate in the KMC colours
        scenery.gate(ox, oy + 1, oz, 8, 10, GOLD_BLOCK);
        fill(w, ox, oy + 8, oz - 7, ox, oy + 9, oz + 7, BLACK_CONCRETE);
        for (int b = -7; b <= 7; b++) w.getBlockAt(ox, oy + 8 + (b & 1), oz + b).setType(WHITE_CONCRETE, false);
        // rocks to fly between
        for (int[] p : new int[][]{{50, 90, 10}, {44, 101, 14}, {32, 88, 8}, {24, 99, 9}, {16, 90, 4}})
            scenery.isle(ox + p[0], oy + p[2] - 4, oz + p[1], 2, new Material[]{MOSS_BLOCK}, earth);
        for (int x = -1; x <= 1; x += 2) for (int z = 20; z <= 70; z += 10) scenery.lamp(ox - 35 + x * 8, oy + 1, oz + z, IRON_BARS, SEA_LANTERN);
    }

    // ── What the game needs to know ───────────────────────────────────────────

    private void arena() {
        var am = plugin.getArenaManager();
        am.setRaceWorld(w);
        am.setLaps(3);
        am.clearSpawns();
        for (int i = 0; i < 32; i++) am.addSpawn(stand(w, ox + 14 - (i / 5) * 2, oy + 1, oz - 4 + (i % 5) * 2, -90));
        am.setStartlinePos1(new Location(w, ox + 17, oy, oz - HALF));
        am.setStartlinePos2(new Location(w, ox + 17, oy + 4, oz + HALF));
        am.setFinishlinePos1(new Location(w, ox, oy, oz - HALF));
        am.setFinishlinePos2(new Location(w, ox + 1, oy + 6, oz + HALF));
        am.clearCheckpoints();
        int[][] cp = {{57, 0, 0, 1, 6}, {95, 45, 8, 0, 6}, {74, 95, TOP, 1, 6}, {-7, 95, 2, 1, 16}, {-35, 24, 0, 0, 6}};
        for (int i = 0; i < cp.length; i++) {
            int[] c = cp[i];
            int across = i == 3 ? 9 : HALF, ax = c[3] == 1 ? 1 : across, az = c[3] == 1 ? across : 1;
            am.addOrUpdateCheckpoint(i + 1, new Location(w, ox + c[0] - ax, oy + c[2], oz + c[1] - az), new Location(w, ox + c[0] + ax, oy + c[2] + c[4], oz + c[1] + az));
        }
        // whoever falls comes back at his last checkpoint
        var cm = plugin.getCheckpointManager();
        cm.setOrCreate("start", new Location(w, ox + 10, oy + 1, oz, -90, 0));
        cm.addOob("start", "leegte", new Location(w, ox - 120, oy - 60, oz - 120), new Location(w, ox + 180, oy - 13, oz + 180));
    }
}
