package nl.kmc.skybound;

import nl.kmc.game.api.arcade.ArcadeLogic.Region;
import nl.kmc.game.api.arcade.ArenaConfig;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * The course as the admin configured it ({@code arena.*} in config.yml): the mandatory checkpoints 1..N with
 * their respawn spots, the finish, optional shortcut and bonus zones, launch pads and the void level. Loaded once
 * per run, so a game never sees a half-edited course. {@link #problems} is what stops an invalid game from starting.
 */
final class SprintCourse {

    record Checkpoint(int index, Region region, Location respawn) { }

    /** A shortcut or bonus zone: optional, pays once per runner. */
    record Zone(String id, Region region, int points) { }

    record Pad(String id, Location block, float yaw, double horizontal, double vertical, int cooldownTicks) { }

    final List<Checkpoint> checkpoints = new ArrayList<>();
    final List<Zone> shortcuts = new ArrayList<>();
    final List<Zone> bonuses = new ArrayList<>();
    final Map<Long, Pad> padAt = new HashMap<>();
    final List<Pad> pads = new ArrayList<>();
    Region finish;
    ObstacleField obstacles = new ObstacleField();
    List<Location> spawns = List.of();
    World world;
    double voidY = Double.NEGATIVE_INFINITY;
    /** Everything that is wrong with the configuration (empty = playable). */
    final List<String> problems = new ArrayList<>();

    static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFFL);
    }

    static SprintCourse load(ArenaConfig arena, FileConfiguration cfg) {
        SprintCourse c = new SprintCourse();
        c.world = arena.world();
        c.spawns = arena.locs("spawns");
        if (c.world == null) { c.problems.add("geen arena-wereld (/sprint world)"); return c; }
        if (c.spawns.isEmpty()) c.problems.add("geen startpunten (/sprint spawn add)");
        for (Location s : c.spawns) if (!safe(s)) c.problems.add("startpunt " + fmt(s) + " is niet veilig (geen vloer of geen ruimte)");

        // mandatory checkpoints: ids must be exactly 1..N
        TreeMap<Integer, Region> byIndex = new TreeMap<>();
        for (var en : arena.regions("checkpoints").entrySet()) {
            try { byIndex.put(Integer.parseInt(en.getKey()), en.getValue()); }
            catch (NumberFormatException e) { c.problems.add("checkpoint '" + en.getKey() + "' heeft geen nummer als naam"); }
        }
        if (byIndex.isEmpty()) c.problems.add("geen checkpoints (/sprint checkpoint add)");
        int expect = 1;
        for (var en : byIndex.entrySet()) {
            while (expect < en.getKey()) { c.problems.add("checkpoint " + expect + " ontbreekt (de nummers moeten 1, 2, 3... zijn)"); expect++; }
            Location respawn = arena.loc("cpspawn." + en.getKey());
            if (respawn == null) c.problems.add("checkpoint " + en.getKey() + " heeft geen respawn-punt");
            else if (!safe(respawn)) c.problems.add("respawn van checkpoint " + en.getKey() + " is niet veilig");
            c.checkpoints.add(new Checkpoint(en.getKey(), en.getValue(), respawn));
            expect = en.getKey() + 1;
        }

        c.finish = arena.region("finish");
        if (c.finish == null) c.problems.add("geen finish (/sprint finish)");

        readZones(arena, cfg, "shortcuts", 10, c.shortcuts);
        readZones(arena, cfg, "bonuses", 10, c.bonuses);
        String wn = arena.worldName();
        for (Region r : regionsOf(c)) if (!wn.equals(r.world())) { c.problems.add("een zone ligt in een andere wereld dan " + wn); break; }

        ConfigurationSection pads = cfg.getConfigurationSection("arena.pads");
        if (pads != null) {
            for (String id : pads.getKeys(false)) {
                ConfigurationSection s = pads.getConfigurationSection(id);
                if (s == null) continue;
                Location b = new Location(c.world, s.getInt("x"), s.getInt("y"), s.getInt("z"));
                double h = s.getDouble("h", 1.2), v = s.getDouble("v", 0.9);
                if (h <= 0 && v <= 0) { c.problems.add("launchpad " + id + " heeft geen kracht"); continue; }
                if (h > 4 || v > 3) { c.problems.add("launchpad " + id + " is te sterk (h <= 4, v <= 3)"); continue; }
                if (b.getBlock().isPassable()) { c.problems.add("launchpad " + id + " staat in de lucht: " + fmt(b)); continue; }
                Pad p = new Pad(id, b, (float) s.getDouble("yaw"), h, v, Math.max(0, s.getInt("cooldown", 20)));
                c.pads.add(p);
                c.padAt.put(key(b.getBlockX(), b.getBlockY(), b.getBlockZ()), p);
            }
        }

        c.obstacles = ObstacleField.load(cfg.getConfigurationSection("arena.obstacles"), c.world, c.problems);
        for (Checkpoint cp : c.checkpoints) {
            String o = c.obstacles.touching(cp.respawn());
            if (o != null) c.problems.add("obstakel " + o + " raakt het respawn-punt van checkpoint " + cp.index());
        }
        for (Location s : c.spawns) {
            String o = c.obstacles.touching(s);
            if (o != null) { c.problems.add("obstakel " + o + " raakt een startpunt"); break; }
        }

        // the void level: configured, else well below everything of the course
        if (cfg.isSet("arena.void-y")) c.voidY = cfg.getDouble("arena.void-y");
        else {
            double low = Double.MAX_VALUE;
            for (Region r : regionsOf(c)) low = Math.min(low, r.minY());
            for (Location s : c.spawns) low = Math.min(low, s.getY());
            c.voidY = low == Double.MAX_VALUE ? 0 : low - 12;
        }
        for (Checkpoint cp : c.checkpoints)
            if (cp.respawn() != null && cp.respawn().getY() <= c.voidY) c.problems.add("het void-niveau ligt boven checkpoint " + cp.index());
        for (Location s : c.spawns) if (s.getY() <= c.voidY) { c.problems.add("het void-niveau ligt boven een startpunt"); break; }
        return c;
    }

    private static List<Region> regionsOf(SprintCourse c) {
        List<Region> out = new ArrayList<>();
        for (Checkpoint cp : c.checkpoints) out.add(cp.region());
        if (c.finish != null) out.add(c.finish);
        for (Zone z : c.shortcuts) out.add(z.region());
        for (Zone z : c.bonuses) out.add(z.region());
        return out;
    }

    private static void readZones(ArenaConfig arena, FileConfiguration cfg, String path, int defPoints, List<Zone> into) {
        for (var en : arena.regions(path).entrySet())
            into.add(new Zone(en.getKey(), en.getValue(), cfg.getInt("arena." + path + "." + en.getKey() + ".points", defPoints)));
    }

    /** Solid floor below, room for a body above. */
    static boolean safe(Location l) {
        if (l == null || l.getWorld() == null) return false;
        var feet = l.getBlock();
        var below = l.clone().add(0, -1, 0).getBlock();
        return feet.isPassable() && feet.getRelative(0, 1, 0).isPassable() && !below.isPassable();
    }

    static String fmt(Location l) { return l.getBlockX() + ", " + l.getBlockY() + ", " + l.getBlockZ(); }

    /** The checkpoint a runner returns to: the last one reached, else the first spawn. */
    Location respawnFor(int reached, Location fallback) {
        if (reached > 0 && reached <= checkpoints.size()) {
            Location l = checkpoints.get(reached - 1).respawn();
            if (l != null) return l;
        }
        return fallback;
    }

    @Override public String toString() { return String.format(Locale.ROOT, "SprintCourse[%d cp, %d pads]", checkpoints.size(), pads.size()); }
}
