package nl.kmc.spleef.managers;

import nl.kmc.spleef.SpleefPlugin;
import nl.kmc.spleef.models.Arena;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashSet;
import java.util.Set;

/**
 * Places + clears the snow floor for a Spleef arena.
 *
 * <p>Per game: at game start, fills every block in the arena's layer
 * with the configured material (default SNOW_BLOCK). At game end,
 * any remaining floor blocks are cleared.
 *
 * <p>Also tracks which blocks ARE part of the floor so the BlockBreak
 * listener can distinguish "this is a floor block, allowed to break"
 * from "this is some random world block, not allowed".
 *
 * <p>Block placement is chunked (50 blocks/tick) for large arenas so
 * we don't lag the server on game start.
 */
public class FloorManager {

    private final SpleefPlugin plugin;

    /** Set of currently-placed floor block positions (encoded as long). */
    private final Set<Long> floorBlocks = new HashSet<>();

    private BukkitTask placementTask;
    private BukkitTask clearTask;

    public FloorManager(SpleefPlugin plugin) { this.plugin = plugin; }

    // ----------------------------------------------------------------
    // Placement — at game start
    // ----------------------------------------------------------------

    /**
     * Fills the arena's floor layer with the configured material.
     * Runs async chunked (50 blocks/tick) to avoid main-thread lag.
     *
     * @param onComplete callback when all blocks placed
     */
    public void placeFloorAsync(Arena arena, Runnable onComplete) {
        cancelTasks();
        floorBlocks.clear();

        if (arena.getLayers().isEmpty() || arena.getWorld() == null) {
            onComplete.run();
            return;
        }

        World world = arena.getWorld();

        // Build the list of positions to place: every layer, top first, each with the material of its layer
        java.util.List<long[]> positions = new java.util.ArrayList<>();
        java.util.List<Material> materials = new java.util.ArrayList<>();
        int layerIdx = 0;
        for (Arena.Layer layer : arena.getLayers()) {
            Material m = materialForLayer(layerIdx++);
            for (int x = layer.getMinX(); x <= layer.getMaxX(); x++) {
                for (int z = layer.getMinZ(); z <= layer.getMaxZ(); z++) {
                    positions.add(new long[]{x, layer.getYLevel(), z});
                    materials.add(pickMaterial(m));
                }
            }
        }

        plugin.getLogger().info("Placing " + positions.size() + " floor blocks (" + arena.getLayers().size() + " layers)...");

        int batchSize = plugin.getConfig().getInt("game.placement-batch-size", 50);
        java.util.Iterator<long[]> iter = positions.iterator();
        int[] at = {0};

        placementTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            int placed = 0;
            while (iter.hasNext() && placed < batchSize) {
                long[] pos = iter.next();
                Block b = world.getBlockAt((int) pos[0], (int) pos[1], (int) pos[2]);
                b.setType(materials.get(at[0]++), false);
                floorBlocks.add(encodePos((int) pos[0], (int) pos[1], (int) pos[2]));
                placed++;
            }
            if (!iter.hasNext()) {
                placementTask.cancel();
                placementTask = null;
                plugin.getLogger().info("Floor ready: " + floorBlocks.size() + " blocks placed.");
                onComplete.run();
            }
        }, 1L, 1L);
    }

    // ----------------------------------------------------------------
    // Clearing — at game end
    // ----------------------------------------------------------------

    /**
     * Clears any remaining floor blocks. Same chunked approach.
     */
    public void clearFloorAsync(Arena arena, Runnable onComplete) {
        cancelTasks();
        if (arena.getWorld() == null || floorBlocks.isEmpty()) {
            floorBlocks.clear();
            onComplete.run();
            return;
        }

        World world = arena.getWorld();
        java.util.List<Long> toClear = new java.util.ArrayList<>(floorBlocks);
        floorBlocks.clear();

        int batchSize = plugin.getConfig().getInt("game.placement-batch-size", 50);
        java.util.Iterator<Long> iter = toClear.iterator();

        clearTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            int cleared = 0;
            while (iter.hasNext() && cleared < batchSize) {
                long encoded = iter.next();
                int[] coords = decodePos(encoded);
                Block b = world.getBlockAt(coords[0], coords[1], coords[2]);
                b.setType(Material.AIR, false);
                cleared++;
            }
            if (!iter.hasNext()) {
                clearTask.cancel();
                clearTask = null;
                onComplete.run();
            }
        }, 1L, 1L);
    }

    private final java.util.Random rnd = new java.util.Random();
    private final java.util.Map<Long, Integer> hitsTaken = new java.util.HashMap<>();

    /** The shares of the special floor blocks (game.special-blocks), in config order. */
    private java.util.LinkedHashMap<String, Double> specialChances() {
        java.util.LinkedHashMap<String, Double> out = new java.util.LinkedHashMap<>();
        var sec = plugin.getConfig().getConfigurationSection("game.special-blocks");
        if (sec != null) for (String k : sec.getKeys(false)) out.put(k.toUpperCase(java.util.Locale.ROOT), sec.getDouble(k + ".chance", 0));
        return out;
    }

    /** The material of one floor block: the layer's own material, or a stronger special kind for a share of the blocks. */
    public Material pickMaterial(Material base) {
        String name = SpecialBlocks.pick(base.name(), specialChances(), rnd.nextDouble());
        Material m = Material.matchMaterial(name);
        return m != null && m.isBlock() ? m : base;
    }

    /** How many hits the block needs before it breaks (1 for plain snow). */
    public int hitsNeeded(Block b) {
        java.util.Map<String, Integer> hits = new java.util.HashMap<>();
        var sec = plugin.getConfig().getConfigurationSection("game.special-blocks");
        if (sec != null) for (String k : sec.getKeys(false)) hits.put(k.toUpperCase(java.util.Locale.ROOT), sec.getInt(k + ".hits", 1));
        return SpecialBlocks.hits(b.getType().name(), hits);
    }

    /** Counts one more hit on a block; returns true when it has now taken enough hits to break. */
    public boolean hitBlock(Block b) {
        int need = hitsNeeded(b);
        if (need <= 1) return true;
        long key = encodePos(b.getX(), b.getY(), b.getZ());
        int n = hitsTaken.merge(key, 1, Integer::sum);
        if (n >= need) { hitsTaken.remove(key); return true; }
        return false;
    }

    /** The block of floor layer {@code idx} (0 = top): {@code game.layer-materials} when it lists one, else {@code game.floor-material}. */
    public Material materialForLayer(int idx) {
        java.util.List<String> list = plugin.getConfig().getStringList("game.layer-materials");
        if (idx >= 0 && idx < list.size()) {
            Material m = Material.matchMaterial(list.get(idx));
            if (m != null && m.isBlock()) return m;
        }
        return parseMaterial(plugin.getConfig().getString("game.floor-material", "SNOW_BLOCK"), Material.SNOW_BLOCK);
    }

    public void cancelTasks() {
        if (placementTask != null) { placementTask.cancel(); placementTask = null; }
        if (clearTask     != null) { clearTask.cancel();     clearTask = null; }
    }

    // ----------------------------------------------------------------
    // Floor block tracking
    // ----------------------------------------------------------------

    public boolean isFloorBlock(Block b) {
        return floorBlocks.contains(encodePos(b.getX(), b.getY(), b.getZ()));
    }

    public void unregisterBlock(Block b) {
        hitsTaken.remove(encodePos(b.getX(), b.getY(), b.getZ()));
        floorBlocks.remove(encodePos(b.getX(), b.getY(), b.getZ()));
    }

    /** Clears the tracked breakable-floor set. */
    public void clear() { floorBlocks.clear(); hitsTaken.clear(); }

    /** Marks a position as a breakable floor block (used when the floor is restored). */
    public void register(int x, int y, int z) { floorBlocks.add(encodePos(x, y, z)); }

    public int getRemainingBlockCount() { return floorBlocks.size(); }

    // ----------------------------------------------------------------

    /** Pack (x, y, z) into a single long. y bits 0-15 (signed), z bits 16-39, x bits 40-63. */
    private static long encodePos(int x, int y, int z) {
        return ((long) (x & 0xFFFFFF) << 40)
             | ((long) (z & 0xFFFFFF) << 16)
             | (y & 0xFFFF);
    }

    private static int[] decodePos(long encoded) {
        int x = (int) ((encoded >> 40) & 0xFFFFFF);
        if (x >= 0x800000) x -= 0x1000000;  // sign-extend 24-bit
        int z = (int) ((encoded >> 16) & 0xFFFFFF);
        if (z >= 0x800000) z -= 0x1000000;
        int y = (int) (encoded & 0xFFFF);
        if (y >= 0x8000) y -= 0x10000;      // sign-extend 16-bit
        return new int[]{x, y, z};
    }

    private static Material parseMaterial(String name, Material fallback) {
        Material m = Material.matchMaterial(name);
        return m != null ? m : fallback;
    }
}
