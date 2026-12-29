package nl.kmc.pyro.plugin;

import nl.kmc.pyro.engine.*;
import nl.kmc.pyro.engine.Effect;
import nl.kmc.pyro.show.*;
import org.bukkit.*;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.*;

/** The place to try effects: a dark, empty world with a launch field and a stand to look from. */
final class TestArena {

    /** One thing to test: an effect with its settings. */
    record Subject(Effect effect, Map<String, Object> settings) {
        String text() {
            StringBuilder b = new StringBuilder(effect.info().id);
            settings.forEach((k, v) -> b.append(' ').append(k).append('=').append(v));
            return b.toString();
        }
    }

    private static final int FAR = 45;
    private final PyroEngine plugin;
    private final Map<UUID, Location> cameFrom = new HashMap<>();
    private final Map<UUID, Runnable> last = new HashMap<>();

    TestArena(PyroEngine plugin) { this.plugin = plugin; }

    /** The middle of the launch field, looking at the audience; null when it was never set or the world is gone. */
    Location middle() {
        var c = plugin.getConfig().getConfigurationSection("arena");
        if (c == null || c.getString("world") == null) return null;
        World w = Bukkit.getWorld(c.getString("world"));
        if (w == null && plugin.core() != null) w = plugin.core().getArenas().worlds().loadManaged(c.getString("world"));
        return w == null ? null : new Location(w, c.getDouble("x"), c.getDouble("y"), c.getDouble("z"), (float) c.getDouble("yaw"), 0);
    }

    void set(Location l) {
        plugin.getConfig().set("arena", null);
        plugin.getConfig().set("arena.world", l.getWorld().getName());
        plugin.getConfig().set("arena.x", l.getX());
        plugin.getConfig().set("arena.y", l.getY());
        plugin.getConfig().set("arena.z", l.getZ());
        plugin.getConfig().set("arena.yaw", (double) l.getYaw());
        plugin.saveConfig();
    }

    /** Builds it in its own void world: a black field, a stand 45 blocks away, and always night. */
    void create() {
        World w = plugin.core().getArenas().worlds().ensure("pyro_engine", "test");
        w.setTime(18000);
        int y = 64;
        for (int x = -24; x <= 24; x++) for (int z = -5; z <= 5; z++) w.getBlockAt(x, y, z).setType(x % 8 == 0 && z == 0 ? Material.SEA_LANTERN : Material.BLACK_CONCRETE, false);
        for (int x = -10; x <= 10; x++) for (int z = FAR - 3; z <= FAR + 5; z++) {
            w.getBlockAt(x, y, z).setType(Material.GRAY_CONCRETE, false);
            boolean edge = Math.abs(x) == 10 || z == FAR - 3 || z == FAR + 5;
            w.getBlockAt(x, y + 1, z).setType(edge ? Material.IRON_BARS : Material.AIR, true);
        }
        set(new Location(w, 0.5, y + 1, 0.5, 0, 0));
    }

    private Location stand(Location m) {
        double a = Math.toRadians(m.getYaw());
        Location l = m.clone().add(-Math.sin(a) * FAR, 0, Math.cos(a) * FAR);
        l.setYaw(m.getYaw() + 180);
        l.setPitch(-28);
        return l;
    }

    boolean enter(Player p) {
        Location m = middle();
        if (m == null) return false;
        if (!p.getWorld().equals(m.getWorld())) cameFrom.put(p.getUniqueId(), p.getLocation());
        p.teleportAsync(stand(m));
        return true;
    }

    /** The camera flight around the field: route "arena-pyro_engine", worked out the first time, or your own from /kmccamera. */
    boolean fly(Player p) {
        Location m = middle();
        if (m == null || plugin.core() == null) return false;
        return plugin.core().getCinematicManager().playOrAutoGenerateArenaFlyover("pyro_engine", List.of(p), m, 30, 14, null);
    }

    boolean leave(Player p) {
        Location l = cameFrom.remove(p.getUniqueId());
        if (l == null || !l.isWorldLoaded()) return false;
        p.teleportAsync(l);
        return true;
    }

    /** Where to fire: in the arena, or 25 blocks in front of a player who is somewhere else. */
    Location place(CommandSender s) {
        Location m = middle();
        if (s instanceof Player p && (m == null || !p.getWorld().equals(m.getWorld()))) {
            Location l = p.getLocation();
            double a = Math.toRadians(l.getYaw());
            Location at = l.clone().add(-Math.sin(a) * 25, 0, Math.cos(a) * 25);
            at.setYaw(l.getYaw() + 180);
            at.setPitch(0);
            return at;
        }
        return m;
    }

    /** @param gap ticks between two subjects; −1 = all at once, side by side */
    void test(CommandSender s, List<Subject> what, int gap) {
        remember(s, () -> test(s, what, gap));
        List<Shot> shots = new ArrayList<>();
        double wide = gap >= 0 ? 0 : what.stream().mapToDouble(q -> reach(q) * 2 + 3).max().orElse(20);
        for (int i = 0; i < what.size(); i++) {
            Subject q = what.get(i);
            List<String> wrong = new ArrayList<>();
            Params p = q.effect.info().read(q.settings, plugin.library(), wrong);
            if (!wrong.isEmpty()) { wrong.forEach(l -> PyroCommand.err(s, q.effect.info().id + ": " + l)); return; }
            double x = gap >= 0 ? 0 : (i - (what.size() - 1) / 2.0) * wide;
            shots.add(new Shot(gap >= 0 ? i * gap : 0, new Show.Launcher("test" + (i + 1), x, 0, 0, 0, 0), q.effect, p, 0, "test " + (i + 1)));
        }
        String text = String.join(gap >= 0 ? " -> " : " | ", what.stream().map(Subject::text).toList());
        run(s, text, shots);
        if (gap < 0) PyroCommand.info(s, "Van links naar rechts: " + text);
    }

    private double reach(Subject q) {
        Object size = q.settings.getOrDefault("size", q.effect.info().params().containsKey("size") ? q.effect.info().params().get("size").def() : 9);
        try { return Math.max(4, Double.parseDouble(String.valueOf(size))); } catch (NumberFormatException e) { return 9; }
    }

    /** A choreography on five launchers. */
    void choreo(CommandSender s, String id, Map<String, Object> settings) {
        remember(s, () -> choreo(s, id, settings));
        Show show = new Show("test");
        for (int i = -2; i <= 2; i++) show.launchers.put("l" + (i + 3), new LinkedHashMap<>(Map.of("x", i * 8)));
        Map<String, Object> line = new LinkedHashMap<>(settings);
        line.put("at", 0);
        line.put("choreo", id);
        show.timeline.add(line);
        ShowCompiler.Result r = plugin.compile(show, List.of());
        if (!r.ok()) { r.errors().forEach(e -> PyroCommand.err(s, e)); return; }
        StringBuilder text = new StringBuilder("choreo ").append(id);
        settings.forEach((k, v) -> text.append(' ').append(k).append('=').append(v));
        run(s, text.toString(), r.shots());
    }

    private void run(CommandSender s, String text, List<Shot> shots) {
        Location at = place(s);
        if (at == null) { PyroCommand.err(s, "Er is nog geen testarena: /pyro arena create"); return; }
        plugin.stopAll();
        plugin.play(text, shots, at, 0, "", 0, r -> report(s, text, r));
    }

    void report(CommandSender s, String text, PyroEngine.Run r) {
        var m = plugin.results().add(text, r);
        PyroCommand.info(s, (r.cutShort ? "Afgebroken: §f" : "Klaar: §f") + r.ticks + "§7 ticks, max §f" + r.maxStars + "§7 sterren, piek §f" + r.peak + "§7 stippen per tick, §f" + r.dropped + "§7 weggelaten, §f"
                + m.get("ms-average") + "§7 ms per tick (ergste §f" + m.get("ms-worst") + "§7), fouten: §f" + (r.problems().size() + r.show.sky.errors()));
    }

    void remember(CommandSender s, Runnable r) { last.put(id(s), r); }
    boolean again(CommandSender s) { Runnable r = last.get(id(s)); if (r == null) return false; r.run(); return true; }
    private static UUID id(CommandSender s) { return s instanceof Player p ? p.getUniqueId() : new UUID(0, 0); }
}
