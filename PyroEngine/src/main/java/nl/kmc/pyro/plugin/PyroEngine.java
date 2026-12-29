package nl.kmc.pyro.plugin;

import nl.kmc.core.Fireworks;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.pyro.effects.Make;
import nl.kmc.pyro.engine.*;
import nl.kmc.pyro.engine.Effect;
import nl.kmc.pyro.show.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.util.*;
import java.util.function.Consumer;

/**
 * The fireworks of KMC. Other plugins use {@link #get()}: {@link #fire} for a single effect, {@link #play} for a show.
 * It only draws; nothing here ever decides who wins or loses.
 */
public final class PyroEngine extends JavaPlugin {

    /** Something that is playing, with what it costs. */
    public static final class Run {
        public final Performance show;
        public final World world;
        final double x, y, z;
        final String music;
        final int musicAt;
        final Consumer<Run> whenDone;
        final List<String> problems = new ArrayList<>();
        long drawn, nanos, worst, dropped;
        int ticks, peak, maxStars, viewers;
        boolean cutShort;                                                // stopped before it was finished

        Run(Performance show, World world, double x, double y, double z, String music, int musicAt, Consumer<Run> whenDone) {
            this.show = show; this.world = world; this.x = x; this.y = y; this.z = z; this.music = music; this.musicAt = musicAt; this.whenDone = whenDone;
        }

        public double averageMs() { return ticks == 0 ? 0 : nanos / 1e6 / ticks; }
        public double worstMs() { return worst / 1e6; }
        public List<String> problems() { return problems; }
    }

    private static PyroEngine instance;

    private final EffectLibrary library = Make.library();
    private final List<Run> runs = new ArrayList<>(), added = new ArrayList<>();
    private BukkitCanvas canvas;
    private Budget budget;
    private BukkitTask task;
    private boolean ticking;
    private ShowFiles shows;
    private Results results;
    private TestArena arena;
    private final ShowEditor editor = new ShowEditor(this);
    private int warned;
    /** The palette that stands for the teams that play: a ceremony show is coloured in with it when it starts. */
    private static final String TEAMS = "teams", TEAM_COLORS = "red,orange,yellow,green,cyan,blue,purple,pink";
    private final Map<String, String> palettes = new LinkedHashMap<>();

    /** Null when the plugin is not there or is switched off. */
    public static PyroEngine get() { return instance; }

    @Override public void onEnable() {
        saveDefaultConfig();
        for (String s : List.of("voorbeeld", "kmc-opening", "kmc-teams", "kmc-games", "kmc-kaart", "kmc-start", "kmc-winnaar", "kmc-slot", "kmc-derde", "kmc-tweede", "kmc-mvp", "kmc-finale"))
            if (!new File(getDataFolder(), "shows/" + s + ".yml").exists()) saveResource("shows/" + s + ".yml", false);
        for (String p : load()) getLogger().warning(p);
        shows = new ShowFiles(this);
        results = new Results(this);
        arena = new TestArena(this);
        PyroCommand cmd = new PyroCommand(this);
        Objects.requireNonNull(getCommand("pyro")).setExecutor(cmd);
        getCommand("pyro").setTabCompleter(cmd);
        instance = this;
        Fireworks.use(new Fireworks.Engine() {
            @Override public List<String> shows() { return shows.names(); }
            @Override public Runnable show(String name, Location middle, String colors) {
                palettes.put(TEAMS, colors.isBlank() ? getConfig().getString("palettes.teams", TEAM_COLORS) : colors);
                Palette.setCustom(palettes);
                Run r = play(name, middle, null);
                return r == null ? null : () -> stop(r);
            }
            @Override public void shell(String effect, Location from, double height, double size, String colors) {
                fire(effect, Map.of("height", height, "size", size, "colors", colors), from, 0);
            }
        });
        getLogger().info(library.all().size() + " effecten geladen, profiel " + getConfig().getString("profile"));
    }

    @Override public void onDisable() {
        Fireworks.use(null);
        stopAll();
        if (results != null) results.save();
        instance = null;
    }

    /** Reads the settings; returns what is wrong with them. */
    List<String> load() {
        reloadConfig();
        List<String> problems = new ArrayList<>();
        palettes.clear();
        palettes.put(TEAMS, TEAM_COLORS);
        var p = getConfig().getConfigurationSection("palettes");
        if (p != null) for (String k : p.getKeys(false)) palettes.put(k, String.valueOf(p.get(k)));
        problems.addAll(Palette.setCustom(palettes));
        canvas = new BukkitCanvas(getConfig(), problems::add);
        for (String key : canvas.soundKeys()) if (!soundExists(key)) problems.add("geluid '" + key + "' bestaat niet");
        String profile = getConfig().getString("profile", "balanced");
        if (!getConfig().isConfigurationSection("profiles." + profile)) { problems.add("profiel '" + profile + "' bestaat niet; balanced gebruikt"); profile = "balanced"; }
        String at = "profiles." + profile + ".";
        budget = new Budget(Math.max(20, getConfig().getInt(at + "per-tick", 420)), Math.max(0.1, Math.min(2, getConfig().getDouble(at + "quality", 1))), Math.max(50, getConfig().getInt(at + "max-stars", 2500)));
        return problems;
    }

    public EffectLibrary library() { return library; }
    ShowFiles shows() { return shows; }
    Results results() { return results; }
    TestArena arena() { return arena; }
    ShowEditor editor() { return editor; }
    List<Run> runs() { return List.copyOf(runs); }
    KMCCore core() { return (KMCCore) Bukkit.getPluginManager().getPlugin("KMCCore"); }

    boolean setProfile(String name) {
        if (!getConfig().isConfigurationSection("profiles." + name)) return false;
        getConfig().set("profile", name);
        saveConfig();
        stopAll();
        load();
        return true;
    }

    /** Is there such a sound: in Minecraft itself, or as a file in the resource pack folder of KMCCore? */
    boolean soundExists(String key) {
        NamespacedKey k = NamespacedKey.fromString(key.toLowerCase(Locale.ROOT));
        if (k == null) return false;
        if (k.getNamespace().equals("minecraft")) return Registry.SOUNDS.get(k) != null;
        String name = k.getKey().startsWith("music.") ? k.getKey().substring(6) : k.getKey();
        return core() != null && new File(core().getMusicManager().packDir(), "sounds/" + name.replace('.', '/') + ".ogg").isFile()
                || core() != null && new File(core().getMusicManager().packDir(), "sounds/" + name + ".ogg").isFile();
    }

    // ── Playing ───────────────────────────────────────────────────────────────

    /** Fires one effect. The direction of {@code from} is where the audience is. Wrong settings are replaced by the defaults and logged. */
    public Run fire(String effect, Map<String, ?> settings, Location from, double lean) {
        Effect e = library.get(effect);
        if (e == null) { getLogger().warning("effect '" + effect + "' bestaat niet"); return null; }
        List<String> problems = new ArrayList<>();
        Params p = e.info().read(settings, library, problems);
        for (String s : problems) if (warned++ < 50) getLogger().warning(effect + ": " + s);
        return play(effect, List.of(new Shot(0, new Show.Launcher("los", 0, 0, 0, 0, 0), e, p, lean, effect)), from, 0, "", 0, null);
    }

    /** Checks and plays a show of the shows folder; null when it does not exist or has nothing to play. */
    public Run play(String showName, Location middle, Consumer<Run> whenDone) {
        Show s = shows.load(showName, new ArrayList<>());
        if (s == null) return null;
        ShowCompiler.Result r = compile(s, List.of());
        for (String e : r.errors()) getLogger().warning("show " + showName + ": " + e);
        return r.shots().isEmpty() ? null : play(showName, r.shots(), middle, 0, r.music(), r.musicAt(), whenDone);
    }

    public ShowCompiler.Result compile(Show s, List<String> readProblems) { return new ShowCompiler(library, this::soundExists).compile(s, readProblems); }

    Run play(String name, List<Shot> shots, Location middle, int from, String music, int musicAt, Consumer<Run> whenDone) {
        List<String> problems = new ArrayList<>();
        Performance show = new Performance(name, shots, library, budget, System.nanoTime(), middle.getX(), middle.getY(), middle.getZ(), middle.getYaw(), line -> {
            if (problems.size() < 40 && !problems.contains(line)) { problems.add(line); getLogger().warning(line); }
        }).from(from);
        Run run = new Run(show, middle.getWorld(), middle.getX(), middle.getY(), middle.getZ(), from > 0 ? "" : music, musicAt, r -> { r.problems.addAll(problems); if (whenDone != null) whenDone.accept(r); });
        (ticking ? added : runs).add(run);
        if (task == null) task = Bukkit.getScheduler().runTaskTimer(this, this::tick, 1, 1);
        return run;
    }

    private void tick() {
        ticking = true;
        try {
            canvas.nextTick();
            budget.nextTick();
            for (Run r : runs) step(r);
        } finally { ticking = false; }
        List<Run> done = runs.stream().filter(r -> r.show.done()).toList();
        runs.removeAll(done);
        runs.addAll(added);
        added.clear();
        for (Run r : done) end(r);
        if (runs.isEmpty() && task != null) { task.cancel(); task = null; }
    }

    private void step(Run r) {
        if (r.show.done()) return;
        if (Bukkit.getWorld(r.world.getUID()) == null) { r.show.stop(); return; }
        canvas.aim(r.world, r.x, r.y, r.z);
        r.viewers = Math.max(r.viewers, canvas.viewers());
        int share = getConfig().getInt("max-packets-per-tick", 12000) / Math.max(1, canvas.viewers());
        boolean slow = Bukkit.getAverageTickTime() > getConfig().getDouble("slow-server-ms", 42);
        budget.limit(slow ? share / 2 : share, slow ? 0.5 : 1);
        if (!r.music.isEmpty() && r.show.tick() == r.musicAt)
            for (Player p : r.world.getPlayers()) p.playSound(p, r.music, SoundCategory.MUSIC, 1, 1);
        long before = canvas.drawn, dropped = budget.dropped(), t = System.nanoTime();
        r.show.tick(canvas);
        long took = System.nanoTime() - t;
        r.nanos += took;
        r.worst = Math.max(r.worst, took);
        r.ticks++;
        r.drawn += canvas.drawn - before;
        r.peak = Math.max(r.peak, (int) (canvas.drawn - before));
        r.dropped += budget.dropped() - dropped;
        r.maxStars = Math.max(r.maxStars, r.show.sky.stars());
    }

    private void end(Run r) {
        if (!r.music.isEmpty()) for (Player p : r.world.getPlayers()) p.stopSound(r.music, SoundCategory.MUSIC);
        try { r.whenDone.accept(r); } catch (RuntimeException e) { getLogger().warning("afsluiten van " + r.show.name + ": " + e); }
    }

    /** Only the sound, for whoever is near. */
    void playCue(Canvas.Cue c, Location at, double pitch) {
        canvas.nextTick();
        canvas.aim(at.getWorld(), at.getX(), at.getY(), at.getZ());
        canvas.sound(c, at.getX(), at.getY(), at.getZ(), 1, pitch);
    }

    public void stop(Run r) { if (r != null) cutShort(r); }

    private static void cutShort(Run r) { r.cutShort |= !r.show.done(); r.show.stop(); }

    /** Stops everything at once. There are no entities, blocks or other tasks to clean up. */
    public void stopAll() {
        List<Run> all = new ArrayList<>(runs);
        all.addAll(added);
        for (Run r : all) cutShort(r);
        if (ticking) return;                      // the running tick finishes them
        runs.clear();
        added.clear();
        if (task != null) { task.cancel(); task = null; }
        for (Run r : all) end(r);
    }
}
