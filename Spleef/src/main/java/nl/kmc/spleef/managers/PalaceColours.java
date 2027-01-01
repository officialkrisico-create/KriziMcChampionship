package nl.kmc.spleef.managers;

import nl.kmc.spleef.models.Arena;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.List;

/** The coloured glass and concrete around the floors gets another colour every round. */
final class PalaceColours {

    /** The colour and its companion per round. No colour is in both columns, so it is always clear which one a block is. */
    private static final List<String> FIRST = List.of("LIGHT_BLUE", "MAGENTA", "LIME", "ORANGE", "YELLOW"), SECOND = List.of("PURPLE", "BLUE", "CYAN", "RED", "GREEN");
    private static final List<String> KINDS = List.of("_STAINED_GLASS", "_CONCRETE");

    private PalaceColours() { }

    /** The name of the block that belongs there in this round, or null when it has nothing to do with the colours. */
    static String in(String block, int round) {
        for (String kind : KINDS) {
            if (!block.endsWith(kind)) continue;
            String colour = block.substring(0, block.length() - kind.length());
            int i = Math.floorMod(round, FIRST.size());
            return FIRST.contains(colour) ? FIRST.get(i) + kind : SECOND.contains(colour) ? SECOND.get(i) + kind : null;
        }
        return null;
    }

    /** Only for a place that looks like a palace: an arena without these blocks stays as it is. */
    static void paint(Arena a, int round) {
        World w = a.getWorld();
        if (w == null || a.getLayers().isEmpty()) return;
        var top = a.getTopLayer();
        int around = 21, low = Math.max(w.getMinHeight(), a.getBottomLayer().getYLevel() - 18), high = Math.min(w.getMaxHeight() - 1, top.getYLevel() + 34);
        int x1 = top.getMinX() - around, x2 = top.getMaxX() + around, z1 = top.getMinZ() - around, z2 = top.getMaxZ() + around;
        if ((long) (x2 - x1) * (z2 - z1) * (high - low) > 1_500_000) return;
        for (int cx = x1 >> 4; cx <= x2 >> 4; cx++) for (int cz = z1 >> 4; cz <= z2 >> 4; cz++) {
            var snap = w.getChunkAt(cx, cz).getChunkSnapshot(false, false, false);
            for (int x = Math.max(x1, cx << 4); x <= Math.min(x2, (cx << 4) + 15); x++) for (int z = Math.max(z1, cz << 4); z <= Math.min(z2, (cz << 4) + 15); z++) for (int y = low; y <= high; y++) {
                Material m = snap.getBlockType(x & 15, y, z & 15);
                if (m.isAir()) continue;
                String to = in(m.name(), round);
                if (to == null || to.equals(m.name())) continue;
                Block b = w.getBlockAt(x, y, z);
                b.setType(Material.valueOf(to), false);
            }
        }
    }
}
