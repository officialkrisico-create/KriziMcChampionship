package nl.kmc.adventure.managers;

import nl.kmc.adventure.AdventureEscapePlugin;
import nl.kmc.adventure.models.RacerData;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.joml.Matrix4f;

import java.util.*;

/** A glowing gate around the next checkpoint. Everybody sees only his own: gold for a checkpoint, green for the finish. */
public final class RaceGates {

    private final AdventureEscapePlugin plugin;
    /** Checkpoint number to the parts of its gate; 0 is the finish. */
    private final Map<Integer, List<BlockDisplay>> gates = new HashMap<>();
    private final Map<UUID, Integer> shown = new HashMap<>();
    private final Set<Chunk> kept = new HashSet<>();

    public RaceGates(AdventureEscapePlugin plugin) { this.plugin = plugin; }

    public void start() {
        stop();
        var am = plugin.getArenaManager();
        for (var c : am.getCheckpoints()) if (c.getPos1() != null && c.getPos2() != null) gates.put(c.getIndex(), gate(c.getPos1(), c.getPos2(), false));
        if (am.getFinishPos1() != null && am.getFinishPos2() != null) gates.put(0, gate(am.getFinishPos1(), am.getFinishPos2(), true));
    }

    public void update(Collection<RacerData> racers) {
        int total = plugin.getArenaManager().getCheckpointCount();
        for (RacerData rd : racers) {
            Player p = Bukkit.getPlayer(rd.getUuid());
            if (p == null) { shown.remove(rd.getUuid()); continue; }
            int next = rd.hasFinished() ? -1 : rd.getLastCheckpointIndex() >= total ? 0 : rd.getLastCheckpointIndex() + 1;
            Integer now = shown.put(rd.getUuid(), next);
            if (now != null && now == next) continue;
            if (now != null) for (var d : gates.getOrDefault(now, List.of())) p.hideEntity(plugin, d);
            for (var d : gates.getOrDefault(next, List.of())) p.showEntity(plugin, d);
        }
    }

    public void stop() {
        gates.values().forEach(l -> l.forEach(BlockDisplay::remove));
        kept.forEach(c -> c.removePluginChunkTicket(plugin));
        gates.clear(); shown.clear(); kept.clear();
    }

    private List<BlockDisplay> gate(Location a, Location b, boolean finish) {
        double x1 = Math.min(a.getX(), b.getX()), x2 = Math.max(a.getX(), b.getX()) + 1, z1 = Math.min(a.getZ(), b.getZ()), z2 = Math.max(a.getZ(), b.getZ()) + 1;
        double y1 = Math.min(a.getY(), b.getY()), y2 = Math.max(a.getY(), b.getY()) + 1, t = 0.4;
        boolean alongX = x2 - x1 >= z2 - z1;                                 // the wide side is the gate, the middle of the thin side its place
        double mx = (x1 + x2) / 2, mz = (z1 + z2) / 2;
        List<double[]> boxes = alongX
                ? List.of(new double[]{x1, y1, mz, t, y2 - y1, t}, new double[]{x2 - t, y1, mz, t, y2 - y1, t}, new double[]{x1, y2, mz, x2 - x1, t, t})
                : List.of(new double[]{mx, y1, z1, t, y2 - y1, t}, new double[]{mx, y1, z2 - t, t, y2 - y1, t}, new double[]{mx, y2, z1, t, t, z2 - z1});
        List<BlockDisplay> out = new ArrayList<>();
        for (double[] q : boxes) {
            Location at = new Location(a.getWorld(), q[0], q[1], q[2]);
            if (kept.add(at.getChunk())) at.getChunk().addPluginChunkTicket(plugin);
            out.add(at.getWorld().spawn(at, BlockDisplay.class, d -> {
                d.setVisibleByDefault(false);
                d.setPersistent(false);
                d.setBlock((finish ? Material.LIME_CONCRETE : Material.GOLD_BLOCK).createBlockData());
                d.setTransformationMatrix(new Matrix4f().scale((float) q[3], (float) q[4], (float) q[5]));
                d.setBrightness(new Display.Brightness(15, 15));
                d.setGlowing(true);
                d.setGlowColorOverride(finish ? Color.LIME : Color.YELLOW);
                d.setViewRange(3f);
            }));
        }
        return out;
    }
}
