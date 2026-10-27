package nl.kmc.kmccore.arena;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * The persistent overview of every arena of every game ({@code plugins/KMCCore/arenas/registry.yml}) and the files
 * that belong to an arena ({@code arenas/<game>/<arena>/config.yml} = a copy of its arena sections,
 * {@code blocks.kmcarena} = its blocks). It stores what the games' own configs say; it never replaces them. No
 * server needed: everything here is files, so it is unit-tested. A damaged registry is moved aside and rebuilt from
 * the game configs — nothing is ever deleted.
 */
public final class ArenaRegistry {

    /** One arena of one game. */
    public static final class Entry {
        public final String game, arena;
        public String world = "";
        public String source = "game";
        public String hash = "";
        public long created, updated;
        public Map<String, Integer> summary = new LinkedHashMap<>();
        public int[] bounds;               // minX, minY, minZ, maxX, maxY, maxZ
        public boolean boundsManual;       // set by an admin: not recalculated from the config
        public double[] adminSpawn;        // x, y, z, yaw, pitch (in the arena's world)
        public boolean restoreOnStart;     // put the blocks back before a game starts
        public boolean hasConfig, hasBlocks;

        Entry(String game, String arena) { this.game = game; this.arena = arena; }
    }

    private static final class GameData {
        String active = ArenaNames.MAIN;
        final Map<String, Entry> arenas = new LinkedHashMap<>();
    }

    private final File dir;
    private final Logger log;
    private final Map<String, GameData> games = new LinkedHashMap<>();
    /** Worlds this system made or took over: world name -> "game/arena". */
    private final Map<String, String> worlds = new LinkedHashMap<>();
    private boolean dirty;

    public ArenaRegistry(File dir, Logger log) {
        this.dir = dir;
        this.log = log;
    }

    public File dir() { return dir; }

    // ── Persistence ───────────────────────────────────────────────────────────

    public synchronized void load() {
        games.clear();
        worlds.clear();
        File f = new File(dir, "registry.yml");
        if (!f.isFile()) return;
        try {
            YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
            ConfigurationSection w = y.getConfigurationSection("worlds");
            if (w != null) for (String name : w.getKeys(false)) worlds.put(name, w.getString(name, ""));
            ConfigurationSection g = y.getConfigurationSection("games");
            if (g != null) for (String game : g.getKeys(false)) {
                ConfigurationSection gs = g.getConfigurationSection(game);
                if (gs == null) continue;
                GameData data = new GameData();
                data.active = gs.getString("active", ArenaNames.MAIN);
                ConfigurationSection as = gs.getConfigurationSection("arenas");
                if (as != null) for (String arena : as.getKeys(false)) {
                    ConfigurationSection s = as.getConfigurationSection(arena);
                    if (s == null) continue;
                    Entry e = new Entry(game, arena);
                    e.world = s.getString("world", "");
                    e.source = s.getString("source", "game");
                    e.hash = s.getString("hash", "");
                    e.created = s.getLong("created");
                    e.updated = s.getLong("updated");
                    e.restoreOnStart = s.getBoolean("restore-on-start", false);
                    ConfigurationSection sum = s.getConfigurationSection("summary");
                    if (sum != null) for (String k : sum.getKeys(false)) e.summary.put(k, sum.getInt(k));
                    List<Integer> b = s.getIntegerList("bounds");
                    e.boundsManual = s.getBoolean("bounds-manual", false);
                    if (b.size() == 6) e.bounds = new int[]{b.get(0), b.get(1), b.get(2), b.get(3), b.get(4), b.get(5)};
                    List<Double> sp = s.getDoubleList("admin-spawn");
                    if (sp.size() == 5) e.adminSpawn = new double[]{sp.get(0), sp.get(1), sp.get(2), sp.get(3), sp.get(4)};
                    e.hasConfig = configFile(game, arena).isFile();
                    e.hasBlocks = blocksFile(game, arena).isFile();
                    data.arenas.put(arena, e);
                }
                games.put(game, data);
            }
        } catch (Throwable t) {
            // a damaged registry is kept for inspection and rebuilt from the game configs
            File aside = new File(dir, "registry.corrupt-" + System.currentTimeMillis() + ".yml");
            try { Files.move(f.toPath(), aside.toPath(), StandardCopyOption.REPLACE_EXISTING); } catch (IOException ignored) { }
            games.clear();
            worlds.clear();
            log.severe("[Arena] registry.yml could not be read (" + t + "); moved to " + aside.getName() + " and rebuilding from the game configs");
        }
    }

    public synchronized void markDirty() { dirty = true; }

    /** Writes the registry when something changed. @return false when writing failed */
    public synchronized boolean flush() {
        if (!dirty) return true;
        YamlConfiguration y = new YamlConfiguration();
        y.set("version", 1);
        for (var en : worlds.entrySet()) y.set("worlds." + en.getKey(), en.getValue());
        for (var ge : games.entrySet()) {
            String base = "games." + ge.getKey();
            y.set(base + ".active", ge.getValue().active);
            for (Entry e : ge.getValue().arenas.values()) {
                String p = base + ".arenas." + e.arena;
                y.set(p + ".world", e.world);
                y.set(p + ".source", e.source);
                y.set(p + ".hash", e.hash);
                y.set(p + ".created", e.created);
                y.set(p + ".updated", e.updated);
                y.set(p + ".restore-on-start", e.restoreOnStart);
                for (var s : e.summary.entrySet()) y.set(p + ".summary." + s.getKey(), s.getValue());
                y.set(p + ".bounds-manual", e.boundsManual);
                if (e.bounds != null) { List<Integer> b = new ArrayList<>(); for (int v : e.bounds) b.add(v); y.set(p + ".bounds", b); }
                if (e.adminSpawn != null) { List<Double> b = new ArrayList<>(); for (double v : e.adminSpawn) b.add(v); y.set(p + ".admin-spawn", b); }
            }
        }
        try {
            Files.createDirectories(dir.toPath());
            File tmp = new File(dir, "registry.yml.tmp");
            y.save(tmp);
            Files.move(tmp.toPath(), new File(dir, "registry.yml").toPath(), StandardCopyOption.REPLACE_EXISTING);
            dirty = false;
            return true;
        } catch (IOException e) {
            log.severe("[Arena] could not write registry.yml: " + e);
            return false;
        }
    }

    // ── Entries ───────────────────────────────────────────────────────────────

    public synchronized List<String> games() { return new ArrayList<>(games.keySet()); }

    public synchronized List<Entry> arenas(String game) {
        GameData d = games.get(game);
        return d == null ? List.of() : new ArrayList<>(d.arenas.values());
    }

    public synchronized Entry get(String game, String arena) {
        GameData d = games.get(game);
        return d == null ? null : d.arenas.get(arena);
    }

    public synchronized String active(String game) {
        GameData d = games.get(game);
        return d == null ? ArenaNames.MAIN : d.active;
    }

    public synchronized Entry activeEntry(String game) { return get(game, active(game)); }

    public synchronized void setActive(String game, String arena) {
        games.computeIfAbsent(game, k -> new GameData()).active = arena;
        dirty = true;
    }

    /** The entry of {@code arena}, made when it did not exist. */
    public synchronized Entry ensure(String game, String arena, String source) {
        GameData d = games.computeIfAbsent(game, k -> new GameData());
        Entry e = d.arenas.get(arena);
        if (e == null) {
            e = new Entry(game, arena);
            e.created = System.currentTimeMillis();
            e.updated = e.created;
            e.source = source;
            d.arenas.put(arena, e);
            dirty = true;
        }
        return e;
    }

    /**
     * Takes an arena out of the overview. Its files are moved to {@code _removed/}, not deleted, and the world
     * is not touched. @return the removed entry, or null
     */
    public synchronized Entry remove(String game, String arena) {
        GameData d = games.get(game);
        if (d == null) return null;
        Entry e = d.arenas.remove(arena);
        if (e == null) return null;
        if (d.active.equals(arena)) d.active = ArenaNames.MAIN;
        dirty = true;
        File from = arenaDir(game, arena);
        if (from.isDirectory()) {
            File to = new File(new File(dir, "_removed"), System.currentTimeMillis() + "-" + game + "-" + arena);
            try {
                Files.createDirectories(to.getParentFile().toPath());
                Files.move(from.toPath(), to.toPath());
            } catch (IOException ex) { log.warning("[Arena] could not move " + from + " aside: " + ex); }
        }
        return e;
    }

    // ── Worlds ────────────────────────────────────────────────────────────────

    public synchronized void registerWorld(String world, String game, String arena) {
        if (!(game + "/" + arena).equals(worlds.put(world, game + "/" + arena))) dirty = true;
    }

    public synchronized boolean isManagedWorld(String world) { return worlds.containsKey(world); }

    public synchronized Map<String, String> worlds() { return new LinkedHashMap<>(worlds); }

    // ── Files ─────────────────────────────────────────────────────────────────

    public File arenaDir(String game, String arena) {
        String g = ArenaNames.clean(game), a = ArenaNames.clean(arena);
        if (g == null || a == null) throw new IllegalArgumentException("unsafe name: " + game + "/" + arena);
        return new File(new File(dir, g), a);
    }

    public File configFile(String game, String arena) { return new File(arenaDir(game, arena), "config.yml"); }

    public File blocksFile(String game, String arena) { return new File(arenaDir(game, arena), "blocks.kmcarena"); }

    /** Entities, chest contents, signs ... of the arena (see {@link ArenaScenery}). */
    public File sceneryFile(String game, String arena) { return new File(arenaDir(game, arena), "scenery.kmcarena"); }

    private static String key(String section) { return section.replace('.', '~'); }

    /** Saves the raw arena sections; the previous snapshot is kept as {@code config.prev.yml}. */
    public synchronized void writeConfigSnapshot(String game, String arena, Map<String, Object> rawSections) throws IOException {
        File f = configFile(game, arena);
        Files.createDirectories(f.getParentFile().toPath());
        YamlConfiguration y = new YamlConfiguration();
        y.set("game", game);
        y.set("arena", arena);
        y.set("saved", System.currentTimeMillis());
        y.set("sections", new ArrayList<>(rawSections.keySet()));
        for (var en : rawSections.entrySet()) {
            Object v = en.getValue();
            if (v instanceof Map<?, ?> m) y.createSection("data." + key(en.getKey()), castMap(m));
            else y.set("data." + key(en.getKey()), v);
        }
        File tmp = new File(f.getParentFile(), "config.yml.tmp");
        y.save(tmp);
        if (f.isFile()) Files.copy(f.toPath(), new File(f.getParentFile(), "config.prev.yml").toPath(), StandardCopyOption.REPLACE_EXISTING);
        Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING);
        Entry e = get(game, arena);
        if (e != null) e.hasConfig = true;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castMap(Map<?, ?> m) { return (Map<String, Object>) m; }

    /** The raw arena sections of a snapshot, or null when there is none (or it cannot be read). */
    public synchronized Map<String, Object> readConfigSnapshot(String game, String arena) {
        File f = configFile(game, arena);
        if (!f.isFile()) return null;
        try {
            YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
            List<String> sections = y.getStringList("sections");
            ConfigurationSection data = y.getConfigurationSection("data");
            if (data == null && !sections.isEmpty()) return null;
            Map<String, Object> out = new LinkedHashMap<>();
            for (String s : sections) {
                if (data == null || !data.contains(key(s))) continue;
                Object o = data.get(key(s));
                out.put(s, ArenaSpec.extractRaw(data, List.of(key(s))).get(key(s)));
                if (o == null) out.remove(s);
            }
            return out;
        } catch (Throwable t) {
            log.warning("[Arena] snapshot " + f + " could not be read: " + t);
            return null;
        }
    }

    /** A copy of the current snapshot under {@code backups/}, so an overwrite can be undone. @return the copy, or null */
    public synchronized File backup(String game, String arena, String why) {
        File f = configFile(game, arena);
        if (!f.isFile()) return null;
        try {
            File to = new File(new File(arenaDir(game, arena), "backups"), System.currentTimeMillis() + "-" + ArenaNames.clean(why) + ".yml");
            Files.createDirectories(to.getParentFile().toPath());
            Files.copy(f.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return to;
        } catch (IOException e) {
            log.warning("[Arena] backup failed: " + e);
            return null;
        }
    }
}
