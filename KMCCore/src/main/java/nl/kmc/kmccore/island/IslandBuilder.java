package nl.kmc.kmccore.island;

import org.bukkit.Axis;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.Orientable;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Random;

import static nl.kmc.kmccore.island.IslandPlan.*;

/** Builds the island, a few chunks per tick, so the server keeps running. */
final class IslandBuilder {

    private static final long NANOS_PER_TICK = 22_000_000L;

    private final World w;
    private final Random rnd = new Random(2027);

    private IslandBuilder(World w) { this.w = w; }

    static void build(Plugin plugin, World w, Runnable done) {
        IslandBuilder b = new IslandBuilder(w);
        int x0 = WEST >> 4, x1 = EAST >> 4, z0 = NORTH >> 4, z1 = SOUTH >> 4, wide = x1 - x0 + 1, all = wide * (z1 - z0 + 1);
        new BukkitRunnable() {
            int next;
            @Override public void run() {
                long until = System.nanoTime() + NANOS_PER_TICK;
                while (next < all && System.nanoTime() < until) { b.chunk(x0 + next % wide, z0 + next / wide); next++; }
                if (next < all) return;
                cancel();
                b.boardwalk();
                b.paths();
                b.plants();
                b.wreck();
                b.parkour();
                done.run();
            }
        }.runTaskTimer(plugin, 1, 1);
    }

    private void set(int x, int y, int z, Material m) { w.getBlockAt(x, y, z).setType(m, false); }
    private void set(int x, int y, int z, BlockData d) { w.getBlockAt(x, y, z).setBlockData(d, false); }

    private void box(int x1, int y1, int z1, int x2, int y2, int z2, Material m) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) set(x, y, z, m);
    }

    // ── Ground and water ──────────────────────────────────────────────────────

    private void chunk(int cx, int cz) {
        var chunk = w.getChunkAt(cx, cz);
        for (int a = 0; a < 16; a++) for (int b = 0; b < 16; b++) {
            int x = cx * 16 + a, z = cz * 16 + b, top = top(x, z);
            boolean pool = lagoon(x, z);
            double e = inland(x, z);
            int from = e > 2 ? 56 : SEA - 4, water = pool ? GROUND - 1 : SEA;
            // always stone under the sand: loose sand would fall out of the world and take the sea with it
            for (int y = from; y <= Math.max(GROUND + 20, top); y++) {
                Material m = y < top - 2 ? Material.STONE : y < top ? (e < 12 || pool ? Material.SANDSTONE : Material.DIRT) : y == top ? surface(x, z, e, pool) : y <= water && (pool || top < SEA) ? Material.WATER : Material.AIR;
                var block = chunk.getBlock(a, y, b);
                if (block.getType() != m) block.setType(m, false);
            }
        }
    }

    private Material surface(int x, int z, double e, boolean pool) {
        if (pool) return (x * 7 + z * 3) % 5 == 0 ? Material.PRISMARINE : Material.SAND;
        if (e < 9.5 || z > 117) return Material.SAND;
        boolean plaza = Math.abs(x) <= 26 && z >= -48 && z < LAGOON_FROM && Math.hypot(Math.max(0, Math.abs(x) - 18), Math.max(0, Math.max(-40 - z, z - 0))) <= 8;
        if (plaza) { double r = Math.hypot(x, z + 22); return (int) r % 7 == 0 ? Material.STRIPPED_SPRUCE_WOOD : (x * 31 + z * 17 & 7) == 0 ? Material.PACKED_MUD : Material.SMOOTH_SANDSTONE; }
        return Material.GRASS_BLOCK;
    }

    private void boardwalk() {
        for (int z = LAGOON_FROM - 2; z <= LAGOON_TO + 2; z++) for (int x = -2; x <= 2; x++) {
            set(x, GROUND, z, Math.abs(x) == 2 ? Material.STRIPPED_SPRUCE_LOG : Material.SPRUCE_PLANKS);
            if (Math.abs(x) == 2 && lagoon(x, z) && z % 8 == 2) { int side = x < 0 ? -3 : 3; for (int y = 59; y <= GROUND; y++) set(side, y, z, Material.SPRUCE_LOG); lamp(side, z); }   // beside it, so the whole width is free
        }
    }

    // ── Paths and lamps ───────────────────────────────────────────────────────

    private void paths() {
        for (int x = -16; x <= 16; x++) for (int z = LAGOON_TO + 1; z <= 100; z++) {
            double d = toPath(x + 0.5, z + 0.5);
            if (d <= 2.3 && top(x, z) == GROUND) set(x, GROUND, z, (x * 13 + z * 7 & 3) == 0 ? Material.COARSE_DIRT : Material.DIRT_PATH);
        }
        for (int x = -12; x <= 12; x++) for (int z = (int) RULES_Z - 12; z <= RULES_Z + 12; z++) {
            double r = Math.hypot(x, z + 0.5 - RULES_Z);
            if (r <= 12) set(x, GROUND, z, r > 11 ? Material.STRIPPED_SPRUCE_WOOD : ((int) r & 1) == 0 ? Material.SMOOTH_SANDSTONE : Material.CUT_SANDSTONE);
        }
        for (int i = 0; i < TEAMS; i++) {
            Spot m = meet(i);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (x * x + z * z <= 5) set((int) Math.floor(m.x()) + x, GROUND, (int) Math.floor(m.z()) + z, Material.SMOOTH_SANDSTONE);
        }
        for (int[] l : lamps()) lamp(l[0], l[1]);
    }

    /** The lamps along the path, in the order the host passes them. */
    static int[][] lamps() {
        java.util.List<int[]> out = new java.util.ArrayList<>();
        for (int i = 0; i + 1 < PATH.length - 1; i++) {
            Spot a = PATH[i], b = PATH[i + 1];
            double len = Math.hypot(b.x() - a.x(), b.z() - a.z()), ux = (b.x() - a.x()) / len, uz = (b.z() - a.z()) / len;
            for (double d = 2; d < len; d += 4.5) { int side = out.size() % 2 == 0 ? 3 : -3; out.add(new int[]{(int) Math.floor(a.x() + ux * d - uz * side), (int) Math.floor(a.z() + uz * d + ux * side)}); }
        }
        return out.toArray(new int[0][]);
    }

    private void lamp(int x, int z) {
        int y = Math.max(GROUND, lagoon(x, z) ? GROUND : top(x, z));
        set(x, y + 1, z, Material.SPRUCE_FENCE);
        set(x, y + 2, z, Material.SPRUCE_FENCE);
        light(w, x, z, true);
    }

    /** The lamp on this post on or off. */
    static void light(World w, int x, int z, boolean on) {
        int y = Math.max(GROUND, lagoon(x, z) ? GROUND : top(x, z)) + 3;
        Lightable d = (Lightable) Material.REDSTONE_LAMP.createBlockData();
        d.setLit(on);
        w.getBlockAt(x, y, z).setBlockData(d, false);
    }

    // ── Plants ────────────────────────────────────────────────────────────────

    private void plants() {
        for (int x = -60; x <= 60; x++) for (int z = -64; z <= 136; z++) {
            double e = inland(x, z);
            if (e < 3 || lagoon(x, z) || IslandPlan.boardwalk(x, z)) continue;
            int top = top(x, z);
            Material under = w.getBlockAt(x, top, z).getType();
            double p = rnd.nextDouble();
            if (!open(x, z)) {
                boolean jungle = z > 70 && z < 100;
                if (e > 4 && e < 11 && p < 0.022) { palm(x, top + 1, z); continue; }
                if (e >= 9 && p < (jungle ? 0.055 : 0.02)) { tree(x, top + 1, z, jungle); continue; }
            }
            if (under != Material.GRASS_BLOCK || !w.getBlockAt(x, top + 1, z).isEmpty()) continue;
            boolean low = open(x, z);                                                               // flowers between the camps, bushes in the jungle
            if (p > (low ? 0.93 : 0.6)) set(x, top + 1, z, p > 0.985 ? Material.POPPY : p > 0.975 ? Material.DANDELION : p > 0.965 ? Material.BLUE_ORCHID : low ? Material.SHORT_GRASS : p > 0.8 ? Material.FERN : Material.SHORT_GRASS);
            else if (!low && p < 0.1) leaves(x, top + 1, z, Material.JUNGLE_LEAVES);
        }
    }

    private void leaves(int x, int y, int z, Material m) {
        if (!w.getBlockAt(x, y, z).isPassable()) return;
        Leaves l = (Leaves) m.createBlockData();
        l.setPersistent(true);
        set(x, y, z, l);
    }

    private void palm(int x, int y, int z) {
        int h = 6 + rnd.nextInt(4), lean = rnd.nextInt(3) - 1;
        for (int i = 0; i < h; i++) set(x + (i > h / 2 ? lean : 0), y + i, z, Material.STRIPPED_JUNGLE_WOOD);
        int px = x + lean, top = y + h;
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}})
            for (int i = 0; i <= (d[0] != 0 && d[1] != 0 ? 2 : 4); i++) leaves(px + d[0] * i, top - (i > 2 ? i - 2 : 0), z + d[1] * i, Material.JUNGLE_LEAVES);
        set(px, top - 1, z + 1, Material.BROWN_TERRACOTTA);
    }

    private void tree(int x, int y, int z, boolean tall) {
        int h = (tall ? 8 : 4) + rnd.nextInt(tall ? 6 : 3);
        for (int i = 0; i < h; i++) set(x, y + i, z, tall ? Material.JUNGLE_LOG : Material.OAK_LOG);
        int r = tall ? 3 : 2;
        for (int dy = -1; dy <= 2; dy++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            double size = r + 0.4 - Math.max(0, dy) * 1.1;
            if (dx * dx + dz * dz <= size * size && toPath(x + dx, z + dz) > 2.5) leaves(x + dx, y + h - 1 + dy, z + dz, tall ? Material.JUNGLE_LEAVES : Material.OAK_LEAVES);
        }
    }

    // ── The wreck ─────────────────────────────────────────────────────────────

    private static BlockData log(Axis a) { Orientable o = (Orientable) Material.STRIPPED_PALE_OAK_LOG.createBlockData(); o.setAxis(a); return o; }

    /** The tail of the plane on the beach, torn open, with a wing in the sand and the nose in the sea. */
    private void wreck() {
        int cx = -26, cz = 126, cy = 66;
        tube(cx - 12, cx + 4, cy, cz, true);
        for (int i = 0; i < 6; i++) for (int k = 0; k <= 5 - i; k++) set(cx - 12 + k, cy + 4 + i, cz, i % 2 == 0 ? Material.RED_CONCRETE : Material.WHITE_CONCRETE);          // the fin
        box(cx - 12, cy + 1, cz - 7, cx - 10, cy + 1, cz + 7, Material.WHITE_CONCRETE);
        for (int i = 0; i < 17; i++) for (int k = 0; k < 5 - i / 5; k++) set(10 + i, 65 + i / 4, 131 + k - i / 6, k == 0 ? Material.RED_CONCRETE : i % 6 == 5 ? Material.LIGHT_GRAY_CONCRETE : Material.WHITE_CONCRETE);      // the wing stands out of the sand
        box(18, 64, 133, 20, 66, 136, Material.GRAY_CONCRETE);
        set(19, 65, 132, Material.MAGMA_BLOCK);
        tube(34, 44, 62, 146, false);                                                              // the nose lies in the sea
        for (int[] f : new int[][]{{cx + 6, cz - 1}, {cx + 7, cz + 2}, {12, 128}, {-8, 131}}) {
            int y = Math.max(top(f[0], f[1]), SEA);
            set(f[0], y, f[1], Material.HAY_BLOCK);
            set(f[0], y + 1, f[1], Material.CAMPFIRE);
        }
        for (int i = 0; i < 9; i++) { int x = -18 + rnd.nextInt(36), z = 119 + rnd.nextInt(3), y = top(x, z) + 1; set(x, y, z, i % 3 == 0 ? Material.CHEST : i % 3 == 1 ? Material.BARREL : Material.LIGHT_GRAY_CONCRETE); }
    }

    private void tube(int x1, int x2, int cy, int cz, boolean open) {
        for (int x = x1; x <= x2; x++) for (int y = -4; y <= 4; y++) for (int z = -4; z <= 4; z++) {
            double r = Math.hypot(y, z);
            if (r > 3.9) continue;
            boolean skin = r > 2.9, torn = x > x2 - 3 && (x * 5 + y * 3 + z * 7 & 3) != 0;
            Material m = !skin ? (y == -2 ? Material.LIGHT_GRAY_CONCRETE : y < -2 ? Material.STONE : Material.AIR) : torn && open ? Material.AIR
                    : y == 1 && Math.abs(z) > 2 ? (x % 2 == 0 ? Material.LIGHT_BLUE_STAINED_GLASS : Material.WHITE_CONCRETE) : y == 0 && Math.abs(z) > 2 ? Material.RED_CONCRETE : Material.WHITE_CONCRETE;
            if (x == x1 && !skin) m = Material.WHITE_CONCRETE;
            set(x, cy + y, cz + z, m);
        }
        if (open) for (int x = x1 + 3; x < x2 - 2; x += 2) for (int z : new int[]{-2, 2}) set(x, cy - 1, cz + z, Material.BLUE_WOOL);
    }

    // ── A little parkour over the rocks west of the meadow ────────────────────

    static final int[][] STEPS = {{-22, 66, 106}, {-25, 67, 106}, {-28, 68, 104}, {-28, 69, 100}, {-25, 70, 97}, {-21, 71, 96}, {-18, 72, 99}, {-18, 73, 103}};

    private void parkour() {
        for (int i = 0; i < STEPS.length; i++) {
            int[] s = STEPS[i];
            for (int y = s[1]; y < s[1] + 4; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (!w.getBlockAt(s[0] + x, y + 1, s[2] + z).isEmpty() && y + 1 > s[1]) set(s[0] + x, y + 1, s[2] + z, Material.AIR);
            set(s[0], s[1], s[2], i == 0 ? Material.LIME_CONCRETE : i == STEPS.length - 1 ? Material.GOLD_BLOCK : i == 4 ? Material.YELLOW_CONCRETE : Material.MOSSY_COBBLESTONE);
        }
    }
}
