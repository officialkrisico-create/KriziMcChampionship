package nl.kmc.kmccore.arena;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.arena.ArenaRegistry.Entry;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The one central arena system. The games keep setting up their arena with their own commands (the primary way); this
 * class watches those configs, mirrors the arena of each game into the {@link ArenaRegistry} (world, spawns, regions,
 * bounds, a copy of the settings) the moment a game saves, links it to the game's own void world and offers the
 * overview and management behind {@code /kmcarena} and {@code /kmctest}. The game's config stays the working copy of
 * the arena that is active; the registry and its snapshot files are a mirror and a library of other arenas — a failed
 * sync only logs, it never touches the game's config.
 */
public final class ArenaService {

    /** A line of a validation report: level E(rror), W(arning) or I(nfo). */
    public record Problem(char level, String text) { }

    public static final String SOURCE_GAME = "game", SOURCE_TEST = "kmctest", SOURCE_CREATED = "created";

    private final KMCCore plugin;
    private final ArenaRegistry registry;
    private final ArenaWorldManager worlds;
    private final ArenaSnapshots snapshots;
    private final ArenaDownloadServer downloads;
    private final ArenaScenery scenery;
    private final Map<String, ArenaGameBinding> bindings = new LinkedHashMap<>();
    private final Map<String, String> pending = new LinkedHashMap<>();
    private final Map<String, String> defaultHashes = new HashMap<>();
    private String sourceOverride;
    private BukkitTask flushTask, syncTask;

    public ArenaService(KMCCore plugin) {
        this.plugin = plugin;
        this.registry = new ArenaRegistry(new File(plugin.getDataFolder(), "arenas"), plugin.getLogger());
        this.worlds = new ArenaWorldManager(plugin, registry);
        this.snapshots = new ArenaSnapshots(plugin);
        this.downloads = new ArenaDownloadServer(plugin);
        this.scenery = new ArenaScenery(plugin);
    }

    public ArenaRegistry registry() { return registry; }
    public ArenaWorldManager worlds() { return worlds; }
    public ArenaSnapshots snapshots() { return snapshots; }
    public ArenaDownloadServer downloads() { return downloads; }
    public ArenaScenery scenery() { return scenery; }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    public void start() {
        registry.load();
        // At once, not a tick later: the games start after this plugin and look up the world of their arena while they do. A world that
        // is not there yet costs them their arena (and some then save the empty one).
        worlds.loadAllManaged();
        // Drop-in arenas: zips in arenas/_imports/ are installed a few seconds after startup, when every game has announced itself.
        if (plugin.getConfig().getBoolean("arena-import.auto", true))
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                try { installImports(t -> plugin.getLogger().info("[Arena] " + t.replaceAll("§.", ""))); }
                catch (Throwable t) { plugin.getLogger().warning("[Arena] automatic import failed: " + t); }
            }, 100L);
        flushTask = Bukkit.getScheduler().runTaskTimer(plugin, registry::flush, 200L, 200L);
        plugin.getLogger().info("[Arena] registry loaded: " + registry.games().size() + " game(s) with arenas, "
                + registry.worlds().size() + " managed world(s)");
    }

    public void shutdown() {
        if (flushTask != null) flushTask.cancel();
        if (syncTask != null) syncTask.cancel();
        for (String g : new ArrayList<>(pending.keySet())) syncNow(g, pending.remove(g));
        downloads.stop();
        registry.flush();
    }

    // ── Games ─────────────────────────────────────────────────────────────────

    /** A game announces itself; its existing arena is picked up a moment later, nothing has to be set up again. */
    public void bind(ArenaGameBinding b) {
        bindings.put(b.gameId(), b);
        requestSync(b.gameId());
    }

    public ArenaGameBinding binding(String gameId) { return bindings.get(gameId); }

    public List<ArenaGameBinding> bindings() { return new ArrayList<>(bindings.values()); }

    public ArenaNames.Match resolve(String token) {
        Map<String, String> names = new LinkedHashMap<>();
        for (ArenaGameBinding b : bindings.values()) names.put(b.gameId(), b.displayName());
        return ArenaNames.resolveGame(token, names);
    }

    // ── Syncing ───────────────────────────────────────────────────────────────

    /** Everything a sync requested inside {@code r} counts as coming from {@code source} (e.g. "kmctest"). */
    public void withSource(String source, Runnable r) {
        String old = sourceOverride;
        sourceOverride = source;
        try { r.run(); } finally { sourceOverride = old; }
    }

    /** A game saved its config (or an admin ran one of its commands): mirror its arena shortly, coalescing bursts of saves. */
    public synchronized void requestSync(String gameId) {          // games may save their config from any thread
        if (!bindings.containsKey(gameId)) return;
        pending.putIfAbsent(gameId, sourceOverride);
        if (syncTask != null) return;
        syncTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            List<Map.Entry<String, String>> due;
            synchronized (this) {
                syncTask = null;
                due = new ArrayList<>(pending.entrySet());
                pending.clear();
            }
            for (var en : due) syncNow(en.getKey(), en.getValue());
        }, 10L);
    }

    private String defaultHash(ArenaGameBinding b) {
        return defaultHashes.computeIfAbsent(b.gameId(), k -> {
            try (InputStream in = b.plugin().getResource("config.yml")) {
                if (in == null) return "";
                YamlConfiguration y = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
                return ArenaSpec.hash(ArenaSpec.extract(y, b.arenaSections()));
            } catch (Throwable t) { return ""; }
        });
    }

    /**
     * Mirrors the arena of a game into the registry. Reads the game's config, writes only the registry and the
     * snapshot file; when that fails the old snapshot stays and the game's config is untouched.
     *
     * @return the entry, or null when the game has no arena (yet)
     */
    public Entry syncNow(String gameId, String source) {
        ArenaGameBinding b = bindings.get(gameId);
        if (b == null) return null;
        try {
            FileConfiguration cfg = b.plugin().getConfig();
            var tree = ArenaSpec.extract(cfg, b.arenaSections());
            String arena = registry.active(gameId);
            Entry e = registry.get(gameId, arena);
            boolean meaningful = ArenaSpec.meaningful(tree, defaultHash(b));
            if (!meaningful && e == null) return null;
            String src = source != null ? source : SOURCE_GAME;
            if (e == null) e = registry.ensure(gameId, arena, src);
            String hash = ArenaSpec.hash(tree);
            if (hash.equals(e.hash) && e.hasConfig) return e;

            registry.writeConfigSnapshot(gameId, arena, ArenaSpec.extractRaw(cfg, b.arenaSections()));
            e.hasConfig = true;
            e.hash = hash;
            e.updated = System.currentTimeMillis();
            if (source != null) e.source = source;
            else if (SOURCE_TEST.equals(e.source) || SOURCE_CREATED.equals(e.source)) e.source = SOURCE_GAME;   // an admin changed it
            String w = ArenaSpec.findWorld(tree);
            e.world = w == null ? "" : w;
            e.summary = new LinkedHashMap<>(ArenaSpec.summary(tree));
            if (!e.boundsManual) {
                int[] preferred = b.preferredBounds(tree);
                e.bounds = preferred != null ? preferred : ArenaSpec.bounds(tree, plugin.getConfig().getInt("arena-snapshots.margin", 8));
            }
            registry.markDirty();
            plugin.getLogger().info("[Arena] " + gameId + "/" + arena + " registered (" + e.summary + ", world "
                    + (e.world.isEmpty() ? "-" : e.world) + ", source " + e.source + ")");
            return e;
        } catch (Throwable t) {
            plugin.getLogger().warning("[Arena] sync of " + gameId + " failed, the game's config is untouched: " + t);
            return registry.activeEntry(gameId);
        }
    }

    public void syncAll(String source) { for (String g : new ArrayList<>(bindings.keySet())) syncNow(g, source); }

    // ── Questions ─────────────────────────────────────────────────────────────

    public String activeArena(String game) { return registry.active(game); }

    public Entry activeEntry(String game) { return registry.activeEntry(game); }

    /** True when the game's arena was set up by hand (or its own commands) — not generated by /kmctest. */
    public boolean hasRealArena(String game) {
        Entry e = registry.activeEntry(game);
        return e != null && !SOURCE_TEST.equals(e.source) && (!e.world.isEmpty() || e.summary.getOrDefault("points", 0) > 0
                || e.summary.getOrDefault("regions", 0) > 0);
    }

    public boolean hasAnyArena(String game) {
        Entry e = registry.activeEntry(game);
        return e != null && (!e.world.isEmpty() || e.summary.getOrDefault("points", 0) > 0 || e.summary.getOrDefault("regions", 0) > 0);
    }

    public String designatedWorld(String game, String arena) { return worlds.nameFor(game, arena); }

    /** The world the arena lives in: the one its config names, else the game's own void world (not made yet). */
    public String arenaWorldName(Entry e) { return e.world.isEmpty() ? worlds.nameFor(e.game, e.arena) : e.world; }

    /** The place to send an admin to look at an arena (the spawn set with /kmcarena setspawn, else the first spawn). */
    public Location arenaSpot(String game, String arena) {
        Entry e = registry.get(game, arena);
        if (e == null) return null;
        World w = Bukkit.getWorld(arenaWorldName(e));
        if (w == null) w = worlds.loadManaged(arenaWorldName(e));
        if (w == null) return null;
        if (e.adminSpawn != null) return new Location(w, e.adminSpawn[0], e.adminSpawn[1], e.adminSpawn[2], (float) e.adminSpawn[3], (float) e.adminSpawn[4]);
        var raw = registry.readConfigSnapshot(game, arena);
        if (raw != null) {
            YamlConfiguration y = new YamlConfiguration();
            ArenaSpec.apply(raw, y);
            ArenaGameBinding b = bindings.get(game);
            var p = ArenaSpec.firstPoint(ArenaSpec.extract(y, b != null ? b.arenaSections() : ArenaSpec.DEFAULT_SECTIONS));
            if (p != null) return new Location(w, p.x(), p.y() + 0.1, p.z(), p.yaw(), p.pitch());
        }
        return worlds.safeSpawn(w);
    }

    // ── Validation ────────────────────────────────────────────────────────────

    public List<Problem> validate(String game, String arena) {
        List<Problem> out = new ArrayList<>();
        ArenaGameBinding b = bindings.get(game);
        Entry e = registry.get(game, arena);
        if (e == null) {
            out.add(new Problem('E', "Geen arena '" + arena + "' voor " + game + ". Stel hem in met het eigen commando van de game, of maak hem met /kmcarena create."));
            return out;
        }
        boolean active = registry.active(game).equals(arena);
        if (active) {
            if (b == null) out.add(new Problem('W', "De game is niet geladen: alleen de registratie is gecontroleerd."));
            else for (String s : b.issues()) out.add(new Problem('E', s));
        } else {
            out.add(new Problem('I', "Dit is niet de actieve arena: de game-validatie loopt alleen voor de actieve (/kmcarena use " + game + " " + arena + ")."));
            if (!e.hasConfig) out.add(new Problem('E', "Dit arenaprofiel is nog leeg: activeer het en stel het in met de commando's van de game."));
        }
        String wn = arenaWorldName(e);
        World w = Bukkit.getWorld(wn);
        if (e.world.isEmpty()) out.add(new Problem(active && b != null && b.issues().isEmpty() ? 'I' : 'W',
                "De arena-instellingen noemen geen wereld; de eigen void-wereld is " + wn + "."));
        if (w == null) {
            if (!worlds.exists(wn)) out.add(new Problem('E', "Wereld '" + wn + "' bestaat niet. Maak hem met /kmcarena world " + game + " create (alleen de eigen void-wereld)."));
            else if (!registry.isManagedWorld(wn)) out.add(new Problem('E', "Wereld '" + wn + "' staat op schijf maar is niet geladen (laad hem met je wereldbeheer)."));
            else out.add(new Problem('E', "Wereld '" + wn + "' is niet geladen; /kmcarena world " + game + " create laadt hem."));
        }
        String designated = worlds.nameFor(game, arena);
        if (!e.world.isEmpty() && !e.world.equals(designated))
            out.add(new Problem('I', "De arena staat in '" + e.world + "', niet in de eigen void-wereld '" + designated + "'."));
        if (e.summary.getOrDefault("spawns", 0) == 0 && e.hasConfig && !LobbyBinding.ID.equals(game)) out.add(new Problem('W', "Geen spawn-locaties gevonden in de arena-instellingen."));
        if (e.bounds == null) out.add(new Problem('I', "Geen arena-grenzen bekend: opslaan van blokken kan pas na /kmcarena bounds."));
        else if (ArenaSnapshots.volume(e.bounds) > snapshots.maxBlocks())
            out.add(new Problem('W', "De arena-grenzen zijn te groot voor een blokken-snapshot (" + ArenaSnapshots.volume(e.bounds) + " blokken)."));
        if (!e.hasConfig) out.add(new Problem('W', "Er is nog geen kopie van de instellingen opgeslagen."));
        return out;
    }

    // ── Starting a game ───────────────────────────────────────────────────────

    /**
     * Before a game starts: the arena's world has to be loaded (a world made by this system is loaded when it is
     * not), and blocks are put back first when the arena is set to restore on start. {@code done} gets the problems
     * found (empty = all well); the game's own start still does its own checks.
     */
    public void prepareForStart(String game, Consumer<List<String>> done) {
        List<String> problems = new ArrayList<>();
        Entry e = registry.activeEntry(game);
        if (e == null) { done.accept(problems); return; }
        String wn = arenaWorldName(e);
        World w = Bukkit.getWorld(wn);
        if (w == null) w = worlds.loadManaged(wn);
        if (w == null) {
            problems.add("wereld '" + wn + "' van de arena is niet geladen of bestaat niet");
            done.accept(problems);
            return;
        }
        if (!e.restoreOnStart || !e.hasBlocks) { done.accept(problems); return; }
        final World world = w;
        try {
            var snap = snapshots.read(registry.blocksFile(game, e.arena));
            snapshots.restore(world, snap, r -> {
                if (!r.ok()) problems.add("arena herstellen mislukt: " + r.message());
                else {
                    plugin.getLogger().info("[Arena] " + game + "/" + e.arena + " restored before start (" + r.changed() + " blocks changed)");
                    applyScenery(world, game, e.arena, e.bounds, s -> plugin.getLogger().info("[Arena] " + s.replaceAll("§.", "")));
                }
                done.accept(problems);
            });
        } catch (Throwable t) {
            problems.add("arena-snapshot onleesbaar: " + t.getMessage());
            done.accept(problems);
        }
    }

    // ── Management ────────────────────────────────────────────────────────────

    /** A new, empty arena profile with its own void world (made when needed). */
    public String create(String game, String rawArena) {
        String arena = ArenaNames.arenaId(rawArena);
        if (arena == null) return "Ongeldige arena-naam '" + rawArena + "' (letters, cijfers, - en _).";
        if (registry.get(game, arena) != null) return "Arena '" + arena + "' bestaat al voor " + game + ".";
        Entry e = registry.ensure(game, arena, SOURCE_CREATED);
        try {
            World w = worlds.ensure(game, arena);
            e.world = w.getName();
        } catch (Throwable t) {
            registry.remove(game, arena);
            return "De wereld kon niet worden gemaakt: " + t.getMessage();
        }
        registry.markDirty();
        return null;
    }

    /**
     * Makes {@code arena} the active arena of the game: the current arena is saved first, then the profile's settings
     * replace the game's arena sections (only those). @return an error message, or null
     */
    public String use(String game, String arena, boolean confirm) {
        ArenaGameBinding b = bindings.get(game);
        Entry target = registry.get(game, arena);
        if (b == null) return "De game " + game + " is niet geladen.";
        if (target == null) return "Arena '" + arena + "' bestaat niet voor " + game + ".";
        String current = registry.active(game);
        if (current.equals(arena)) return "Arena '" + arena + "' is al de actieve arena van " + game + ".";
        var raw = registry.readConfigSnapshot(game, arena);
        if (raw == null && !confirm) return "Dit profiel is leeg: activeren wist de arena-instellingen van de game (de huidige arena blijft bewaard als '" + current
                + "'). Herhaal met 'confirm' als je dat wilt.";
        syncNow(game, null);                                               // the current arena is saved first
        registry.backup(game, current, "before-use-" + arena);
        FileConfiguration cfg = b.plugin().getConfig();
        for (String s : b.arenaSections()) cfg.set(s, null);
        if (raw != null) ArenaSpec.apply(raw, cfg);
        registry.setActive(game, arena);
        b.plugin().saveConfig();
        try { b.plugin().reloadConfig(); } catch (Throwable ignored) { }
        syncNow(game, null);
        return null;
    }

    public String remove(String game, String arena, boolean confirm) {
        if (registry.get(game, arena) == null) return "Arena '" + arena + "' bestaat niet voor " + game + ".";
        if (registry.active(game).equals(arena)) return "Dit is de actieve arena; activeer eerst een andere (of laat hem staan).";
        if (!confirm) return "Dit haalt '" + arena + "' uit het overzicht (de bestanden worden verplaatst naar arenas/_removed, de wereld blijft). Herhaal met 'confirm'.";
        registry.remove(game, arena);
        return null;
    }

    /** Saves the settings (now) and, when the bounds are known, the blocks. */
    public void save(String game, String arena, Consumer<String> say) {
        Entry e = registry.get(game, arena);
        if (e == null) { say.accept("§cArena '" + arena + "' bestaat niet voor " + game + "."); return; }
        if (registry.active(game).equals(arena)) {
            syncNow(game, null);
            say.accept("§aInstellingen opgeslagen.");
        } else say.accept("§7Dit is niet de actieve arena: de instellingen staan al in zijn profiel.");
        if (e.bounds == null) { say.accept("§eGeen arena-grenzen bekend: blokken niet opgeslagen. Stel ze in met /kmcarena pos1, pos2 en bounds."); return; }
        World w = Bukkit.getWorld(arenaWorldName(e));
        if (w == null) { say.accept("§cDe wereld '" + arenaWorldName(e) + "' is niet geladen: blokken niet opgeslagen."); return; }
        say.accept("§7Blokken opslaan (" + ArenaSnapshots.volume(e.bounds) + ")...");
        snapshots.save(w, e.bounds, registry.blocksFile(game, arena), r -> {
            if (r.ok()) { e.hasBlocks = true; registry.markDirty(); say.accept("§aBlokken opgeslagen: " + r.blocks() + " blokken."); }
            else say.accept("§c" + r.message() + " (de vorige snapshot is niet aangeraakt)");
            if (r.ok()) saveScenery(w, game, arena, e, say);
        });
    }

    /** Reads the entities, chest contents, signs ... in the bounds and keeps them next to the blocks. */
    private void saveScenery(World w, String game, String arena, Entry e, Consumer<String> say) {
        if (!scenery.enabled() || e.bounds == null) return;
        scenery.capture(w, e.bounds, s -> {
            if (s == null) return;
            try {
                SceneryCodec.write(registry.sceneryFile(game, arena), s);
                say.accept("§aOmgeving opgeslagen: " + s.entities().size() + " entities, " + s.tiles().size() + " kisten/borden/etc.");
            } catch (Throwable t) { say.accept("§cDe omgeving kon niet worden opgeslagen: " + t.getMessage()); }
        }, say);
    }

    /** Puts the saved entities, chest contents and signs back (nothing doubles: what is already there stays). */
    private void applyScenery(World w, String game, String arena, int[] bounds, Consumer<String> say) {
        File f = registry.sceneryFile(game, arena);
        if (!scenery.enabled() || !f.isFile()) return;
        try {
            var s = SceneryCodec.read(f, scenery.maxRecords(), scenery.maxRecordBytes());
            var r = scenery.apply(w, s, bounds, false);
            say.accept("§aOmgeving hersteld: " + r.entitiesAdded() + " entities geplaatst (" + r.entitiesKept() + " stonden er al), " + r.tiles() + " kisten/borden/etc."
                    + (r.failed() > 0 ? " §e" + r.failed() + " mislukt." : ""));
        } catch (Throwable t) { say.accept("§cDe omgeving kon niet worden hersteld: " + t.getMessage()); }
    }

    /** Puts the saved blocks back. Overwriting different blocks needs {@code confirm}; filling gaps never does. */
    public void load(String game, String arena, boolean confirm, Consumer<String> say) {
        Entry e = registry.get(game, arena);
        if (e == null) { say.accept("§cArena '" + arena + "' bestaat niet voor " + game + "."); return; }
        if (!registry.blocksFile(game, arena).isFile()) { say.accept("§cEr is nog geen blokken-snapshot (/kmcarena save " + game + " " + arena + ")."); return; }
        BlockCodec.Snapshot snap;
        try { snap = snapshots.read(registry.blocksFile(game, arena)); }
        catch (Throwable t) { say.accept("§cDe snapshot is onleesbaar: " + t.getMessage()); return; }
        World w = Bukkit.getWorld(snap.world());
        if (w == null) w = worlds.loadManaged(snap.world());
        if (w == null) { say.accept("§cDe wereld '" + snap.world() + "' van de snapshot is niet geladen."); return; }
        final World world = w;
        say.accept("§7Vergelijken met de huidige arena...");
        snapshots.diff(world, snap, d -> {
            if (d.missing() == 0 && d.overwrite() == 0) {
                say.accept("§aDe arena is al in orde (" + d.total() + " blokken kloppen).");
                applyScenery(world, game, arena, e.bounds, say);
                return;
            }
            if (d.overwrite() > 0 && !confirm) {
                say.accept("§e" + d.overwrite() + " blokken in de arena wijken af en zouden worden overschreven (" + d.missing() + " ontbreken).");
                say.accept("§eHerhaal met 'confirm' om de arena terug te zetten: /kmcarena load " + game + " " + arena + " confirm");
                return;
            }
            say.accept("§7Herstellen: " + d.missing() + " ontbrekend, " + d.overwrite() + " overschreven...");
            snapshots.restore(world, snap, r -> {
                say.accept(r.ok() ? "§aArena hersteld (" + r.changed() + " blokken gewijzigd)." : "§c" + r.message());
                if (r.ok()) applyScenery(world, game, arena, e.bounds, say);
            });
        });
    }

    // ── Download (export) and import ──────────────────────────────────────────

    public File exportsDir(String game) { return new File(new File(registry.dir(), "_exports"), ArenaNames.clean(game)); }

    public File importsDir() { return new File(registry.dir(), "_imports"); }

    /** The finished download: the zip on disk, and a link when the web server could make one. */
    public record Exported(File zip, String url, String linkProblem) { }

    /**
     * Packs an arena into one zip in {@code arenas/_exports/<game>/} (settings, blocks and, for the lobby, its extra
     * files) and makes a temporary download link. The blocks are read fresh when the bounds are known.
     */
    public void export(String game, String arena, boolean withBlocks, Consumer<String> say, Consumer<Exported> done) {
        Entry e = registry.get(game, arena);
        ArenaGameBinding b = bindings.get(game);
        if (e == null) { say.accept("§cGeen arena '" + arena + "' voor " + game + "."); return; }
        if (registry.active(game).equals(arena)) syncNow(game, null);
        File cfg = registry.configFile(game, arena);
        if (!cfg.isFile()) { say.accept("§cDeze arena heeft nog geen opgeslagen instellingen: stel hem eerst in met het commando van de game."); return; }

        File dir = exportsDir(game);
        String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss").format(new java.util.Date());
        File zip = new File(dir, ArenaNames.clean(game) + "-" + ArenaNames.clean(arena) + "-" + stamp + ".zip");
        World w = Bukkit.getWorld(arenaWorldName(e));
        long maxVol = snapshots.maxBlocks();
        if (withBlocks && e.bounds != null && w != null && ArenaSnapshots.volume(e.bounds) <= maxVol) {
            File tmp = new File(dir, ".tmp-" + stamp + ".kmcarena");
            say.accept("§7Blokken lezen (" + ArenaSnapshots.volume(e.bounds) + ")...");
            try { java.nio.file.Files.createDirectories(dir.toPath()); } catch (Exception ignored) { }
            snapshots.save(w, e.bounds, tmp, r -> {
                if (!r.ok()) say.accept("§e" + r.message() + " — de download bevat geen verse blokken.");
                File blocksFile = r.ok() ? tmp : existingBlocks(game, arena, say);
                sceneryForExport(game, arena, e, w, dir, stamp, say, (sc, tempSc) -> pack(game, arena, e, b, cfg, blocksFile, r.ok(), sc, tempSc, zip, say, done));
            });
        } else {
            if (withBlocks && e.bounds == null) say.accept("§eGeen arena-grenzen bekend: de download bevat geen verse blokken (/kmcarena bounds).");
            else if (withBlocks && w == null) say.accept("§eDe wereld '" + arenaWorldName(e) + "' is niet geladen: geen verse blokken.");
            else if (withBlocks) say.accept("§eDe arena is te groot voor een blokken-snapshot: alleen instellingen.");
            File blocksFile = withBlocks ? existingBlocks(game, arena, say) : null;
            if (withBlocks) sceneryForExport(game, arena, e, w, dir, stamp, say, (sc, tempSc) -> pack(game, arena, e, b, cfg, blocksFile, false, sc, tempSc, zip, say, done));
            else pack(game, arena, e, b, cfg, null, false, null, false, zip, say, done);
        }
    }

    /** Reads the scenery fresh when it can (otherwise takes the saved one) and hands over the file and whether it is temporary. */
    private void sceneryForExport(String game, String arena, Entry e, World w, File dir, String stamp, Consumer<String> say,
                                  java.util.function.BiConsumer<File, Boolean> then) {
        File saved = registry.sceneryFile(game, arena);
        File fallback = saved.isFile() ? saved : null;
        if (!scenery.enabled()) { then.accept(null, false); return; }
        if (e.bounds == null || w == null || ArenaSnapshots.volume(e.bounds) > snapshots.maxBlocks()) { then.accept(fallback, false); return; }
        say.accept("§7Entities, kistinhoud en borden lezen...");
        scenery.capture(w, e.bounds, s -> {
            if (s == null) { then.accept(fallback, false); return; }
            File tmp = new File(dir, ".tmp-" + stamp + ".scenery");
            try {
                java.nio.file.Files.createDirectories(dir.toPath());
                SceneryCodec.write(tmp, s);
                say.accept("§7In de download: " + s.entities().size() + " entities en " + s.tiles().size() + " kisten/borden/etc.");
                then.accept(tmp, true);
            } catch (Throwable t) {
                say.accept("§e" + t.getMessage() + " — de download bevat geen verse omgeving.");
                then.accept(fallback, false);
            }
        }, say);
    }

    private File existingBlocks(String game, String arena, Consumer<String> say) {
        File f = registry.blocksFile(game, arena);
        if (f.isFile()) { say.accept("§7De bij /kmcarena save opgeslagen blokken worden meegenomen."); return f; }
        return null;
    }

    private void pack(String game, String arena, Entry e, ArenaGameBinding b, File cfg, File blocks, boolean tempBlocks,
                      File sceneryFile, boolean tempScenery, File zip, Consumer<String> say, Consumer<Exported> done) {
        var extras = b != null ? b.extraFiles() : Map.<String, File>of();
        var manifest = new ArenaPackage.Manifest(ArenaPackage.FORMAT, game, arena, System.currentTimeMillis(), arenaWorldName(e), e.bounds,
                blocks != null, List.of());
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            String err = null;
            try { ArenaPackage.write(zip, manifest, cfg, blocks, sceneryFile, extras); }
            catch (Throwable t) { err = t.getMessage(); }
            finally {
                if (tempBlocks && blocks != null) blocks.delete();
                if (tempScenery && sceneryFile != null) sceneryFile.delete();
            }
            final String error = err;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (error != null) { say.accept("§cDe download kon niet worden gemaakt: " + error); return; }
                String url = null, problem = null;
                try { url = downloads.publish(zip); }
                catch (Throwable t) { problem = t.getMessage(); }
                plugin.getLogger().info("[Arena] exported " + game + "/" + arena + " to " + zip.getName());
                done.accept(new Exported(zip, url, problem));
            });
        });
    }

    /** The zip files in {@code _exports/<game>/} (newest first), or in every game folder when {@code game} is null. */
    public List<File> exports(String game) {
        List<File> out = new ArrayList<>();
        File root = new File(registry.dir(), "_exports");
        File[] dirs = game != null ? new File[]{exportsDir(game)} : root.listFiles(File::isDirectory);
        if (dirs != null) for (File d : dirs) {
            File[] zips = d.listFiles((dd, n) -> n.endsWith(".zip"));
            if (zips != null) out.addAll(List.of(zips));
        }
        out.sort((x, y) -> Long.compare(y.lastModified(), x.lastModified()));
        return out;
    }

    public List<String> importable() {
        File[] zips = importsDir().listFiles((d, n) -> n.endsWith(".zip"));
        List<String> out = new ArrayList<>();
        if (zips != null) for (File f : zips) out.add(f.getName());
        return out;
    }

    /**
     * Brings an arena package from {@code _imports/} in as a NEW arena profile of its game (never over an existing one).
     * The settings and blocks are put in the arena's folder; activating (/kmcarena use) and placing the blocks
     * (/kmcarena load) stay separate, explicit steps.
     *
     * @return an error message, or null
     */
    public String importPackage(String fileName, String wantedArena, Consumer<String> say) {
        return importOne(fileName, wantedArena, say).error();
    }

    /** What an import made: the error, or the game and the arena id it was added as. */
    public record ImportResult(String error, String game, String arena) {
        static ImportResult fail(String error) { return new ImportResult(error, null, null); }
    }

    /**
     * Drop-in install: every zip in {@code arenas/_imports/} is imported as a NEW arena (never over an existing one). When
     * the game has no arena on this server yet, it is also activated and its world and blocks are put in place, so moving
     * to another server is: copy the zip into _imports and start. A game that already has an arena keeps it; the import
     * waits as an extra profile for {@code /kmcarena use}. Installed zips move to {@code _imports/_done/}.
     *
     * @return how many zips were looked at
     */
    public int installImports(Consumer<String> say) {
        File[] zips = importsDir().listFiles((d, n) -> n.endsWith(".zip"));
        if (zips == null || zips.length == 0) return 0;
        java.util.Arrays.sort(zips);
        syncAll(SOURCE_GAME);                                              // so "does this game already have an arena" is current
        boolean auto = plugin.getConfig().getBoolean("arena-import.auto-activate", true);
        for (File f : zips) {
            String game;
            try { game = ArenaPackage.readManifest(f).game(); }
            catch (Exception ex) { say.accept("§c" + f.getName() + ": geen geldig arena-pakket (" + ex.getMessage() + ")"); continue; }
            boolean free = !hasAnyArena(game);                             // decided BEFORE the import adds a profile
            ImportResult r = importOne(f.getName(), null, say);
            if (r.error() != null) { say.accept("§c" + f.getName() + ": " + r.error()); continue; }
            markInstalled(f);
            if (auto && free) activateImported(r.game(), r.arena(), say);
            else say.accept("§7" + r.game() + " heeft al een arena: '" + r.arena() + "' staat klaar als extra arena (§e/kmcarena use "
                    + r.game() + " " + r.arena() + " confirm§7 en §e/kmcarena load " + r.game() + " " + r.arena() + "§7 om hem te gebruiken).");
        }
        return zips.length;
    }

    private void markInstalled(File zip) {
        File done = new File(importsDir(), "_done");
        try {
            java.nio.file.Files.createDirectories(done.toPath());
            File target = new File(done, zip.getName());
            if (target.exists()) target = new File(done, System.currentTimeMillis() + "-" + zip.getName());
            java.nio.file.Files.move(zip.toPath(), target.toPath());
        } catch (Exception ex) {
            plugin.getLogger().warning("[Arena] could not move " + zip.getName() + " to _imports/_done: " + ex.getMessage());
        }
    }

    /** Activates a freshly imported arena, creates its void world when that is one of ours, and places the blocks. */
    private void activateImported(String game, String arena, Consumer<String> say) {
        String err = use(game, arena, true);
        if (err != null) { say.accept("§c" + game + "/" + arena + ": " + err); return; }
        Entry e = registry.get(game, arena);
        String wn = arenaWorldName(e);
        World w = Bukkit.getWorld(wn);
        if (w == null && wn.matches("kmc_[a-z0-9_\\-]+")) {                      // only worlds of this system are ever made for an import
            try { w = worlds.ensureNamed(wn, game, arena); }
            catch (Throwable t) { say.accept("§cDe wereld '" + wn + "' kon niet worden gemaakt: " + t.getMessage()); }
        }
        say.accept("§a✔ " + game + "/" + arena + " geïnstalleerd en actief.");
        if (w == null) { say.accept("§eDe wereld '" + wn + "' bestaat hier niet: de blokken zijn niet geplaatst. Maak of kopieer die wereld en gebruik /kmcarena load " + game + " " + arena + "."); return; }
        if (registry.blocksFile(game, arena).isFile()) load(game, arena, true, say);      // also puts the scenery back
        else say.accept("§7Het pakket bevat geen blokken: alleen de instellingen zijn overgenomen.");
    }

    private ImportResult importOne(String fileName, String wantedArena, Consumer<String> say) {
        if (fileName == null || fileName.contains("/") || fileName.contains("\\") || fileName.contains("..") || !fileName.endsWith(".zip"))
            return ImportResult.fail("Gebruik de naam van een .zip in plugins/KMCCore/arenas/_imports/ (zonder pad).");
        File f = new File(importsDir(), fileName);
        if (!f.isFile()) return ImportResult.fail("Geen bestand '" + fileName + "' in plugins/KMCCore/arenas/_imports/.");
        ArenaPackage.Manifest m;
        try { m = ArenaPackage.readManifest(f); }
        catch (Exception ex) { return ImportResult.fail("Geen geldig arena-pakket: " + ex.getMessage()); }
        if (!bindings.containsKey(m.game())) return ImportResult.fail("De game '" + m.game() + "' uit het pakket is op deze server niet geladen.");
        String id = wantedArena != null ? ArenaNames.arenaId(wantedArena) : ArenaNames.arenaId(m.arena());
        if (id == null) return ImportResult.fail("Ongeldige arena-naam.");
        if (wantedArena == null) {
            String base = id;
            for (int i = 2; registry.get(m.game(), id) != null; i++) id = ArenaNames.arenaId(base + "-" + i);
        } else if (registry.get(m.game(), id) != null) return ImportResult.fail("Arena '" + id + "' bestaat al voor " + m.game() + "; kies een andere naam (er wordt nooit iets overschreven).");
        File dir = registry.arenaDir(m.game(), id);
        if (dir.exists() && dir.list() != null && dir.list().length > 0) return ImportResult.fail("De map van '" + id + "' bestaat al; er wordt niets overschreven.");
        long maxBytes = plugin.getConfig().getLong("arena-download.max-import-mb", 200L) * 1024 * 1024;
        List<String> names;
        try { names = ArenaPackage.extract(f, dir, maxBytes); }
        catch (Exception ex) { return ImportResult.fail("Importeren mislukt: " + ex.getMessage()); }
        Entry e = registry.ensure(m.game(), id, "imported");
        e.world = m.world() == null ? "" : m.world();
        if (m.bounds() != null) { e.bounds = m.bounds(); e.boundsManual = true; }
        e.hasConfig = registry.configFile(m.game(), id).isFile();
        e.hasBlocks = registry.blocksFile(m.game(), id).isFile();
        var raw = registry.readConfigSnapshot(m.game(), id);
        if (raw != null) {
            YamlConfiguration y = new YamlConfiguration();
            ArenaSpec.apply(raw, y);
            var tree = ArenaSpec.extract(y, new ArrayList<>(raw.keySet()));
            e.summary = new LinkedHashMap<>(ArenaSpec.summary(tree));
            e.hash = ArenaSpec.hash(tree);
        }
        registry.markDirty();
        say.accept("§aGeïmporteerd als " + m.game() + "/" + id + " (" + String.join(", ", names) + ").");
        if (names.stream().anyMatch(n -> n.startsWith("files/")))
            say.accept("§7Extra bestanden staan in arenas/" + m.game() + "/" + id + "/files/ — kopieer ze zelf naar plugins/KMCCore/ als je ze wilt gebruiken (er wordt niets automatisch overschreven).");
        say.accept("§7Volgende stappen: §e/kmcarena use " + m.game() + " " + id + " confirm §7(instellingen activeren) en §e/kmcarena load " + m.game() + " " + id + " §7(blokken plaatsen).");
        return new ImportResult(null, m.game(), id);
    }
}
