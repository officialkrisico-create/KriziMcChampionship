package nl.kmc.blockparty.managers;

import nl.kmc.blockparty.models.Colors;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.*;

/**
 * Generates and clears the Block Party floor. The floor is a single layer of
 * coloured concrete inside the arena rectangle, painted with a Voronoi-style
 * cluster layout so colours form contiguous blobs rather than random noise.
 *
 * <p>Cluster size shrinks as the match progresses (fewer seeds = bigger blobs,
 * more seeds = smaller scattered islands), driving the difficulty curve.
 */
public final class FloorGenerator {

    private final ArenaManager arena;
    private final Random random = new Random();

    public FloorGenerator(ArenaManager arena) {
        this.arena = arena;
    }

    /** Result of a generation pass: the colours used and how many blocks of each. */
    public record Result(List<Material> palette, Map<Material, Integer> counts) {}

    /** The floor as it is meant to be, [x][z] from the lowest corner; what stands in the world can differ for a moment. */
    private Material[][] cells = new Material[0][0];

    // ── The plan ──────────────────────────────────────────────────────────────

    /** Repaints the entire floor with this many random colours; {@code clusterSize} is the average blob (smaller = harder). */
    public Result generate(int colourCount, int clusterSize) {
        Result r = plan(colourCount, clusterSize);
        paint();
        return r;
    }

    /** Repaints the entire floor with exactly these colours. */
    public Result generate(List<Material> palette, int clusterSize) {
        Result r = plan(palette, clusterSize);
        paint();
        return r;
    }

    /** Thinks up a floor of random colours without putting it down yet. */
    public Result plan(int colourCount, int clusterSize) {
        List<Material> palette = new ArrayList<>(Colors.ALL);
        Collections.shuffle(palette, random);
        return plan(new ArrayList<>(palette.subList(0, Math.max(2, Math.min(colourCount, palette.size())))), clusterSize);
    }

    public Result plan(List<Material> palette, int clusterSize) {
        cells = layout(palette, clusterSize, arena.maxX() - arena.minX() + 1, arena.maxZ() - arena.minZ() + 1, random);
        return new Result(palette, count());
    }

    /** Blobs of colour around random seeds; every colour of the palette gets at least one. */
    static Material[][] layout(List<Material> palette, int clusterSize, int wide, int deep, Random random) {
        int area = wide * deep, seedCount = Math.max(palette.size(), Math.min(area / 2, Math.max(1, area / Math.max(1, clusterSize))));
        int[] sx = new int[seedCount], sz = new int[seedCount];
        Material[] sc = new Material[seedCount];
        for (int i = 0; i < seedCount; i++) {
            sx[i] = random.nextInt(wide);
            sz[i] = random.nextInt(deep);
            sc[i] = i < palette.size() ? palette.get(i) : palette.get(random.nextInt(palette.size()));
        }
        Material[][] out = new Material[wide][deep];
        for (int x = 0; x < wide; x++) for (int z = 0; z < deep; z++) out[x][z] = nearestSeedColour(x, z, sx, sz, sc);
        return out;
    }

    /**
     * Paints the fixed round-1 layout captured by {@link ArenaManager#savePresetFloor()}
     * instead of a random one. Any floor cell missing from the preset (e.g. the arena
     * was resized after capture) falls back to the first palette colour.
     */
    public Result generatePreset(Map<String, Material> preset) {
        cells = new Material[arena.maxX() - arena.minX() + 1][arena.maxZ() - arena.minZ() + 1];
        for (int x = 0; x < cells.length; x++) for (int z = 0; z < cells[0].length; z++) cells[x][z] = preset.getOrDefault(x + "," + z, Colors.ALL.get(0));
        paint();
        Map<Material, Integer> counts = count();
        return new Result(new ArrayList<>(counts.keySet()), counts);
    }

    private Map<Material, Integer> count() {
        Map<Material, Integer> counts = new HashMap<>();
        for (Material[] row : cells) for (Material m : row) counts.merge(m, 1, Integer::sum);
        return counts;
    }

    /** The colour this spot is meant to have, or null beside the floor. */
    public Material at(int x, int z) {
        int i = x - arena.minX(), k = z - arena.minZ();
        return i < 0 || k < 0 || i >= cells.length || k >= cells[0].length ? null : cells[i][k];
    }

    /** Gives one spot another colour, in the plan and in the world. */
    public void set(int x, int z, Material m) {
        if (at(x, z) == null) return;
        cells[x - arena.minX()][z - arena.minZ()] = m;
        arena.getWorld().getBlockAt(x, arena.floorY(), z).setType(m, false);
    }

    /** The plan in as few rectangles as possible; the kind is the place in {@link Colors#ALL}. Only the colours that pass. */
    public List<nl.kmc.kmccore.fx.FxMath.Slab> slabs(java.util.function.Predicate<Material> which) { return slabs(cells, which); }

    static List<nl.kmc.kmccore.fx.FxMath.Slab> slabs(Material[][] cells, java.util.function.Predicate<Material> which) {
        int[][] g = new int[cells.length][cells.length == 0 ? 0 : cells[0].length];
        for (int x = 0; x < g.length; x++) for (int z = 0; z < g[0].length; z++) g[x][z] = which.test(cells[x][z]) ? Colors.ALL.indexOf(cells[x][z]) : -1;
        return nl.kmc.kmccore.fx.FxMath.merge(g);
    }

    /** Only a square floor fits on itself after a quarter turn. */
    public boolean square() { return cells.length > 0 && cells.length == cells[0].length; }

    /** Turns the plan a quarter, the way a display turns with +90 degrees around the vertical axis. */
    public void quarter() { cells = quarter(cells); }

    static Material[][] quarter(Material[][] old) {
        int n = old.length;
        Material[][] out = new Material[n][n];
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) out[z][n - 1 - x] = old[x][z];
        return out;
    }

    // ── The world ─────────────────────────────────────────────────────────────

    /** Puts the whole plan down. */
    public void paint() { for (int x = 0; x < cells.length; x++) line(true, x); }

    /** Puts one line of the plan down: all blocks with this x (or this z), counted from the lowest corner. */
    public void line(boolean alongX, int i) {
        int n = alongX ? cells[0].length : cells.length;
        for (int k = 0; k < n; k++) put(alongX ? i : k, alongX ? k : i, null);
    }

    /** Covers the floor with one material while the plan stays what it is. */
    public void cover(Material m) { for (int x = 0; x < cells.length; x++) for (int z = 0; z < cells[0].length; z++) put(x, z, m); }

    private void put(int i, int k, Material instead) {
        World world = arena.getWorld();
        int x = arena.minX() + i, z = arena.minZ() + k, y = arena.floorY();
        world.getBlockAt(x, y, z).setType(instead != null ? instead : cells[i][k], false);
        // Clear a little headroom so nothing left over from last round blocks movement.
        for (int dy = 1; dy <= 2; dy++) {
            Block above = world.getBlockAt(x, y + dy, z);
            if (above.getType() != Material.AIR) above.setType(Material.AIR, false);
        }
    }

    private static Material nearestSeedColour(int x, int z, int[] sx, int[] sz, Material[] sc) {
        long best = Long.MAX_VALUE;
        Material colour = sc[0];
        for (int i = 0; i < sx.length; i++) {
            long dx = x - sx[i], dz = z - sz[i];
            long d = dx * dx + dz * dz;
            if (d < best) { best = d; colour = sc[i]; }
        }
        return colour;
    }

    /** Removes every floor block whose colour is not in {@code keep} (sets it to air). */
    public void removeAllExcept(Set<Material> keep) {
        World world = arena.getWorld();
        int y = arena.floorY();
        for (int x = arena.minX(); x <= arena.maxX(); x++) {
            for (int z = arena.minZ(); z <= arena.maxZ(); z++) {
                Block b = world.getBlockAt(x, y, z);
                if (Colors.isConcrete(b.getType()) && !keep.contains(b.getType()))
                    b.setType(Material.AIR, false);
            }
        }
    }

    /** Wipes the whole floor to air (used on game end / cleanup). */
    public void clear() {
        World world = arena.getWorld();
        int y = arena.floorY();
        for (int x = arena.minX(); x <= arena.maxX(); x++)
            for (int z = arena.minZ(); z <= arena.maxZ(); z++) {
                Block b = world.getBlockAt(x, y, z);
                if (Colors.isConcrete(b.getType())) b.setType(Material.AIR, false);
            }
    }

    /**
     * Resets the floor to a plain, solid appearance for when no game is
     * active — used instead of {@link #clear()} at game end so the arena
     * doesn't sit there as a void hole between games. Uses the captured
     * preset floor if one exists (so idle BlockParty shows off the admin's
     * custom layout), otherwise a single neutral colour.
     */
    public void resetToIdle() {
        World world = arena.getWorld();
        int y = arena.floorY();
        Map<String, Material> preset = arena.getPresetFloor();
        if (!preset.isEmpty()) {
            for (var entry : preset.entrySet()) {
                String[] parts = entry.getKey().split(",");
                int x = arena.minX() + Integer.parseInt(parts[0]);
                int z = arena.minZ() + Integer.parseInt(parts[1]);
                world.getBlockAt(x, y, z).setType(entry.getValue(), false);
            }
            return;
        }
        for (int x = arena.minX(); x <= arena.maxX(); x++)
            for (int z = arena.minZ(); z <= arena.maxZ(); z++) {
                world.getBlockAt(x, y, z).setType(Material.WHITE_CONCRETE, false);
            }
    }

    /** A random standing location centred on a floor block (used by RANDOM_TP). */
    public org.bukkit.Location randomFloorLocation() {
        int x = arena.minX() + random.nextInt(arena.maxX() - arena.minX() + 1);
        int z = arena.minZ() + random.nextInt(arena.maxZ() - arena.minZ() + 1);
        return new org.bukkit.Location(arena.getWorld(), x + 0.5, arena.floorY() + 1, z + 0.5);
    }
}
