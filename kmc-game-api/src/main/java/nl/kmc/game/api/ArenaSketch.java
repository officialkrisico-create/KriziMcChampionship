package nl.kmc.game.api;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the bigger test arenas: coordinates are relative to the middle of the floor ({@code h = 0} is the floor itself, a
 * player stands at {@code h = 1}). {@link #turn} gives the same sketch a quarter turned, so one side of an arena is written
 * once and drawn four times; stairs turn along.
 */
public final class ArenaSketch {

    private final World w;
    private final int ox, oy, oz, turn;

    public ArenaSketch(Location middle) { this(middle.getWorld(), middle.getBlockX(), middle.getBlockY(), middle.getBlockZ(), 0); }

    private ArenaSketch(World w, int ox, int oy, int oz, int turn) {
        this.w = w; this.ox = ox; this.oy = oy; this.oz = oz; this.turn = turn;
    }

    public World world() { return w; }
    public int y(int h) { return oy + h; }

    /** The same sketch, turned {@code quarter} times 90 degrees around the middle. */
    public ArenaSketch turn(int quarter) { return new ArenaSketch(w, ox, oy, oz, (turn + quarter) & 3); }

    private int wx(int x, int z) { return ox + switch (turn) { case 1 -> -z; case 2 -> -x; case 3 -> z; default -> x; }; }
    private int wz(int x, int z) { return oz + switch (turn) { case 1 -> x; case 2 -> -z; case 3 -> -x; default -> z; }; }

    public Block block(int x, int h, int z) { return w.getBlockAt(wx(x, z), oy + h, wz(x, z)); }

    public void set(int x, int h, int z, Material m) {
        Block b = block(x, h, z);
        if (b.getType() != m) b.setBlockData(data(m), false);
    }

    /** Leaves in a test arena never fall: there is often no tree trunk near them. */
    private static org.bukkit.block.data.BlockData data(Material m) {
        var data = m.createBlockData();
        if (data instanceof org.bukkit.block.data.type.Leaves l) l.setPersistent(true);
        return data;
    }

    public void box(int x1, int h1, int z1, int x2, int h2, int z2, Material m) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int h = Math.min(h1, h2); h <= Math.max(h1, h2); h++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) set(x, h, z, m);
    }

    /** A filled circle. */
    public void disc(int cx, int h, int cz, double r, Material m) {
        int n = (int) Math.ceil(r);
        for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) if (x * x + z * z <= r * r) set(cx + x, h, cz + z, m);
    }

    /** Only the edge of a circle, {@code thick} blocks wide. */
    public void hoop(int cx, int h, int cz, double r, double thick, Material m) {
        int n = (int) Math.ceil(r);
        for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d <= r && d > r - thick) set(cx + x, h, cz + z, m);
        }
    }

    /** A filled ball or egg around a point, with its own size in each direction. */
    public void blob(double x, double h, double z, double rx, double rh, double rz, Material m) {
        for (int a = (int) Math.floor(x - rx); a <= x + rx; a++) for (int b = (int) Math.floor(h - rh); b <= h + rh; b++) for (int c = (int) Math.floor(z - rz); c <= z + rz; c++) {
            double p = (a - x) / rx, q = (b - h) / rh, r = (c - z) / rz;
            if (p * p + q * q + r * r <= 1.02) set(a, b, c, m);
        }
    }

    /** A stair block; {@code up} is the side you climb towards, {@code hanging} puts it upside down. */
    public void stair(int x, int h, int z, Material m, BlockFace up, boolean hanging) {
        BlockData d = m.createBlockData();
        if (d instanceof Directional dir) dir.setFacing(face(up));
        if (d instanceof Bisected b) b.setHalf(hanging ? Bisected.Half.TOP : Bisected.Half.BOTTOM);
        block(x, h, z).setBlockData(d, false);
    }

    /** A block that faces a side (a wall torch, a glazed tile, a lever, ...). */
    public void facing(int x, int h, int z, Material m, BlockFace f) {
        BlockData d = m.createBlockData();
        if (d instanceof Directional dir) dir.setFacing(face(f));
        block(x, h, z).setBlockData(d, false);
    }

    private BlockFace face(BlockFace f) {
        BlockFace[] round = {BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST, BlockFace.NORTH};
        for (int i = 0; i < 4; i++) if (round[i] == f) return round[(i + turn) & 3];
        return f;
    }

    /** Where a player stands, looking at the middle of the arena. */
    public Location stand(int x, int h, int z) {
        double px = wx(x, z), pz = wz(x, z);
        float yaw = (float) Math.toDegrees(Math.atan2(px - ox, oz - pz));
        return new Location(w, px + 0.5, oy + h, pz + 0.5, yaw, 0f);
    }

    public Location at(double x, double h, double z) {
        double px = switch (turn) { case 1 -> -z; case 2 -> -x; case 3 -> z; default -> x; };
        double pz = switch (turn) { case 1 -> x; case 2 -> -z; case 3 -> -x; default -> z; };
        return new Location(w, ox + 0.5 + px, oy + h, oz + 0.5 + pz);
    }

    /** Removes everything in a square around the middle, so an older arena never sticks out of the new one. */
    public void clear(int half, int from, int to) {
        for (int x = -half; x <= half; x++) for (int z = -half; z <= half; z++) for (int h = from; h <= to; h++) set(x, h, z, Material.AIR);
    }

    /** Solid ground below and room for a player, also right beside it (nobody starts squeezed between two blocks). */
    public boolean free(int x, int h, int z) {
        if (!block(x, h - 1, z).getType().isSolid()) return false;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            for (int dh = 0; dh < 2; dh++) if (!block(x + dx, h + dh, z + dz).isEmpty()) return false;
        return true;
    }

    /**
     * {@code count} free places to stand on one level between two distances from the middle, as far apart from each other as
     * possible: every next one is the place farthest from those already chosen.
     */
    public List<Location> spread(int count, int h, double from, double to) {
        List<int[]> open = new ArrayList<>(), chosen = new ArrayList<>();
        int n = (int) Math.ceil(to);
        for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d >= from && d <= to && free(x, h, z)) open.add(new int[]{x, z});
        }
        List<Location> out = new ArrayList<>();
        while (out.size() < count && !open.isEmpty()) {
            int[] best = open.get(0);
            double far = -1;
            for (int[] o : open) {
                double near = Double.MAX_VALUE;
                for (int[] c : chosen) near = Math.min(near, Math.hypot(o[0] - c[0], o[1] - c[1]));
                if (near > far) { far = near; best = o; }
            }
            if (far < 1.5) break;                     // no room for another one
            chosen.add(best);
            open.remove(best);
            out.add(stand(best[0], h, best[1]));
        }
        return out;
    }
}
