package nl.kmc.skybound;

import nl.kmc.game.api.arcade.TemporaryBlocks;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Reads the obstacles of a course, shows them during a game and puts everything back afterwards. */
final class ObstacleField {

    static final String TAG = "kmc_sprint_obstacle";

    private final List<Obstacle> all = new ArrayList<>();
    private final Map<Obstacle, BlockDisplay> shown = new HashMap<>();
    private final Map<Obstacle, List<Block>> blinkBlocks = new HashMap<>();
    private final Map<Obstacle, List<BlockData>> blinkData = new HashMap<>();
    private final Map<Obstacle, Integer> blinkState = new HashMap<>();
    private final TemporaryBlocks blocks = new TemporaryBlocks();
    private final Map<Obstacle, Material> looks = new LinkedHashMap<>();

    static ObstacleField load(ConfigurationSection sec, World world, List<String> problems) {
        ObstacleField f = new ObstacleField();
        if (sec == null) return f;
        for (String id : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(id);
            Obstacle.Type type = s == null ? null : Obstacle.Type.parse(s.getString("type"));
            if (type == null) { problems.add("obstakel " + id + " heeft geen geldig type (sweeper, slider, blink)"); continue; }
            Obstacle o = new Obstacle(id, type);
            o.x = s.getDouble("x"); o.y = s.getDouble("y"); o.z = s.getDouble("z");
            o.x2 = s.getDouble("x2", o.x); o.y2 = s.getDouble("y2", o.y); o.z2 = s.getDouble("z2", o.z);
            o.length = s.getDouble("length", o.length);
            o.arms = s.getInt("arms", 2) == 1 ? 1 : 2;
            double size = type == Obstacle.Type.SLIDER ? 1.5 : 0.6;
            o.width = s.getDouble("width", size); o.depth = s.getDouble("depth", size); o.height = s.getDouble("height", size);
            o.period = s.getDouble("period", 4) * 20;
            o.phase = s.getDouble("phase", 0);
            o.strength = s.getDouble("strength", 0.9);
            o.onTicks = (int) (s.getDouble("on", 3) * 20); o.offTicks = (int) (s.getDouble("off", 2) * 20); o.warnTicks = (int) (s.getDouble("warn", 1) * 20);
            for (String p : o.problems()) problems.add("obstakel " + id + " " + p);
            Material m = Material.matchMaterial(s.getString("material", "RED_CONCRETE"));
            if (m == null || !m.isBlock()) { problems.add("obstakel " + id + " heeft een onbekend blok als material"); m = Material.RED_CONCRETE; }
            f.looks.put(o, m);
            f.all.add(o);
            if (type == Obstacle.Type.BLINK && world != null) {
                List<Block> list = new ArrayList<>();
                List<BlockData> data = new ArrayList<>();
                int x1 = (int) Math.min(o.x, o.x2), y1 = (int) Math.min(o.y, o.y2), z1 = (int) Math.min(o.z, o.z2);
                int x2 = (int) Math.max(o.x, o.x2), y2 = (int) Math.max(o.y, o.y2), z2 = (int) Math.max(o.z, o.z2);
                if ((long) (x2 - x1 + 1) * (y2 - y1 + 1) * (z2 - z1 + 1) > 2000) { problems.add("obstakel " + id + " is te groot (hoogstens 2000 blokken)"); continue; }
                for (int x = x1; x <= x2; x++) for (int y = y1; y <= y2; y++) for (int z = z1; z <= z2; z++) {
                    Block b = world.getBlockAt(x, y, z);
                    if (!b.getType().isAir()) { list.add(b); data.add(b.getBlockData()); }
                }
                if (list.isEmpty()) problems.add("obstakel " + id + ": er staan geen blokken in dat gebied");
                f.blinkBlocks.put(o, list);
                f.blinkData.put(o, data);
            }
        }
        return f;
    }

    List<Obstacle> all() { return all; }

    /** Is this spot unsafe to put somebody down on? */
    String touching(Location l) {
        if (l == null) return null;
        for (Obstacle o : all) {
            if (o.everTouches(l.getX(), l.getY(), l.getZ())) return o.id;
            for (Block b : blinkBlocks.getOrDefault(o, List.of()))
                if (b.getX() == l.getBlockX() && b.getZ() == l.getBlockZ() && b.getY() == l.getBlockY() - 1) return o.id;
        }
        return null;
    }

    void show(World w) {
        for (BlockDisplay d : w.getEntitiesByClass(BlockDisplay.class)) if (d.getScoreboardTags().contains(TAG)) d.remove();
        for (Obstacle o : all) {
            if (o.type == Obstacle.Type.BLINK) continue;
            shown.put(o, w.spawn(place(o, w, 0), BlockDisplay.class, e -> {
                e.setBlock(looks.get(o).createBlockData());
                e.setTransformation(shape(o, 0));
                e.setTeleportDuration(SkyboundSprintManager.TICKS);
                e.setBrightness(new Display.Brightness(15, 15));
                e.setViewRange(2f);
                e.setPersistent(false);
                e.addScoreboardTag(TAG);
            }));
        }
    }

    private static Location place(Obstacle o, World w, double tick) {
        if (o.type == Obstacle.Type.SWEEPER) return new Location(w, o.x, o.y, o.z);
        double[] p = o.slide(tick);
        return new Location(w, p[0], p[1], p[2]);
    }

    private static Transformation shape(Obstacle o, double tick) {
        if (o.type == Obstacle.Type.SLIDER)
            return new Transformation(new Vector3f((float) (-o.width / 2), 0, (float) (-o.depth / 2)), new AxisAngle4f(),
                    new Vector3f((float) o.width, (float) o.height, (float) o.depth), new AxisAngle4f());
        double a = o.angle(tick), back = o.arms == 1 ? 0 : -o.length;
        double tx = Math.cos(a) * back + Math.sin(a) * o.width / 2, tz = Math.sin(a) * back - Math.cos(a) * o.width / 2;
        return new Transformation(new Vector3f((float) tx, 0, (float) tz), new AxisAngle4f((float) -a, 0, 1, 0),
                new Vector3f((float) (o.arms == 1 ? o.length : 2 * o.length), (float) o.height, (float) o.width), new AxisAngle4f());
    }

    /** Moves the picture and the blinking blocks to this tick. */
    void tick(long tick) {
        for (Obstacle o : all) {
            if (o.type == Obstacle.Type.BLINK) {
                int state = o.state(tick);
                Integer old = blinkState.put(o, state);
                if (old != null && old == state) continue;
                List<Block> list = blinkBlocks.get(o);
                if (list == null) continue;
                for (int i = 0; i < list.size(); i++) {
                    if (state == 0) blocks.set(list.get(i), Material.AIR);
                    else if (state == 1) blocks.set(list.get(i), Material.RED_STAINED_GLASS);
                    else blocks.setData(list.get(i), blinkData.get(o).get(i));
                }
                continue;
            }
            BlockDisplay d = shown.get(o);
            if (d == null || !d.isValid()) continue;
            if (o.type == Obstacle.Type.SLIDER) d.teleport(place(o, d.getWorld(), tick + SkyboundSprintManager.TICKS));
            else {
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(SkyboundSprintManager.TICKS);
                d.setTransformation(shape(o, tick + SkyboundSprintManager.TICKS));     // it gets there exactly on that tick
            }
        }
    }

    void clear() {
        shown.values().forEach(d -> { if (d.isValid()) d.remove(); });
        shown.clear();
        blinkState.clear();
        blocks.restoreAll();
    }

    /** The keys that can be set with /sprint obstacle set. */
    static final List<String> KEYS = List.of("period", "phase", "length", "arms", "width", "height", "depth", "strength", "material", "on", "off", "warn");

    /** Checks and converts a value; null = not valid. */
    static Object value(String key, String raw) {
        if (key.equals("material")) { Material m = Material.matchMaterial(raw); return m != null && m.isBlock() ? m.name().toLowerCase(Locale.ROOT) : null; }
        try {
            double d = Double.parseDouble(raw);
            if (!Double.isFinite(d)) return null;
            return key.equals("arms") ? (Object) (int) d : (Object) d;
        } catch (NumberFormatException e) { return null; }
    }
}
