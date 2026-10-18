package nl.kmc.floorfall;

import nl.kmc.floorfall.FallLogic.SectionSpec;
import nl.kmc.game.api.arcade.ArcadeLogic.Region;
import nl.kmc.game.api.arcade.ArenaConfig;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The arena of Floor Is Falling as configured ({@code arena.*}): start positions, the collapsible floor sections
 * (with their collapse order and level), the level heights, mandatory checkpoints with respawn spots, the finish at
 * the bottom, optional tokens, optional arena bounds and the void level. {@link #problems} stops an unsafe or
 * unfinishable arena from starting.
 */
final class FloorCourse {

    record Checkpoint(int index, Region region, Location respawn) { }

    record Section(String id, Region region, int order, int level, double extraSeconds) {
        SectionSpec spec() { return new SectionSpec(id, order, level, extraSeconds); }
    }

    /** Largest number of blocks one section may hold. */
    static final int MAX_BLOCKS = 40_000;

    final List<Checkpoint> checkpoints = new ArrayList<>();
    final List<Section> sections = new ArrayList<>();
    final List<Double> floors = new ArrayList<>();
    final List<Location> tokens = new ArrayList<>();
    Region finish;
    Region bounds;
    List<Location> spawns = List.of();
    World world;
    double voidY = Double.NEGATIVE_INFINITY;
    final List<String> problems = new ArrayList<>();

    static FloorCourse load(ArenaConfig arena, FileConfiguration cfg) {
        FloorCourse c = new FloorCourse();
        c.world = arena.world();
        c.spawns = arena.locs("spawns");
        if (c.world == null) { c.problems.add("geen arena-wereld (/floor world)"); return c; }
        if (c.spawns.isEmpty()) c.problems.add("geen startpunt (/floor spawn add)");
        for (Location s : c.spawns)
            if (!safe(s)) c.problems.add("startpunt " + fmt(s) + " is niet veilig (geen vloer of geen ruimte)");

        c.bounds = arena.region("bounds");
        c.finish = arena.region("finish");
        if (c.finish == null) c.problems.add("geen finish onderaan (/floor finish)");

        TreeMap<Integer, Region> cps = new TreeMap<>();
        for (var en : arena.regions("checkpoints").entrySet()) {
            try { cps.put(Integer.parseInt(en.getKey()), en.getValue()); }
            catch (NumberFormatException e) { c.problems.add("checkpoint '" + en.getKey() + "' heeft geen nummer als naam"); }
        }
        int expect = 1;
        for (var en : cps.entrySet()) {
            while (expect < en.getKey()) { c.problems.add("checkpoint " + expect + " ontbreekt (de nummers moeten 1, 2, 3... zijn)"); expect++; }
            Location respawn = arena.loc("cpspawn." + en.getKey());
            if (respawn == null) c.problems.add("checkpoint " + en.getKey() + " heeft geen respawn-punt");
            c.checkpoints.add(new Checkpoint(en.getKey(), en.getValue(), respawn));
            expect = en.getKey() + 1;
        }

        for (var en : arena.regions("sections").entrySet()) {
            String p = "arena.sections." + en.getKey();
            Region r = en.getValue();
            Section s = new Section(en.getKey(), r, cfg.getInt(p + ".order", 0), Math.max(1, cfg.getInt(p + ".level", 1)),
                    Math.max(0, cfg.getDouble(p + ".extra-seconds", 0)));
            c.sections.add(s);
            long volume = (long) (r.sizeX() * r.sizeZ() * (r.maxY() - r.minY()));
            if (volume > MAX_BLOCKS) c.problems.add("sectie " + s.id() + " is te groot (" + volume + " blokken, max " + MAX_BLOCKS + ")");
            if (!c.world.getName().equals(r.world())) c.problems.add("sectie " + s.id() + " ligt in een andere wereld");
            if (c.bounds != null && !inside(c.bounds, r)) c.problems.add("sectie " + s.id() + " ligt buiten de arena-grenzen (/floor bounds)");
            if (c.finish != null && s.order() > 0 && overlapsBelow(r, c.finish))
                c.problems.add("sectie " + s.id() + " ligt onder de finish: de finish zou instorten");
            for (Checkpoint cp : c.checkpoints)
                if (s.order() > 0 && overlapsBelow(r, cp.region()))
                    c.problems.add("sectie " + s.id() + " ligt onder checkpoint " + cp.index() + ": dat zou instorten");
        }
        if (c.sections.stream().noneMatch(s -> s.order() > 0)) c.problems.add("geen instortende secties (/floor section add <id> <volgorde> [niveau])");

        for (Object o : cfg.getList("arena.floors", List.of())) {
            if (o instanceof Number n) c.floors.add(n.doubleValue());
        }
        c.floors.sort((a, b) -> Double.compare(b, a));
        for (Location t : arena.locs("tokens")) c.tokens.add(t);

        double low = Double.MAX_VALUE, top = -Double.MAX_VALUE;
        if (c.finish != null) { low = Math.min(low, c.finish.minY()); }
        for (Location s : c.spawns) top = Math.max(top, s.getY());
        if (c.finish != null && !c.spawns.isEmpty() && c.finish.minY() >= top - 2)
            c.problems.add("de finish ligt niet lager dan de start: er is niets om naar beneden te gaan");
        if (cfg.isSet("arena.void-y")) c.voidY = cfg.getDouble("arena.void-y");
        else {
            double lowest = low;
            for (Section s : c.sections) lowest = Math.min(lowest, s.region().minY());
            c.voidY = lowest == Double.MAX_VALUE ? 0 : lowest - 12;
        }
        if (c.finish != null && c.voidY >= c.finish.minY()) c.problems.add("het void-niveau ligt boven de finish");
        for (Checkpoint cp : c.checkpoints)
            if (cp.respawn() != null && cp.respawn().getY() <= c.voidY) { c.problems.add("het void-niveau ligt boven checkpoint " + cp.index()); break; }
        return c;
    }

    private static boolean inside(Region outer, Region r) {
        return r.minX() >= outer.minX() && r.maxX() <= outer.maxX() && r.minY() >= outer.minY() && r.maxY() <= outer.maxY()
                && r.minZ() >= outer.minZ() && r.maxZ() <= outer.maxZ();
    }

    /** True when {@code section} would take away the floor of {@code r} (same columns, at or just below its bottom). */
    private static boolean overlapsBelow(Region section, Region r) {
        boolean xz = section.minX() < r.maxX() && section.maxX() > r.minX() && section.minZ() < r.maxZ() && section.maxZ() > r.minZ();
        boolean y = section.maxY() > r.minY() - 3 && section.minY() < r.minY();
        return xz && y;
    }

    static boolean safe(Location l) {
        if (l == null || l.getWorld() == null) return false;
        Block feet = l.getBlock();
        return feet.isPassable() && feet.getRelative(0, 1, 0).isPassable() && !feet.getRelative(0, -1, 0).isPassable();
    }

    static String fmt(Location l) { return l.getBlockX() + ", " + l.getBlockY() + ", " + l.getBlockZ(); }

    /** The sections as plan input. */
    List<SectionSpec> specs() {
        List<SectionSpec> out = new ArrayList<>();
        for (Section s : sections) out.add(s.spec());
        return out;
    }

    Map<String, Section> byId() {
        Map<String, Section> m = new java.util.LinkedHashMap<>();
        for (Section s : sections) m.put(s.id(), s);
        return m;
    }
}
