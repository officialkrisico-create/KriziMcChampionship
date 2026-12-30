package nl.kmc.kmccore.arena;

import nl.kmc.kmccore.KMCCore;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.Difficulty;

import java.io.File;
import java.util.Locale;

/**
 * Makes and loads the void worlds of the games. One real server world per game and arena, named after them
 * ({@link ArenaNames#worldName}), so two games never share a world by accident and the same game always finds the
 * same one again. A world that exists is reused, never created twice; a world is never deleted or reset here — that
 * is not a thing this class can do.
 */
public final class ArenaWorldManager {

    private final KMCCore plugin;
    private final ArenaRegistry registry;

    public ArenaWorldManager(KMCCore plugin, ArenaRegistry registry) {
        this.plugin = plugin;
        this.registry = registry;
    }

    private int cfgInt(String path, int def) { return plugin.getConfig().getInt("arena-worlds." + path, def); }

    public String nameFor(String game, String arena) { return ArenaNames.worldName(game, arena); }

    public World loaded(String name) { return name == null || name.isBlank() ? null : Bukkit.getWorld(name); }

    /** True when a world folder of that name is on disk (loaded or not). */
    public boolean exists(String name) {
        return loaded(name) != null || nl.kmc.core.WorldFiles.exists(name);
    }

    /** A world no arena may ever use: the main worlds of the server. */
    public boolean isProtected(String name) {
        var worlds = Bukkit.getWorlds();
        return !worlds.isEmpty() && worlds.get(0).getName().equals(name);
    }

    /**
     * The void world of {@code game}/{@code arena}: the loaded one, else the one on disk, else a new one.
     *
     * @throws IllegalStateException when the world cannot be made or loaded
     */
    public World ensure(String game, String arena) { return ensureNamed(nameFor(game, arena), game, arena); }

    /** Same as {@link #ensure}, for a world with a given name (an imported arena brings the name of its world with it). */
    public World ensureNamed(String name, String game, String arena) {
        World w = loaded(name);
        if (w != null) { registry.registerWorld(name, game, arena); return w; }
        if (isProtected(name)) throw new IllegalStateException("'" + name + "' is a main world of the server");
        boolean existed = nl.kmc.core.WorldFiles.exists(name);
        plugin.getLogger().info("[Arena] " + (existed ? "Loading" : "Creating") + " void world '" + name + "' for " + game + "/" + arena);
        w = Bukkit.createWorld(new WorldCreator(name).generator(new VoidGenerator(cfgInt("platform-y", 64) + 1))
                .generateStructures(false));
        if (w == null) throw new IllegalStateException("the server refused to make world '" + name + "'");
        boolean first = !registry.isManagedWorld(name);
        configure(w);
        registry.registerWorld(name, game, arena);
        if (first) safePlatform(w);
        registry.markDirty();
        return w;
    }

    /** Loads a world that is only on disk, but only one this system made (never foreign worlds). @return null if not possible */
    public World loadManaged(String name) {
        World w = loaded(name);
        if (w != null) return w;
        if (!registry.isManagedWorld(name) || !nl.kmc.core.WorldFiles.exists(name)) return null;
        try {
            w = Bukkit.createWorld(new WorldCreator(name).generator(new VoidGenerator(cfgInt("platform-y", 64) + 1)).generateStructures(false));
            if (w != null) configure(w);
            return w;
        } catch (Throwable t) {
            plugin.getLogger().warning("[Arena] could not load world '" + name + "': " + t);
            return null;
        }
    }

    /** At startup: every world this system made is loaded again, so the arenas in them work after a restart. */
    public void loadAllManaged() {
        for (String name : registry.worlds().keySet()) {
            if (loaded(name) != null) continue;
            World w = loadManaged(name);
            if (w != null) plugin.getLogger().info("[Arena] loaded void world '" + name + "'");
        }
    }

    private void configure(World w) {
        w.setAutoSave(true);                                   // the arena is real: it must survive a restart
        boolean mobs = plugin.getConfig().getBoolean("arena-worlds.mob-spawning", false);
        w.setGameRule(org.bukkit.GameRules.SPAWN_MOBS, mobs);
        w.setGameRule(org.bukkit.GameRules.ADVANCE_TIME, false);
        w.setGameRule(org.bukkit.GameRules.ADVANCE_WEATHER, false);
        if (w.getFullTime() < 100) w.setTime(cfgInt("time", 6000));   // only a new world: an arena made for the night keeps its night
        w.setStorm(false);
        w.setThundering(false);
        try {
            w.setDifficulty(Difficulty.valueOf(plugin.getConfig().getString("arena-worlds.difficulty", "NORMAL").toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException ignored) { w.setDifficulty(Difficulty.NORMAL); }
        w.setSpawnLocation(0, cfgInt("platform-y", 64) + 1, 0);
    }

    /** A small platform at the spawn, so admins and players never drop into the void; only when asked for and not yet there. */
    private void safePlatform(World w) {
        if (!plugin.getConfig().getBoolean("arena-worlds.safety-platform", true)) return;
        int y = cfgInt("platform-y", 64), r = Math.max(1, cfgInt("platform-radius", 3));
        Material m = Material.matchMaterial(plugin.getConfig().getString("arena-worlds.platform-material", "SMOOTH_STONE"));
        if (m == null || !m.isBlock()) m = Material.SMOOTH_STONE;
        for (int x = -r; x <= r; x++)
            for (int z = -r; z <= r; z++) {
                var b = w.getBlockAt(x, y, z);
                if (b.getType().isAir()) b.setType(m, false);
            }
    }

    /** The place an admin or player is sent to: the spawn on the platform. */
    public Location safeSpawn(World w) {
        Location l = w.getSpawnLocation().clone();
        l.setX(0.5); l.setZ(0.5);
        return l;
    }
}
