package nl.kmc.kmccore.arena;

import nl.kmc.kmccore.KMCCore;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Saves and restores the blocks of an arena, a slice of blocks per tick so a big arena never stalls the server.
 * Reading never changes anything; restoring only places what differs from the snapshot. Each job runs on its own
 * and reports back on the main thread, also when it fails.
 */
public final class ArenaSnapshots {

    public record Result(boolean ok, String message, long blocks, long changed) { }

    /** What a restore would do: blocks already right, blocks missing (air now), blocks that would be overwritten. */
    public record Diff(long same, long missing, long overwrite, long total) { }

    private final KMCCore plugin;

    public ArenaSnapshots(KMCCore plugin) { this.plugin = plugin; }

    public long maxBlocks() { return plugin.getConfig().getLong("arena-snapshots.max-blocks", 4_000_000L); }

    private int perTick() { return Math.max(1000, plugin.getConfig().getInt("arena-snapshots.blocks-per-tick", 30_000)); }

    public static long volume(int[] b) {
        return (long) (b[3] - b[0] + 1) * (b[4] - b[1] + 1) * (b[5] - b[2] + 1);
    }

    /** Reads the blocks inside {@code bounds} and writes them to {@code file}. */
    public void save(World w, int[] bounds, File file, Consumer<Result> done) {
        long vol = volume(bounds);
        if (vol > maxBlocks()) { done.accept(new Result(false, "te groot: " + vol + " blokken (max " + maxBlocks() + ")", 0, 0)); return; }
        int sx = bounds[3] - bounds[0] + 1, sy = bounds[4] - bounds[1] + 1, sz = bounds[5] - bounds[2] + 1;
        int[] ids = new int[(int) vol];
        Map<BlockData, Integer> index = new HashMap<>();
        List<String> palette = new ArrayList<>();
        new BukkitRunnable() {
            int pos = 0;
            @Override public void run() {
                try {
                    int end = (int) Math.min(ids.length, (long) pos + perTick());
                    for (; pos < end; pos++) {
                        int x = pos % sx, z = (pos / sx) % sz, y = pos / (sx * sz);
                        BlockData d = w.getBlockAt(bounds[0] + x, bounds[1] + y, bounds[2] + z).getBlockData();
                        Integer id = index.get(d);
                        if (id == null) { id = palette.size(); palette.add(d.getAsString()); index.put(d, id); }
                        ids[pos] = id;
                    }
                    if (pos < ids.length) return;
                    cancel();
                    BlockCodec.write(file, new BlockCodec.Snapshot(w.getName(), bounds[0], bounds[1], bounds[2], sx, sy, sz, palette, ids));
                    done.accept(new Result(true, "opgeslagen", vol, vol));
                } catch (Throwable t) {
                    cancel();
                    done.accept(new Result(false, "opslaan mislukt: " + t, 0, 0));
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    public BlockCodec.Snapshot read(File file) throws IOException { return BlockCodec.read(file, maxBlocks()); }

    private BlockData[] parse(BlockCodec.Snapshot s) {
        BlockData[] out = new BlockData[s.palette().size()];
        for (int i = 0; i < out.length; i++) {
            try { out[i] = Bukkit.createBlockData(s.palette().get(i)); }
            catch (IllegalArgumentException e) { out[i] = Bukkit.createBlockData(org.bukkit.Material.AIR); }
        }
        return out;
    }

    /** Counts what restoring {@code s} into {@code w} would change, without changing anything. */
    public void diff(World w, BlockCodec.Snapshot s, Consumer<Diff> done) {
        BlockData[] pal = parse(s);
        int total = s.ids().length;
        new BukkitRunnable() {
            int pos = 0;
            long same, missing, overwrite;
            @Override public void run() {
                int end = (int) Math.min(total, (long) pos + perTick());
                for (; pos < end; pos++) {
                    BlockData want = pal[s.ids()[pos]];
                    BlockData have = w.getBlockAt(s.minX() + pos % s.sizeX(), s.minY() + pos / (s.sizeX() * s.sizeZ()),
                            s.minZ() + (pos / s.sizeX()) % s.sizeZ()).getBlockData();
                    if (have.equals(want)) same++;
                    else if (have.getMaterial().isAir()) missing++;
                    else overwrite++;
                }
                if (pos < total) return;
                cancel();
                done.accept(new Diff(same, missing, overwrite, total));
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    /** Puts the blocks of {@code s} back into {@code w}; only the blocks that differ are touched. */
    public void restore(World w, BlockCodec.Snapshot s, Consumer<Result> done) {
        BlockData[] pal = parse(s);
        int total = s.ids().length;
        new BukkitRunnable() {
            int pos = 0;
            long changed;
            @Override public void run() {
                try {
                    int budget = Math.max(500, perTick() / 3);          // writing costs more than reading
                    int end = (int) Math.min(total, (long) pos + budget);
                    for (; pos < end; pos++) {
                        var b = w.getBlockAt(s.minX() + pos % s.sizeX(), s.minY() + pos / (s.sizeX() * s.sizeZ()),
                                s.minZ() + (pos / s.sizeX()) % s.sizeZ());
                        BlockData want = pal[s.ids()[pos]];
                        if (!b.getBlockData().equals(want)) { b.setBlockData(want, false); changed++; }
                    }
                    if (pos < total) return;
                    cancel();
                    done.accept(new Result(true, "hersteld", total, changed));
                } catch (Throwable t) {
                    cancel();
                    done.accept(new Result(false, "herstellen mislukt: " + t, 0, changed));
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }
}
