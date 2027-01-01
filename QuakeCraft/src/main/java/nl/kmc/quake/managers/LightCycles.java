package nl.kmc.quake.managers;

import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.quake.QuakeCraftPlugin;
import nl.kmc.quake.models.Trail;
import nl.kmc.quake.util.TeamUtil;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/** The round on light cycles: you steer by looking, the cycle never stops, and the wall of light behind you is deadly for the others. */
final class LightCycles {

    private static final int STEP = 2;

    private static final class Cycle {
        Player rider;
        Material colour;
        ItemDisplay seat;
        final List<BlockDisplay> parts = new ArrayList<>();
        final Trail trail;
        double x, y, z, yaw, up;
        int age;
        Cycle(int length) { trail = new Trail(length); }
    }

    private final QuakeCraftPlugin plugin;
    private final Map<UUID, Cycle> cycles = new LinkedHashMap<>();
    private final Set<Long> pads = new HashSet<>();

    LightCycles(QuakeCraftPlugin plugin) {
        this.plugin = plugin;
        for (var pad : plugin.getArenaManager().getJumpPads()) pads.add(key(pad.getLocation().getBlock()));
    }

    private static long key(Block b) { return b.getBlockKey(); }
    int size() { return cycles.size(); }
    int walls() { return cycles.values().stream().mapToInt(c -> c.trail.pieces().size()).sum(); }

    void mount(Player p, Material colour) {
        remove(p);
        Cycle c = new Cycle(Math.max(3, plugin.getConfig().getInt("variants.cycles.wall-pieces", 11)));
        Location l = p.getLocation();
        c.rider = p; c.colour = colour;
        c.x = l.getX(); c.y = l.getY(); c.z = l.getZ(); c.yaw = Math.toRadians(l.getYaw());
        World w = l.getWorld();
        c.seat = w.spawn(new Location(w, c.x, c.y + 0.45, c.z), ItemDisplay.class, d -> { d.setPersistent(false); d.addScoreboardTag(Boxes.TAG); d.setTeleportDuration(STEP); });
        Material glass = Material.valueOf(colour.name().replace("_CONCRETE", "_STAINED_GLASS"));
        for (Material m : new Material[]{Material.BLACK_CONCRETE, colour, colour, glass, Material.WHITE_CONCRETE}) {
            BlockDisplay d = Boxes.block(c.seat.getLocation(), m);
            c.parts.add(d);
            c.seat.addPassenger(d);
        }
        c.seat.addPassenger(p);
        cycles.put(p.getUniqueId(), c);
        pose(c, 0);
        w.playSound(l, Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.8f);
    }

    void remove(Player p) { Cycle c = cycles.remove(p.getUniqueId()); if (c != null) drop(c); }

    /** Something big drives into him: the cycle jumps. */
    boolean bump(Player p) { Cycle c = cycles.get(p.getUniqueId()); if (c != null) c.up = 1.3; return c != null; }

    void clear() { cycles.values().forEach(LightCycles::drop); cycles.clear(); }

    private static void drop(Cycle c) {
        c.seat.eject();
        c.seat.remove();
        c.parts.forEach(BlockDisplay::remove);
        for (Trail.Piece p : c.trail.pieces()) gone(p);
    }
    private static void gone(Trail.Piece p) { if (p.tag instanceof BlockDisplay[] d) for (BlockDisplay x : d) x.remove(); }

    /** Every second tick. */
    void tick() {
        for (Cycle c : List.copyOf(cycles.values())) {
            Player p = c.rider;
            if (!p.isOnline() || nl.kmc.core.Ghosts.isOut(p) || p.getWorld() != c.seat.getWorld()) { cycles.remove(p.getUniqueId()); drop(c); continue; }
            if (!c.seat.getPassengers().contains(p)) { if (c.age % 4 == 0) c.seat.addPassenger(p); }                     // you cannot get off
            ride(c);
        }
        for (Cycle c : List.copyOf(cycles.values())) {
            if (c.age < 20 || !cycles.containsKey(c.rider.getUniqueId())) continue;
            for (Cycle o : List.copyOf(cycles.values())) {
                if (o == c || TeamUtil.areTeammates(plugin, o.rider, c.rider) || !o.trail.touches(c.x, c.y, c.z, 0.62)) continue;
                plugin.getGameManagerV2().handleHit(o.rider, c.rider, "cycle");
                break;
            }
        }
    }

    private void ride(Cycle c) {
        c.age += STEP;
        World w = c.seat.getWorld();
        double want = Math.toRadians(c.rider.getLocation().getYaw()), d = Math.IEEEremainder(want - c.yaw, Math.PI * 2), most = 0.26;
        c.yaw += Math.max(-most, Math.min(most, d));
        var key = c.rider.getCurrentInput();
        double speed = plugin.getConfig().getDouble("variants.cycles.speed", 0.5) * STEP * (key.isForward() ? 1.25 : key.isBackward() ? 0.7 : 1);
        double dx = -Math.sin(c.yaw) * speed, dz = Math.cos(c.yaw) * speed, ox = c.x, oy = c.y, oz = c.z;
        if (c.age > 10) {
            if (!go(w, c, dx, dz) && !go(w, c, dx, 0)) go(w, c, 0, dz);                                                    // along a wall you slide
        }
        // up, down and the ground
        Block under = w.getBlockAt(floor(c.x), floor(c.y - 0.05), floor(c.z));
        if (c.up > 0 || under.isPassable()) {
            c.up = Math.max(-1.6, c.up - 0.09 * STEP);
            double to = c.y + c.up;
            if (c.up > 0 && !w.getBlockAt(floor(c.x), floor(to + 1.8), floor(c.z)).isPassable()) { c.up = 0; to = c.y; }
            if (c.up < 0) for (int y = floor(c.y - 0.05); y >= floor(to); y--) if (!w.getBlockAt(floor(c.x), y, floor(c.z)).isPassable()) { to = y + 1; c.up = 0; break; }
            c.y = to;
        } else {
            c.y = floor(c.y - 0.05) + 1;
            if (pads.contains(key(under))) { c.up = 1.35; w.playSound(c.seat.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1f, 1.5f); }
        }
        c.seat.teleport(new Location(w, c.x, c.y + 0.45, c.z));
        pose(c, STEP);
        if (c.age > 14) wall(c, ox, Math.min(oy, c.y), oz);
        if (c.age % 10 == 0) w.playSound(c.seat.getLocation(), Sound.ENTITY_BEE_LOOP_AGGRESSIVE, 0.5f, 0.6f);
    }

    private boolean go(World w, Cycle c, double dx, double dz) {
        double d = Math.hypot(dx, dz);
        if (d < 0.05) return false;
        double fx = dx / d * 0.5, fz = dz / d * 0.5, y = c.y;
        for (double t = 0.5; t <= 1; t += 0.5) {
            int x = floor(c.x + dx * t + fx), z = floor(c.z + dz * t + fz);
            if (!w.getBlockAt(x, floor(y + 0.1), z).isPassable()) y = floor(y + 0.1) + 1;                                  // a step up
            if (y - c.y > 1.05 || !w.getBlockAt(x, floor(y + 0.1), z).isPassable() || !w.getBlockAt(x, floor(y + 1.3), z).isPassable()) return false;
        }
        c.x += dx; c.z += dz; c.y = Math.max(c.y, y);
        return true;
    }

    private static int floor(double v) { return (int) Math.floor(v); }

    private void wall(Cycle c, double ox, double oy, double oz) {
        gone2(c.trail.ride(ox, oy, oz, c.x, c.z));
        Trail.Piece p = c.trail.pieces().peekLast();
        if (p == null) return;
        World w = c.seat.getWorld();
        boolean first = p.tag == null;
        if (first) {
            Location at = new Location(w, p.x1, p.y, p.z1);
            p.tag = new BlockDisplay[]{Boxes.block(at, Material.valueOf(c.colour.name().replace("_CONCRETE", "_STAINED_GLASS"))), Boxes.block(at, c.colour)};
        }
        double dx = p.x2 - p.x1, dz = p.z2 - p.z1, len = Math.max(0.05, Math.hypot(dx, dz));
        Quaternionf q = new Quaternionf().rotateY((float) Math.atan2(dx, dz));
        BlockDisplay[] d = (BlockDisplay[]) p.tag;
        Boxes.put(d[0], dx / 2, Trail.HIGH / 2, dz / 2, q, 0.1, Trail.HIGH, len, first ? 0 : STEP);
        Boxes.put(d[1], dx / 2, Trail.HIGH, dz / 2, q, 0.16, 0.12, len, first ? 0 : STEP);
    }
    private static void gone2(Trail.Piece p) { if (p != null) gone(p); }

    /** Two wheels, a low body and a stripe, turned the way it drives. */
    private void pose(Cycle c, int ticks) {
        Quaternionf q = new Quaternionf().rotateY((float) -c.yaw);
        double[][] s = {{0, 0.05, 0, 0.42, 0.42, 1.7}, {0, -0.02, 1.05, 0.3, 0.85, 0.85}, {0, -0.02, -1.05, 0.3, 0.85, 0.85}, {0, 0.4, 0.75, 0.5, 0.5, 0.12}, {0, 0.2, 0, 0.46, 0.08, 1.9}};
        for (int i = 0; i < s.length; i++) {
            Vector3f p = q.transform(new Vector3f((float) s[i][0], (float) s[i][1], (float) s[i][2]));
            Boxes.put(c.parts.get(i), p.x, p.y, p.z, q, s[i][3], s[i][4], s[i][5], ticks);
        }
    }
}
