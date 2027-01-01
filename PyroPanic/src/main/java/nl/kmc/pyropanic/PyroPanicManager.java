package nl.kmc.pyropanic;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.game.api.arcade.*;
import nl.kmc.pyropanic.Director.*;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.boss.BarColor;
import org.bukkit.entity.Player;

import java.util.*;

/**
 * Pyro Panic: shells hit a roof that gets smaller every round; the colour of the shell tells which tiles are hit. The
 * waves come from {@link Director} and are checked by {@link Fairness}; this class shows them on the roof, decides at
 * the moment of impact who stands on a dangerous tile, and lets {@link Visuals} draw. Particles never decide anything.
 */
public final class PyroPanicManager extends ArcadeGameManager {

    private static final int HIGHEST_JUMP = 3;

    private final PyroPanicPlugin plugin;
    private PanicConfig cfg;
    private Director director;
    private Visuals visuals;
    private PanicShow show;
    private World world;
    private int cx, cz, floorY, fullHalf, half;
    private BlockData[] base;

    private Round round;
    private int waveNr;                       // index in the round; −1 = nothing yet
    private long waveStart, nextWaveAt, shrinkAt = -1;
    private Wave wave;
    private final Set<Impact> shown = new HashSet<>(), done = new HashSet<>();
    private final Set<UUID> alive = new LinkedHashSet<>();
    /** Who went out together, the first group first. */
    private final List<List<UUID>> out = new ArrayList<>();
    private final Map<UUID, Integer> survived = new HashMap<>();
    private long lastOut = -1;
    /** Set for /pyropanic wave: shows one wave on the empty roof. */
    private org.bukkit.scheduler.BukkitTask demo;

    public PyroPanicManager(PyroPanicPlugin plugin, GameRegistration reg, StatisticsService stats, ArenaConfig arena) {
        super(plugin, reg, stats, arena);
        this.plugin = plugin;
    }

    @Override protected String titleColored() { return "§6§lPYRO PANIC"; }
    @Override protected String introSubKey() { return "@pyropanic.intro-sub"; }
    @Override protected List<String> tutorialKeys() { return List.of("@pyropanic.tut.1", "@pyropanic.tut.2", "@pyropanic.tut.3", "@pyropanic.tut.4"); }
    @Override protected Combat combat() { return Combat.NONE; }
    @Override protected List<String> arenaProblems() { return plugin.problems(); }

    // ── The arena ─────────────────────────────────────────────────────────────

    /** Reads where the roof is; false when there is none. */
    private boolean locate() {
        var r = arena.region("roof");
        world = arena.world();
        if (r == null || world == null) return false;
        fullHalf = halfOf((int) Math.round(Math.min(r.sizeX(), r.sizeZ())));
        cx = (int) Math.floor(r.minX()) + (int) Math.round(r.sizeX()) / 2;
        cz = (int) Math.floor(r.minZ()) + (int) Math.round(r.sizeZ()) / 2;
        floorY = (int) Math.floor(r.minY()) - 1;
        return true;
    }

    /** Tiles on each side of the middle; an even size loses one row. */
    static int halfOf(int size) { return Math.min(15, (size - 1) / 2); }

    private void openShow() {
        if (show != null) show.clear();
        show = gamePlugin.getConfig().getBoolean("show", true) ? new PanicShow(plugin, world, cx, cz, floorY, fullHalf) : null;
    }
    private void closeShow() { if (show != null) show.clear(); show = null; }

    private void load() {
        cfg = new PanicConfig(gamePlugin.getConfig());
        for (String p : cfg.problems) plugin.getLogger().warning("config: " + p);
        cfg.looks.replaceAll((p, l) -> {                                          // you must be able to stand on it
            if (l.block().isSolid()) return l;
            plugin.getLogger().warning("config: patterns." + name(p) + ".block is geen vast blok");
            return new PanicConfig.Look(Material.RED_CONCRETE, l.color(), l.effect());
        });
        List<String> names = gamePlugin.getConfig().getStringList("roof.blocks");
        List<BlockData> b = new ArrayList<>();
        for (String n : names) { Material m = Material.matchMaterial(n); if (m != null && m.isSolid()) b.add(m.createBlockData()); }
        if (b.isEmpty()) b.add(Material.GRAY_CONCRETE.createBlockData());
        base = b.toArray(BlockData[]::new);
        if (visuals == null && Bukkit.getPluginManager().isPluginEnabled("PyroEngine")) visuals = new Visuals();
    }

    private Location tile(double x, double y, double z) { return new Location(world, cx + x + 0.5, floorY + 1 + y, cz + z + 0.5); }
    private void set(int index, BlockData d) { world.getBlockAt(cx + Roof.x(index), floorY, cz + Roof.z(index)).setBlockData(d, false); }
    private void set(BitSet tiles, BlockData d) { for (int i = tiles.nextSetBit(0); i >= 0; i = tiles.nextSetBit(i + 1)) set(i, d); }
    private void plain(BitSet tiles) { for (int i = tiles.nextSetBit(0); i >= 0; i = tiles.nextSetBit(i + 1)) set(i, base[Math.floorMod(Roof.x(i) + Roof.z(i), base.length)]); }

    private void wholeRoof() {
        for (int x = -fullHalf; x <= fullHalf; x++) for (int z = -fullHalf; z <= fullHalf; z++) for (int y = 1; y <= 3; y++) {
            var b = world.getBlockAt(cx + x, floorY + y, cz + z);
            if (!b.isEmpty()) b.setType(Material.AIR, false);
        }
        plain(Roof.all(fullHalf));
    }

    /** The launchers stand around the roof as it was at the start: the shells keep coming from the same places. */
    private Location launcher(int side) {
        double a = Math.PI / 2 * side, far = fullHalf + 6;
        Location l = tile(-Math.sin(a) * far, 1, Math.cos(a) * far);
        l.setYaw(side * 90f + 180f);
        return l;
    }

    @Override protected List<Location> spawnPoints() {
        if (!locate()) return List.of();
        List<Location> l = new ArrayList<>();
        int n = 32;
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * i / n, r = Math.max(1, fullHalf - 2) * (i % 2 == 0 ? 1 : 0.6);
            Location at = tile(Math.round(Math.cos(a) * r), 0, Math.round(Math.sin(a) * r));
            at.setYaw((float) Math.toDegrees(Math.atan2(Math.cos(a), -Math.sin(a))));
            l.add(at);
        }
        return l;
    }

    @Override protected Location flyoverCenter() { return locate() ? tile(0, 5, 0) : null; }

    @Override protected void prepareGame() {
        stopDemo();
        load();
        locate();
        half = fullHalf;
        director = new Director(cfg.settings, cfg.waves, new Random().nextLong());
        alive.clear();
        alive.addAll(players);
        returns.clear();
        out.clear();
        survived.clear();
        lastOut = -1;
        round = null;
        wave = null;
        shrinkAt = -1;
        wholeRoof();
        findStamps();
        openShow();
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) nl.kmc.game.api.GamePlayerUtil.safeTeleport(p, spawnLocationFor(id));
        }
    }

    @Override protected void beginPlay() {
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !isParticipant(id)) { returns.left(id, ticks, returnTicks(), false); eliminate(id, false); continue; }
            p.getInventory().clear();
            giveTeamHelmet(p);
            p.setGameMode(GameMode.ADVENTURE);
        }
        for (int s = 0; s < 4 && visuals != null; s++) visuals.fire("chrysanthemum", Map.of("colors", s % 2 == 0 ? "gold" : "cyan", "height", 22), launcher(s), 0);
        outlastBegin(alive.size());
        newRound(1);
        nextWaveAt = ticks + 40;
    }

    // ── Rounds and waves ──────────────────────────────────────────────────────

    private void newRound(int nr) {
        round = director.plan(nr, half, alive.size());
        waveNr = -1;
        wave = null;
        if (show != null) show.power(round.special() != Special.DARK);
        for (Player v : Bukkit.getOnlinePlayers()) {
            if (!isParticipant(v.getUniqueId())) continue;
            UUID id = v.getUniqueId();
            if (round.special() != null) v.showTitle(net.kyori.adventure.title.Title.title(
                    net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(tr(id, "pyropanic.special." + name(round.special()) + ".title")),
                    net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(tr(id, "pyropanic.special." + name(round.special()) + ".sub")),
                    net.kyori.adventure.title.Title.Times.times(java.time.Duration.ofMillis(100), java.time.Duration.ofMillis(1200), java.time.Duration.ofMillis(200))));
            else actionBar(v, tr(id, "pyropanic.round", nr));
        }
    }

    // ── The logos of the teams that play ──────────────────────────────────────

    private record Stamp(nl.kmc.kmccore.style.Logo logo, Material team) { }
    private final List<Stamp> stamps = new ArrayList<>();

    private void findStamps() {
        stamps.clear();
        List<boolean[]> masks = new ArrayList<>();
        try {
            var core = (nl.kmc.kmccore.KMCCore) Bukkit.getPluginManager().getPlugin("KMCCore");
            Set<String> seen = new HashSet<>();
            for (UUID id : players) {
                var t = core.getTeamManager().getTeamByPlayer(id);
                if (t == null || !seen.add(t.getId())) continue;
                var logo = core.getTeamLogos().of(t);
                masks.add(mask(logo));
                stamps.add(new Stamp(logo, nl.kmc.kmccore.fx.Boxes.concrete(t.getColor())));
            }
        } catch (Throwable e) { plugin.getLogger().warning("logo's: " + e); stamps.clear(); masks.clear(); }
        director.stamps(masks);
    }

    /** The cells that are drawn hit; when that is next to nothing it is the other way round: then the drawing is the safe place. */
    static boolean[] mask(nl.kmc.kmccore.style.Logo l) {
        boolean[] b = new boolean[Pattern.LOGO_WIDE * Pattern.LOGO_TALL];
        int n = 0;
        for (int i = 0; i < b.length; i++) if (b[i] = l.at(i % Pattern.LOGO_WIDE, i / Pattern.LOGO_WIDE) != null) n++;
        boolean turn = n < b.length * 0.27 || n > b.length * 0.65 && n < b.length;
        if (turn) for (int i = 0; i < b.length; i++) b[i] = !b[i];
        return n == b.length || n == 0 ? Pattern.K : b;
    }

    /** What a tile of this attack looks like. */
    private Material paint(Impact i, int tile) {
        Material m = cfg.looks.get(i.pattern()).block();
        int k = i.whole().stamp;
        if (k < 0 || k >= stamps.size()) return m;
        Material team = stamps.get(k).team();
        return team == base[0].getMaterial() || team == base[base.length - 1].getMaterial() ? m : team;
    }
    /** In the sky the logo has its own colours. */
    private Material drawn(Impact i, int tile) {
        int k = i.whole().stamp;
        if (k < 0 || k >= stamps.size()) return paint(i, tile);
        int c = Pattern.cell(Roof.x(tile), Roof.z(tile), half, i.whole().side);
        return stamps.get(k).logo().block(c % Pattern.LOGO_WIDE, c / Pattern.LOGO_WIDE, stamps.get(k).team());
    }

    private static String name(Enum<?> e) { return e.name().toLowerCase(Locale.ROOT); }

    @Override protected void playTick() {
        if (show != null) show.tick();
        for (UUID id : List.copyOf(alive)) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.getWorld().equals(world) && p.getLocation().getY() < floorY - 3) eliminate(id, true);
        }
        if (shrinkAt >= 0) shrink();
        else if (wave != null) { if (wave(ticks - waveStart)) { wave = null; nextWaveAt = ticks + cfg.settings.rest(); } }
        else if (ticks >= nextWaveAt) {
            if (++waveNr < round.waves().size()) { wave = round.waves().get(waveNr); waveStart = ticks; newWave(); wave(0); }
            else endRound();
        }
        long max = gamePlugin.getConfig().getInt("game.max-seconds", 210) * 20L;
        bar("§6§lPYRO PANIC §8| §f" + round.number() + " §8| §a" + alive.size(), Math.max(0, 1 - ticks / (double) max), BarColor.YELLOW);
        if (over() || ticks >= max) end();
    }

    private boolean over() {
        if (alive.isEmpty()) return true;
        if (players.size() == 1) return false;                                  // practising alone: until you are hit
        if (alive.size() == 1) return true;
        if (!gamePlugin.getConfig().getBoolean("game.end-when-one-team-left", true)) return false;
        Set<String> teams = new HashSet<>(), atStart = new HashSet<>();
        for (UUID id : alive) teams.add(teamId(id));
        for (UUID id : players) atStart.add(teamId(id));
        return teams.size() == 1 && atStart.size() > 1;
    }

    private void newWave() { shown.clear(); done.clear(); begun.clear(); brave.clear(); blown.clear(); }
    /** Attacks that were already announced; how often somebody was brave in this wave; attacks the wind has moved. */
    private final Set<Pattern.Shape> begun = new HashSet<>();
    private final Map<UUID, Integer> brave = new HashMap<>();
    private final Set<Impact> blown = new HashSet<>();

    /** One tick of a wave; true when it is over. The tiles of a later attack never cover those of an earlier one. */
    private boolean wave(long t) {
        boolean memory = round != null && round.special() == Special.MEMORY, change = false;
        for (Impact i : wave.impacts()) {
            if (t >= i.show() && shown.add(i)) { change = true; if (begun.add(i.whole())) announce(i); }
            if (i.shape().gust > 0 && t >= i.known() && blown.add(i)) change = true;
            int fizzle = i.show() + (int) ((i.hit() - i.show()) * 0.55);
            if (i.fake() && t >= fizzle && done.add(i)) { change = true; fizzle(i); }
            if (memory && t >= i.show() + (i.hit() - i.show()) * 0.6 || t >= i.hit() - 10) change = true;
        }
        BitSet hitNow = new BitSet();
        for (Impact i : wave.impacts()) if (!i.fake() && t >= i.hit() && done.add(i)) {
            hitNow.or(i.tiles());
            if (wave.type() == Type.MIDNIGHT && show != null) show.stroke(wave.impacts().indexOf(i) + 1);
            if (visuals != null && !i.pattern().runs()) visuals.hit(i, cfg.looks.get(i.pattern()), tile(i.shape().cx, 0, i.shape().cz));
            change = true;
        }
        if (!hitNow.isEmpty()) {
            Impact one = wave.impacts().stream().filter(i -> done.contains(i) && i.tiles().intersects(hitNow)).reduce((a, b) -> b).orElseThrow();
            if (show != null) show.tiles(hitNow, k -> paint(one, k), one.part() ? 6 : 26);
            strike(hitNow, one.part());
        }
        if (change) paint(t, memory);
        return t >= wave.length() && done.size() == wave.impacts().size();
    }

    private void paint(long t, boolean memory) {
        Map<Integer, Material> want = new HashMap<>();
        List<Impact> order = new ArrayList<>(wave.impacts());
        order.sort(Comparator.comparingInt(Impact::hit).reversed());             // the first to hit is painted last: on top
        for (Impact i : order) {
            if (!shown.contains(i) || done.contains(i) || memory && t >= i.show() + (i.hit() - i.show()) * 0.6) continue;
            Material m = i.hit() - t <= 10 && (i.hit() - t) / 2 % 2 == 0 ? Material.MAGMA_BLOCK : cfg.looks.get(i.pattern()).block();
            boolean magma = m == Material.MAGMA_BLOCK;
            BitSet now = i.shape().before != null && !blown.contains(i) ? i.shape().before : i.tiles();
            for (int k = now.nextSetBit(0); k >= 0; k = now.nextSetBit(k + 1)) want.put(k, magma ? m : paint(i, k));
        }
        BitSet roof = Roof.all(half);
        for (int k = roof.nextSetBit(0); k >= 0; k = roof.nextSetBit(k + 1)) {
            Material m = want.get(k);
            BlockData d = m == null ? base[Math.floorMod(Roof.x(k) + Roof.z(k), base.length)] : m.createBlockData();
            var b = world.getBlockAt(cx + Roof.x(k), floorY, cz + Roof.z(k));
            if (b.getType() != d.getMaterial()) b.setBlockData(d, false);
        }
    }

    private void announce(Impact i) {
        PanicConfig.Look look = cfg.looks.get(i.pattern());
        if (show != null) {
            int until = i.fake() ? (int) ((i.hit() - i.show()) * 0.55) : i.hit() - i.show();
            boolean runs = i.part(), memory = round != null && round.special() == Special.MEMORY;
            BitSet all = i.shape().before != null ? i.shape().before : i.whole().tiles;
            show.picture(all, k -> drawn(i, k), until, memory ? (int) ((i.hit() - i.show()) * 0.6) : Integer.MAX_VALUE, !runs && !i.fake(), i.shape().blown, i.shape().gust);
            if (i.shape().blown != null) show.gust(i.shape().blown, Math.max(0, i.shape().gust - 10) / 2 * 2);
            if (runs) {
                int last = wave.impacts().stream().filter(k -> k.whole() == i.whole()).mapToInt(Impact::hit).max().orElse(i.hit());
                show.runner(i.pattern(), i.whole(), cfg.looks.get(i.pattern()).block(), until, Math.max(STEP, last - i.hit()));
            }
        }
        if (visuals != null && !i.pattern().runs()) visuals.attack(i, look, launcher(i.shape().side), tile(i.shape().cx, 0, i.shape().cz), i.fake() ? (int) ((i.hit() - i.show()) * 0.55) : i.hit() - i.show());
        world.playSound(tile(0, 1, 0), Sound.BLOCK_NOTE_BLOCK_BIT, 1.5f, 0.6f + 0.2f * i.pattern().ordinal());
        StringBuilder names = new StringBuilder();
        Set<Pattern> seen = EnumSet.noneOf(Pattern.class);
        for (Player v : Bukkit.getOnlinePlayers()) {
            if (!isParticipant(v.getUniqueId())) continue;
            names.setLength(0);
            seen.clear();
            for (Impact k : wave.impacts()) if (k.show() == i.show() && seen.add(k.pattern())) names.append(names.isEmpty() ? "" : " §8+ ").append(tr(v.getUniqueId(), "pyropanic.pattern." + name(k.pattern())));
            if (i.shape().blown != null) names.append(" §8+ ").append(tr(v.getUniqueId(), "pyropanic.wind"));
            actionBar(v, names.toString());
        }
    }

    private void fizzle(Impact i) {
        world.playSound(tile(i.shape().cx, 1, i.shape().cz), Sound.BLOCK_FIRE_EXTINGUISH, 1.2f, 1.2f);
        world.spawnParticle(Particle.LARGE_SMOKE, tile(i.shape().cx, 3, i.shape().cz), 30, 1.5, 0.5, 1.5, 0.02);
        for (Player v : Bukkit.getOnlinePlayers()) if (isParticipant(v.getUniqueId())) actionBar(v, tr(v.getUniqueId(), "pyropanic.fake", tr(v.getUniqueId(), "pyropanic.pattern." + name(i.pattern()))));
    }

    /** The impact: whoever stands above a tile of the pattern is out. Jumping does not help. */
    private void strike(BitSet tiles, boolean part) {
        world.playSound(tile(0, 1, 0), part ? Sound.ENTITY_FIREWORK_ROCKET_LARGE_BLAST : Sound.ENTITY_GENERIC_EXPLODE, 1.4f, part ? 0.9f : 1.1f);
        int n = tiles.cardinality(), every = Math.max(1, n / 60), k = 0;
        for (int i = tiles.nextSetBit(0); i >= 0; i = tiles.nextSetBit(i + 1)) if (k++ % every == 0) world.spawnParticle(Particle.LAVA, tile(Roof.x(i), 0.2, Roof.z(i)), 2, 0.3, 0.1, 0.3, 0);
        for (UUID id : List.copyOf(alive)) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !p.getWorld().equals(world) || isProtected(id)) continue;
            Location l = p.getLocation();
            int x = l.getBlockX() - cx, z = l.getBlockZ() - cz;
            if (Math.abs(x) <= fullHalf && Math.abs(z) <= fullHalf && l.getY() <= floorY + 1 + HIGHEST_JUMP && tiles.get(Roof.index(x, z))) eliminate(id, true);
            else if (dangerAround(tiles, x, z) >= 3 && brave.merge(id, 1, Integer::sum) <= (part ? 1 : 4)) pay(id, "brave");       // an attack in pieces is still one attack
        }
        outlast("outlast", alive);
    }

    private int dangerAround(BitSet tiles, int x, int z) {
        int n = 0;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            if (Math.abs(x + dx) <= fullHalf && Math.abs(z + dz) <= fullHalf && tiles.get(Roof.index(x + dx, z + dz))) n++;
        return n;
    }

    private void endRound() {
        var c = gamePlugin.getConfig();
        boolean gold = round.special() == Special.GOLD;
        if (show != null) show.cheer(round.special() == Special.MIDNIGHT ? 100 : 40);
        if (round.special() == Special.MIDNIGHT) {
            if (visuals != null) for (int s = 0; s < 4; s++) visuals.fire("chrysanthemum", Map.of("colors", s % 2 == 0 ? "gold" : "red", "height", 24), launcher(s), 0);
            for (Player v : Bukkit.getOnlinePlayers()) if (isParticipant(v.getUniqueId())) v.sendTitle(tr(v.getUniqueId(), "pyropanic.newyear.title"), tr(v.getUniqueId(), "pyropanic.newyear.sub"), 4, 40, 12);
        }
        for (UUID id : alive) {
            survived.merge(id, 1, Integer::sum);
            act("round:" + round.number() + ":" + id, id, "round");
            if (gold) act("gold:" + round.number() + ":" + id, id, "gold");
            if (round.special() == Special.MEMORY) act("memory:" + round.number() + ":" + id, id, "memory");
            if (round.waves().stream().anyMatch(w -> w.impacts().stream().filter(i -> !i.fake()).map(Impact::whole).distinct().count() >= 2)) act("double:" + round.number() + ":" + id, id, "double");
            Player p = Bukkit.getPlayer(id);
            if (p != null) { actionBar(p, tr(id, gold ? "pyropanic.survived-gold" : "pyropanic.survived", round.number())); p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.4f); }
        }
        if (smaller() < half) shrinkAt = ticks + Math.max(20, c.getInt("roof.shrink-warning", 50));
        else { newRound(round.number() + 1); nextWaveAt = ticks + cfg.settings.rest(); }
    }

    private int smaller() { return Math.max(Math.min(half, halfOf(Math.max(3, gamePlugin.getConfig().getInt("roof.min-size", 5)))), half - Math.max(0, gamePlugin.getConfig().getInt("roof.rings-per-round", 1))); }

    private void shrink() {
        BitSet ring = Roof.between(half, smaller());
        if (ticks < shrinkAt) {
            Material m = Material.matchMaterial(gamePlugin.getConfig().getString("roof.shrink-block", "BLACK_STAINED_GLASS"));
            if ((shrinkAt - ticks) / 6 % 2 == 0) set(ring, (m == null || !m.isSolid() ? Material.BLACK_STAINED_GLASS : m).createBlockData()); else plain(ring);
            if ((shrinkAt - ticks) % 20 < STEP) {
                if (show != null && shrinkAt - ticks >= 20) show.count((int) ((shrinkAt - ticks) / 20));
                world.playSound(tile(0, 1, 0), Sound.BLOCK_NOTE_BLOCK_HAT, 1.5f, 0.8f);
                for (UUID id : alive) { Player p = Bukkit.getPlayer(id); if (p != null) actionBar(p, tr(id, "pyropanic.shrink")); }
            }
            return;
        }
        for (int i = ring.nextSetBit(0); i >= 0; i = ring.nextSetBit(i + 1)) if (i % 5 == 0) world.spawnParticle(Particle.BLOCK, tile(Roof.x(i), -0.5, Roof.z(i)), 6, 0.3, 0.3, 0.3, base[0]);
        set(ring, Material.AIR.createBlockData());
        if (show != null) show.tiles(ring, k -> base[Math.floorMod(Roof.x(k) + Roof.z(k), base.length)].getMaterial(), 40);
        world.playSound(tile(0, 1, 0), Sound.BLOCK_DECORATED_POT_SHATTER, 1.5f, 0.6f);
        half = smaller();
        shrinkAt = -1;
        newRound(round.number() + 1);
        nextWaveAt = ticks + cfg.settings.rest();
    }

    // ── Players ───────────────────────────────────────────────────────────────

    /** Everybody who goes out on the same tick shares the place. */
    private void eliminate(UUID id, boolean tell) {
        if (!alive.remove(id)) return;
        if (lastOut != ticks || out.isEmpty()) out.add(new ArrayList<>());
        lastOut = ticks;
        out.get(out.size() - 1).add(id);
        Player p = gone.contains(id) ? null : Bukkit.getPlayer(id);
        if (tell) for (Player v : Bukkit.getOnlinePlayers()) if (isParticipant(v.getUniqueId())) v.sendMessage(tr(v.getUniqueId(), "pyropanic.out", nameOf(id), alive.size()));
        if (p == null) return;
        world.spawnParticle(Particle.EXPLOSION, p.getLocation().add(0, 1, 0), 2);
        if (p.getLocation().getY() < floorY) p.teleport(tile(0, 6, 0));
        nl.kmc.core.Ghosts.apply(p);
        try { api.games().announceElimination(id, null, registration.getId()); } catch (Throwable ignored) { }
    }

    /** Who may come back after a lost connection. */
    private final nl.kmc.game.api.arcade.ReturnWindow returns = new nl.kmc.game.api.arcade.ReturnWindow();
    private long returnTicks() { return gamePlugin.getConfig().getInt("game.rejoin-seconds", 30) * 20L; }

    @Override protected void onPlayerLeft(UUID id) {
        Player p = Bukkit.getPlayer(id);
        if (alive.contains(id)) returns.left(id, ticks, returnTicks(), p == null || doomed(p.getLocation()));
        eliminate(id, true);
    }

    /** Beside the roof, falling, or on a tile that is about to be hit. */
    private boolean doomed(Location l) {
        int x = l.getBlockX() - cx, z = l.getBlockZ() - cz;
        if (Math.abs(x) > half || Math.abs(z) > half || l.getY() < floorY + 0.9) return true;
        if (wave != null) for (Impact i : wave.impacts())
            if (!i.fake() && shown.contains(i) && !done.contains(i) && i.tiles().get(Roof.index(x, z))) return true;
        return false;
    }

    @Override protected Location respawnLocation(Player p) { return tile(0, 0, 0); }

    /** Back in time after a lost connection: in the middle of the roof, safe for a moment. */
    @Override protected boolean onPlayerReturn(Player p) {
        UUID id = p.getUniqueId();
        if (!returns.back(id, ticks)) return false;
        out.forEach(g -> g.remove(id));
        out.removeIf(List::isEmpty);
        alive.add(id);
        respawnNow(p);
        giveTeamHelmet(p);
        return true;
    }

    @Override protected Result finishGame() {
        List<List<UUID>> groups = new ArrayList<>();
        if (!alive.isEmpty()) groups.add(new ArrayList<>(alive));
        for (int i = out.size() - 1; i >= 0; i--) groups.add(out.get(i));
        List<UUID> order = new ArrayList<>();
        Map<UUID, Integer> places = new LinkedHashMap<>();
        for (List<UUID> g : groups) {
            int place = order.size() + 1;
            for (UUID id : g) {
                places.put(id, place);
                if (alive.contains(id)) act("survive:" + id, id, "survivor");
            }
            order.addAll(g);
        }
        for (Player v : Bukkit.getOnlinePlayers()) {
            UUID vid = v.getUniqueId();
            v.sendMessage(tr(vid, "pyropanic.results"));
            for (UUID id : order.subList(0, Math.min(8, order.size()))) v.sendMessage(tr(vid, "pyropanic.result", places.get(id), nameOf(id), survived.getOrDefault(id, 0)));
        }
        if (visuals != null && !order.isEmpty()) for (int s = 0; s < 4; s++) visuals.fire("salvo", Map.of("shots", 5, "over", 50, "final-shots", s == 0 ? 3 : 0, "height", 24), launcher(s), 0);
        UUID best = order.isEmpty() ? null : order.get(0);
        return new Result(best == null ? "-" : nameOf(best), best, best == null ? null : nameOf(best), order);
    }

    @Override protected void cleanupGame() {
        if (visuals != null && !getClosingShow()) visuals.stop();
        closeShow();
        if (world != null && base != null) wholeRoof();
        wave = null;
        round = null;
    }

    /** The closing salvo may play on when the game ended normally; on a forced stop everything goes out. */
    private boolean getClosingShow() { return plugin.isEnabled() && over(); }

    void shutDown() {
        stopDemo();
        closeShow();
        if (visuals != null) visuals.stop();
    }

    @Override protected List<String> sidebar(Player viewer) {
        UUID id = viewer.getUniqueId();
        List<String> l = new ArrayList<>();
        l.add(tr(id, "pyropanic.sb.round", round == null ? 1 : round.number()));
        l.add(tr(id, "pyropanic.sb.alive", alive.size(), players.size()));
        l.add(tr(id, "pyropanic.sb.roof", 2 * half + 1));
        l.add(tr(id, "pyropanic.sb.survived", survived.getOrDefault(id, 0)));
        l.add("");
        for (Pattern p : List.of(Pattern.RING, Pattern.FAN, Pattern.RAIN)) l.add(tr(id, "pyropanic.pattern." + name(p)));
        return l;
    }

    // ── Trying out ────────────────────────────────────────────────────────────

    /** What a whole game would be, without playing it. */
    List<Round> preview(int rounds, int people, long seed) {
        load();
        if (!locate() || !cfg.problems.isEmpty() && cfg.waves.isEmpty()) return List.of();
        Director d = new Director(cfg.settings, cfg.waves, seed);
        half = fullHalf;
        List<Round> l = new ArrayList<>();
        for (int i = 1; i <= rounds; i++) { l.add(d.plan(i, half, people)); half = smaller(); }
        half = fullHalf;
        return l;
    }

    boolean fair(Round r, int people) { return r.waves().stream().allMatch(w -> Fairness.fair(w.impacts(), r.half(), people, cfg.settings.fairness())); }
    List<String> waveNames() { return new PanicConfig(gamePlugin.getConfig()).waves.stream().map(Template::name).toList(); }

    /** Fires one wave at the roof while no game is running. @return what went wrong, or null */
    String demo(String waveName, int nr) {
        if (isRunning()) return "Er loopt een game.";
        load();
        if (!locate()) return "Er is geen dak.";
        Template t = cfg.waves.stream().filter(w -> w.name().equals(waveName)).findFirst().orElse(null);
        if (t == null) return "Golf '" + waveName + "' bestaat niet.";
        stopDemo();
        half = fullHalf;
        for (int i = 1; i < nr; i++) half = smaller();
        Director d = new Director(cfg.settings, cfg.waves, System.nanoTime());
        Wave w = t.type() == Type.MIDNIGHT ? d.midnight(half, 16, Math.max(cfg.settings.minWarning(), (int) (d.warning(nr, null) * 0.8))) : d.make(t, half, 16, d.warning(nr, null));
        if (w == null) { half = fullHalf; return "Deze golf past niet eerlijk op een dak van " + (2 * smallerFor(nr) + 1) + "."; }
        wholeRoof();
        set(Roof.between(fullHalf, half), Material.AIR.createBlockData());
        wave = w;
        round = null;
        stamps.clear();
        newWave();
        alive.clear();
        openShow();
        long[] now = {0};
        demo = Bukkit.getScheduler().runTaskTimer(plugin, () -> { if (show != null) show.tick(); if (wave != null && wave(now[0])) { wave = null; now[0] = -50; } now[0] += STEP; if (wave == null && now[0] >= 0) stopDemo(); }, 1, STEP);
        return null;
    }

    private int smallerFor(int nr) { int h = half; half = fullHalf; for (int i = 1; i < nr; i++) half = smaller(); int r = half; half = h; return r; }

    void stopDemo() {
        if (demo == null) return;
        demo.cancel();
        demo = null;
        wave = null;
        closeShow();
        half = fullHalf;
        wholeRoof();
    }
}
