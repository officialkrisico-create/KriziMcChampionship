package nl.kmc.floorfall;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.core.domain.PointAward;
import nl.kmc.floorfall.FallLogic.Group;
import nl.kmc.game.api.GamePlayerUtil;
import nl.kmc.game.api.arcade.ArcadeGameManager;
import nl.kmc.game.api.arcade.ArenaConfig;
import nl.kmc.game.api.arcade.RaceLogic;
import nl.kmc.game.api.arcade.RaceLogic.Progress;
import nl.kmc.game.api.arcade.RaceLogic.Reach;
import nl.kmc.game.api.arcade.TemporaryBlocks;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.boss.BarColor;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.*;

/**
 * Floor Is Falling: a tall arena whose floors collapse section by section, from the top down. Two modes share the
 * same arena and collapse engine:
 *
 * <ul>
 *   <li><b>DESCENT</b> (default): race down to the finish; mandatory checkpoints in order; the fastest final time
 *       (penalties for falls included) wins. A fall into the void sends you back to your last checkpoint (or out,
 *       with {@code game.fall-mode: ELIMINATE}).</li>
 *   <li><b>SURVIVORS</b>: a fall into the void is the end of your round; the last player down wins.</li>
 * </ul>
 *
 * Collapse timing runs on the game clock, which stands still while the tournament is paused. Every changed block is
 * recorded in {@link TemporaryBlocks} and put back when the game ends, whatever way it ends.
 */
public final class FloorFallingManager extends ArcadeGameManager {

    enum Mode { DESCENT, SURVIVORS }

    /** One collapsible section at run time: the solid blocks it holds and what they look like while warning. */
    private static final class Sec {
        final FloorCourse.Section def;
        final List<Block> blocks = new ArrayList<>();
        Sec(FloorCourse.Section def) { this.def = def; }
    }

    private final FloorIsFallingPlugin plugin;
    private FloorCourse course;
    private Mode mode = Mode.DESCENT;
    private boolean eliminateOnFall;
    private final Map<UUID, Progress> progress = new LinkedHashMap<>();
    private final Map<UUID, Integer> deepest = new HashMap<>();
    private final Map<UUID, Integer> levelPaid = new HashMap<>();
    private final Set<UUID> alive = new LinkedHashSet<>();
    private final List<UUID> eliminationOrder = new ArrayList<>();
    private final Map<String, Sec> secs = new LinkedHashMap<>();
    private final Set<Integer> tokensTaken = new HashSet<>();
    private final Map<UUID, Set<Integer>> tokenOf = new HashMap<>();
    private final Map<UUID, Long> hintAt = new HashMap<>();
    private final TemporaryBlocks blocks = new TemporaryBlocks();
    /** Every block of every collapsible section: only these can vanish under somebody's feet (TNT Run style). */
    private final Set<Block> sectionBlocks = new HashSet<>();
    /** Blocks somebody stood on: when (in game ticks) each of them disappears. */
    private final Map<Block, Long> vanishAt = new LinkedHashMap<>();
    private List<Group> groups = List.of();
    private long[] collapseAt = new long[0];
    private int step;
    private int warnedStep = -1;
    private int warnSecondHalf = -1;
    private long warnTicks;
    private long durationTicks;
    private List<Progress> ranking = List.of();

    public FloorFallingManager(FloorIsFallingPlugin plugin, GameRegistration reg, StatisticsService stats, ArenaConfig arena) {
        super(plugin, reg, stats, arena);
        this.plugin = plugin;
    }

    // ── Hooks ─────────────────────────────────────────────────────────────────

    @Override protected String titleColored() { return "§c§lFLOOR IS FALLING"; }
    @Override protected String introSubKey() { return "@floor.intro-sub"; }
    @Override protected List<String> tutorialKeys() {
        return List.of("@floor.tut.1", "@floor.tut.2", "@floor.tut.3", "@floor.tut.4", "@floor.tut.5", "@floor.tut.6", "@floor.tut.7");
    }
    @Override protected Combat combat() { return Combat.NONE; }

    @Override protected List<String> arenaProblems() { return FloorCourse.load(arena, gamePlugin.getConfig()).problems; }

    @Override protected List<Location> spawnPoints() { return arena.locs("spawns"); }

    @Override
    protected Location flyoverCenter() {
        World w = arena.world();
        var b = arena.region("bounds");
        if (w == null) return null;
        if (b != null) return new Location(w, b.centerX(), b.maxY() + 6, b.centerZ());
        var s = arena.locs("spawns");
        return s.isEmpty() ? null : s.get(0).clone().add(0, 6, 0);
    }

    @Override
    protected void prepareGame() {
        var cfg = gamePlugin.getConfig();
        course = FloorCourse.load(arena, cfg);
        mode = "SURVIVORS".equalsIgnoreCase(cfg.getString("game.mode", "DESCENT")) ? Mode.SURVIVORS : Mode.DESCENT;
        eliminateOnFall = mode == Mode.SURVIVORS || "ELIMINATE".equalsIgnoreCase(cfg.getString("game.fall-mode", "RESPAWN"));
        progress.clear(); deepest.clear(); levelPaid.clear(); alive.clear(); eliminationOrder.clear();
        tokensTaken.clear(); tokenOf.clear(); hintAt.clear(); secs.clear();
        sectionBlocks.clear(); vanishAt.clear();
        ranking = List.of();
        for (UUID id : players) { progress.put(id, new Progress(id)); alive.add(id); deepest.put(id, 1); }
        durationTicks = cfg.getInt("game.max-seconds", 600) * 20L;

        // the sections: remember their solid blocks now, so nothing is ever scanned during the game
        for (FloorCourse.Section s : course.sections) {
            Sec sec = new Sec(s);
            var r = s.region();
            for (int x = (int) r.minX(); x < r.maxX(); x++)
                for (int y = (int) r.minY(); y < r.maxY(); y++)
                    for (int z = (int) r.minZ(); z < r.maxZ(); z++) {
                        Block b = course.world.getBlockAt(x, y, z);
                        if (!b.getType().isAir()) sec.blocks.add(b);
                    }
            secs.put(s.id(), sec);
        }
        var pattern = FallLogic.Pattern.parse(cfg.getString("collapse.pattern", "SEQUENCE"));
        groups = FallLogic.plan(course.specs(), pattern, new Random(runId.hashCode()));
        collapseAt = FallLogic.schedule(groups, cfg.getDouble("collapse.start-seconds", 20), cfg.getDouble("collapse.interval-seconds", 12),
                cfg.getDouble("collapse.speedup-seconds", 1.0), cfg.getDouble("collapse.min-interval-seconds", 4));
        // Last Survivors: the golden bottom would let everybody who rides down live on, so after the last planned
        // step the floor of the finish area collapses too (the survivors who are left fall out of the game)
        if (mode == Mode.SURVIVORS && course.finish != null) {
            var f = course.finish;
            int fy = (int) Math.floor(f.minY()) - 1;
            var layer = new nl.kmc.game.api.arcade.ArcadeLogic.Region(f.world(), f.minX(), fy, f.minZ(), f.maxX(), fy + 1, f.maxZ());
            var def = new FloorCourse.Section("final-floor", layer, 9999, Math.max(1, course.floors.size()), 0);
            Sec sec = new Sec(def);
            for (int x = (int) f.minX(); x < f.maxX(); x++)
                for (int z = (int) f.minZ(); z < f.maxZ(); z++) {
                    Block b = course.world.getBlockAt(x, fy, z);
                    if (!b.getType().isAir()) sec.blocks.add(b);
                }
            secs.put(def.id(), sec);
            List<Group> extended = new ArrayList<>(groups);
            extended.add(new Group(9999, def.level(), List.of(def.id()), 0));
            long[] at = Arrays.copyOf(collapseAt, extended.size());
            long last = collapseAt.length > 0 ? collapseAt[collapseAt.length - 1] : Math.round(cfg.getDouble("collapse.start-seconds", 20) * 20);
            at[at.length - 1] = last + Math.round(cfg.getDouble("survivors.final-collapse-seconds", 15) * 20);
            groups = extended;
            collapseAt = at;
        }
        for (Sec sec : secs.values()) sectionBlocks.addAll(sec.blocks);
        step = 0;
        warnedStep = -1;
        warnSecondHalf = -1;
        warnTicks = Math.max(20, Math.round(cfg.getDouble("collapse.warning-seconds", 3) * 20));
    }

    @Override
    protected void beginPlay() {
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) { p.getInventory().clear(); p.setGameMode(GameMode.ADVENTURE); }
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!isParticipant(p.getUniqueId())) continue;
            UUID id = p.getUniqueId();
            p.sendTitle(tr(id, "floor.go.title"), tr(id, mode == Mode.DESCENT ? "floor.go.descent" : "floor.go.survivors"), 0, 40, 10);
            p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.8f, 0.8f);
        }
    }

    // ── The loop ──────────────────────────────────────────────────────────────

    @Override
    protected void playTick() {
        driveCollapse();

        int total = course.checkpoints.size();
        for (UUID id : new ArrayList<>(players)) {
            if (gone.contains(id) || !isActive(id)) continue;
            Progress pr = progress.get(id);
            if (pr == null || pr.finished()) continue;
            Player p = Bukkit.getPlayer(id);
            Location l = p.getLocation();

            if (l.getY() < course.voidY) { fell(p, pr); continue; }
            footprint(p, l);

            int lvl = FallLogic.levelOf(l.getY(), course.floors);
            if (lvl > deepest.getOrDefault(id, 1)) deeper(p, lvl);

            if (mode == Mode.DESCENT) {
                if (pr.reached() < total) {
                    var next = course.checkpoints.get(pr.reached());
                    if (next.region().contains(l.getX(), l.getY(), l.getZ())) reached(p, pr, next.index(), total);
                }
                if (course.finish != null && course.finish.contains(l.getX(), l.getY(), l.getZ())) tryFinish(p, pr, total);
            }
            collectTokens(p, l);
        }

        if (ticks % 10 == 0) { ranking = RaceLogic.rank(new ArrayList<>(progress.values())); showTokens(); }
        if (mode == Mode.SURVIVORS) paySurvival();
        long untilNext = step < collapseAt.length ? Math.max(0, collapseAt[step] - ticks) : -1;
        long left = Math.max(0, durationTicks - ticks) / 20;
        bar("§c§lFLOOR IS FALLING §8| §e" + RaceLogic.clock(ticks) + " §8| "
                        + (untilNext >= 0 ? "§7instorting over §f" + untilNext / 20 + "s" : "§7alles is ingestort"),
                1.0 - (double) ticks / Math.max(1, durationTicks), left <= 30 ? BarColor.RED : BarColor.YELLOW);

        if (shouldEnd()) end();
    }

    // ── Footprints: a block you stand on goes shortly after (TNT Run) ───────────────

    private boolean footprintsOn() { return gamePlugin.getConfig().getBoolean("footprints.enabled", true); }

    /** The blocks under the player's feet that belong to a section start to vanish. */
    private void footprint(Player p, Location l) {
        if (!footprintsOn() || !p.isOnGround()) return;
        long delay = Math.max(2, Math.round(gamePlugin.getConfig().getDouble("footprints.delay-seconds", 0.6) * 20));
        int y = (int) Math.floor(l.getY() - 0.01);
        for (double[] o : new double[][]{{0, 0}, {0.3, 0.3}, {-0.3, 0.3}, {0.3, -0.3}, {-0.3, -0.3}}) {
            Block b = course.world.getBlockAt((int) Math.floor(l.getX() + o[0]), y, (int) Math.floor(l.getZ() + o[1]));
            if (!sectionBlocks.contains(b) || b.getType().isAir()) continue;
            vanishAt.putIfAbsent(b, ticks + delay);
        }
    }

    /** Lets the blocks go whose time has come. */
    private void vanishFootprints() {
        if (vanishAt.isEmpty()) return;
        var it = vanishAt.entrySet().iterator();
        World w = course.world;
        while (it.hasNext()) {
            var en = it.next();
            if (ticks < en.getValue()) continue;
            it.remove();
            Block b = en.getKey();
            if (b.getType().isAir()) continue;
            w.spawnParticle(Particle.BLOCK, b.getLocation().add(0.5, 0.5, 0.5), 6, 0.3, 0.3, 0.3, 0, b.getBlockData());
            w.playSound(b.getLocation(), Sound.BLOCK_SAND_BREAK, 0.4f, 0.8f);
            blocks.set(b, Material.AIR);
        }
    }

    private boolean shouldEnd() {
        if (ticks >= durationTicks) return true;
        if (mode == Mode.SURVIVORS) return alive.isEmpty() || (players.size() > 1 && alive.size() <= 1);
        for (UUID id : players) {
            if (gone.contains(id) || eliminationOrder.contains(id)) continue;
            Progress pr = progress.get(id);
            if (pr != null && !pr.finished()) return false;
        }
        return true;
    }

    // ── Collapse ──────────────────────────────────────────────────────────────

    private void driveCollapse() {
        vanishFootprints();
        if (step >= groups.size()) return;
        long at = collapseAt[step];
        if (warnedStep != step && ticks >= at - warnTicks) warn(step);
        if (warnedStep == step && warnSecondHalf != step && ticks >= at - warnTicks / 2) {
            warnSecondHalf = step;
            swapMaterial(step, material("collapse.warning-material-2", Material.RED_CONCRETE));
        }
        if (ticks >= at) { collapse(step); step++; }
    }

    private Material material(String path, Material def) {
        Material m = Material.matchMaterial(gamePlugin.getConfig().getString(path, def.name()));
        return m != null && m.isBlock() ? m : def;
    }

    private void warn(int idx) {
        warnedStep = idx;
        Material m = material("collapse.warning-material", Material.ORANGE_CONCRETE);
        for (String id : groups.get(idx).ids()) {
            Sec s = secs.get(id);
            if (s == null) continue;
            for (Block b : s.blocks) blocks.set(b, m);
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!isParticipant(p.getUniqueId())) continue;
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.6f);
            actionBar(p, tr(p.getUniqueId(), "floor.warn", groups.get(idx).level()));
        }
    }

    private void swapMaterial(int idx, Material m) {
        for (String id : groups.get(idx).ids()) {
            Sec s = secs.get(id);
            if (s == null) continue;
            for (Block b : s.blocks) blocks.set(b, m);
        }
        for (Player p : Bukkit.getOnlinePlayers())
            if (isParticipant(p.getUniqueId())) p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.5f);
    }

    private void collapse(int idx) {
        World w = course.world;
        for (String id : groups.get(idx).ids()) {
            Sec s = secs.get(id);
            if (s == null) continue;
            int n = 0;
            for (Block b : s.blocks) {
                if (n++ % 6 == 0 && n < 400)
                    w.spawnParticle(Particle.BLOCK, b.getLocation().add(0.5, 0.5, 0.5), 3, 0.3, 0.3, 0.3, 0, Material.ORANGE_CONCRETE.createBlockData());
                blocks.set(b, Material.AIR);
            }
            var r = s.def.region();
            w.playSound(new Location(w, r.centerX(), r.centerY(), r.centerZ()), Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 0.7f);
        }
        for (Player p : Bukkit.getOnlinePlayers())
            if (isParticipant(p.getUniqueId())) p.playSound(p.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.5f, 0.5f);
    }

    // ── Progress ──────────────────────────────────────────────────────────────

    private void deeper(Player p, int lvl) {
        UUID id = p.getUniqueId();
        lvl = Math.min(lvl, Math.max(1, course.floors.size()));
        if (lvl <= deepest.getOrDefault(id, 1)) return;
        deepest.put(id, lvl);
        if (mode == Mode.DESCENT) {            // in Last Survivors falling down earns nothing: only staying up counts
            int pts = gamePlugin.getConfig().getInt("points.level", 3);
            for (int l = levelPaid.getOrDefault(id, 1) + 1; l <= lvl; l++) award("level:" + id + ":" + l, id, pts, PointAward.Reason.OBJECTIVE, "level");
            levelPaid.put(id, lvl);
        }
        actionBar(p, tr(id, "floor.level", lvl, Math.max(1, course.floors.size())));
    }

    private void reached(Player p, Progress pr, int index, int total) {
        UUID id = p.getUniqueId();
        if (pr.reach(index, ticks) != Reach.OK) return;
        award("cp:" + id + ":" + index, id, gamePlugin.getConfig().getInt("points.checkpoint", 5), PointAward.Reason.OBJECTIVE, "checkpoint");
        reportObjective(id, teamId(id), nl.kmc.core.event.GameObjectiveEvent.Type.CHECKPOINT_HIT);
        actionBar(p, tr(id, "floor.cp", index, total));
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.2f);
    }

    private void tryFinish(Player p, Progress pr, int total) {
        UUID id = p.getUniqueId();
        if (!pr.canFinish(total)) {
            if (hintAt.getOrDefault(id, -100L) + 60 > ticks) return;
            hintAt.put(id, ticks);
            actionBar(p, tr(id, "floor.finish-missing", total - pr.reached()));
            return;
        }
        if (!pr.finish(ticks, total)) return;
        ranking = RaceLogic.rank(new ArrayList<>(progress.values()));
        int place = 1;
        for (Progress x : ranking) { if (x.id.equals(id)) break; place++; }
        String time = RaceLogic.clock(pr.finalTicks());
        try {
            api.games().recordSector(registration.getId(), "Floor Is Falling", 0, id, p.getName(), pr.finalTicks() * 50L);
            api.games().announceFinish(id, place, players.size(), registration.getId());
        } catch (Throwable ignored) { }
        reportObjective(id, teamId(id), nl.kmc.core.event.GameObjectiveEvent.Type.RACE_FINISHED);
        if (pr.falls() == 0) {
            award("clean:" + id, id, gamePlugin.getConfig().getInt("points.clean-bonus", 20), PointAward.Reason.BONUS, "clean");
            reportObjective(id, teamId(id), nl.kmc.core.event.GameObjectiveEvent.Type.PARKOUR_PERFECT_RUN);
        }
        for (Player v : Bukkit.getOnlinePlayers())
            if (isParticipant(v.getUniqueId())) v.sendMessage(tr(v.getUniqueId(), "floor.finished", p.getName(), place, time));
        p.sendTitle(tr(id, "floor.finish.title", place), tr(id, "floor.finish.sub", time), 5, 50, 15);
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        nl.kmc.core.Ghosts.apply(p);
    }

    // ── Falling ───────────────────────────────────────────────────────────────

    private void fell(Player p, Progress pr) {
        UUID id = p.getUniqueId();
        pr.fell();
        if (eliminateOnFall) { eliminate(p, "floor.out"); return; }
        Location to = respawnSpot(pr);
        if (to == null) { eliminate(p, "floor.out"); return; }
        int secs = gamePlugin.getConfig().getInt("penalty.void-seconds", 8);
        pr.addPenalty(secs * 20L);
        p.setFallDistance(0f);
        p.setVelocity(new Vector(0, 0, 0));
        GamePlayerUtil.safeTeleport(p, to);
        GamePlayerUtil.freezePlayer(p, gamePlugin.getConfig().getInt("penalty.respawn-freeze-ticks", 30));
        p.sendMessage(tr(id, "floor.void-msg", secs));
        p.sendTitle("", tr(id, "floor.void-sub", secs), 0, 25, 8);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_HURT, 0.8f, 0.8f);
    }

    /**
     * Where a fallen runner restarts: his last checkpoint if that spot still has a floor, else the next checkpoint
     * down that has one — the levels in between have collapsed, so he would have fallen through their gates anyway
     * (those are credited in order) — else the start. Null when there is nowhere safe left.
     */
    private Location respawnSpot(Progress pr) {
        int total = course.checkpoints.size();
        for (int i = pr.reached(); i <= total; i++) {
            Location l = i == 0 ? (spawnPoints().isEmpty() ? null : spawnPoints().get(0)) : course.checkpoints.get(i - 1).respawn();
            if (!FloorCourse.safe(l)) continue;
            for (int c = pr.reached() + 1; c <= i; c++) pr.reach(c, ticks);        // credited in order, never skipped
            return l;
        }
        return null;
    }

    /** Last Survivors (TNT Run): everybody who is still up gets points every few seconds; staying up longer pays. */
    private void paySurvival() {
        int every = Math.max(1, gamePlugin.getConfig().getInt("points.survive-interval-seconds", 10)) * 20;
        int pts = gamePlugin.getConfig().getInt("points.survive-interval", 3);
        if (pts <= 0 || ticks == 0 || ticks % every != 0) return;
        for (UUID id : alive) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || gone.contains(id) || !isActive(id)) continue;
            award("alive:" + id + ":" + (ticks / every), id, pts, PointAward.Reason.SURVIVAL_BONUS, "survival");
        }
    }

    private void eliminate(Player p, String msgKey) {
        UUID id = p.getUniqueId();
        if (!alive.remove(id)) return;
        eliminationOrder.add(id);
        if (mode == Mode.SURVIVORS) {          // everybody still up outlasted him
            int pts = gamePlugin.getConfig().getInt("points.outlast", 5);
            if (pts > 0) for (UUID other : alive) award("outlast:" + id + ":" + other, other, pts, PointAward.Reason.SURVIVAL_BONUS, "outlast");
        }
        int placeNow = alive.size() + 1;
        for (Player v : Bukkit.getOnlinePlayers())
            if (isParticipant(v.getUniqueId())) v.sendMessage(tr(v.getUniqueId(), msgKey, p.getName()) + nl.kmc.game.api.GamePlayerUtil.placeTag(placeNow));
        nl.kmc.core.Ghosts.apply(p);
    }

    @Override
    protected void onPlayerLeft(UUID id) {
        if (!alive.remove(id)) return;
        eliminationOrder.add(id);
    }

    // ── Tokens ────────────────────────────────────────────────────────────────

    private void collectTokens(Player p, Location l) {
        if (course.tokens.isEmpty()) return;
        UUID id = p.getUniqueId();
        for (int i = 0; i < course.tokens.size(); i++) {
            if (tokensTaken.contains(i)) continue;
            Location t = course.tokens.get(i);
            if (t.getWorld() != l.getWorld() || t.distanceSquared(l) > 2.5 * 2.5) continue;
            tokensTaken.add(i);
            tokenOf.computeIfAbsent(id, k -> new HashSet<>()).add(i);
            int pts = gamePlugin.getConfig().getInt("points.token", 5);
            award("token:" + i, id, pts, PointAward.Reason.BONUS, "token");
            actionBar(p, tr(id, "floor.token", pts));
            p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.4f);
        }
    }

    private void showTokens() {
        for (int i = 0; i < course.tokens.size(); i++) {
            if (tokensTaken.contains(i)) continue;
            Location t = course.tokens.get(i);
            t.getWorld().spawnParticle(Particle.END_ROD, t.clone().add(0, 0.5, 0), 3, 0.2, 0.3, 0.2, 0.01);
        }
    }

    // ── HUD ───────────────────────────────────────────────────────────────────

    @Override
    protected List<String> sidebar(Player viewer) {
        UUID id = viewer.getUniqueId();
        List<String> l = new ArrayList<>();
        l.add(tr(id, "floor.sb.time", RaceLogic.clock(ticks)));
        if (course == null) return l;
        l.add(tr(id, "floor.sb.level", deepest.getOrDefault(id, 1), Math.max(1, course.floors.size())));
        if (mode == Mode.DESCENT) {
            Progress me = progress.get(id);
            if (me != null) {
                l.add(tr(id, "floor.sb.cp", me.reached(), course.checkpoints.size()));
                if (me.penaltyTicks() > 0) l.add(tr(id, "floor.sb.penalty", me.penaltyTicks() / 20));
            }
        } else {
            l.add(tr(id, "floor.sb.alive", alive.size(), players.size()));
        }
        long untilNext = step < collapseAt.length ? Math.max(0, collapseAt[step] - ticks) : -1;
        l.add(untilNext >= 0 ? tr(id, "floor.sb.next", untilNext / 20) : tr(id, "floor.sb.none"));
        l.add("");
        int shown = 0;
        if (mode == Mode.DESCENT) {
            for (Progress pr : ranking) {
                if (shown++ >= 4) break;
                l.add(pr.finished() ? tr(id, "floor.sb.top-done", shown, nameOf(pr.id), RaceLogic.clock(pr.finalTicks()))
                        : tr(id, "floor.sb.top", shown, nameOf(pr.id), deepest.getOrDefault(pr.id, 1)));
            }
        }
        return l;
    }

    // ── Result ────────────────────────────────────────────────────────────────

    @Override
    protected Result finishGame() {
        var cfg = gamePlugin.getConfig();
        int first = cfg.getInt("points.placement-first", 320), step = cfg.getInt("points.placement-step", 10);
        List<UUID> order = new ArrayList<>();
        if (mode == Mode.SURVIVORS) {
            order = FallLogic.survivorRanking(new ArrayList<>(alive), eliminationOrder, Map.of());      // depth does not count: only how long you lasted
            for (UUID id : players) if (!order.contains(id)) order.add(id);
            int place = 0;
            for (UUID id : order) {
                place++;
                award("place:" + id, id, RaceLogic.placementPoints(place, first, step), PointAward.Reason.PLACEMENT, "placement");
                if (alive.contains(id)) award("survive:" + id, id, cfg.getInt("points.survivor-bonus", 30), PointAward.Reason.SURVIVAL_BONUS, "survival");
            }
        } else {
            ranking = RaceLogic.rank(new ArrayList<>(progress.values()));
            int place = 0;
            for (Progress pr : ranking) {
                place++;
                order.add(pr.id);
                if (pr.finished()) award("place:" + pr.id, pr.id, RaceLogic.placementPoints(place, first, step), PointAward.Reason.PLACEMENT, "placement");
            }
        }
        awardTeamPlacements(book.rankTeams(activeTeams()));

        for (Player v : Bukkit.getOnlinePlayers()) {
            UUID vid = v.getUniqueId();
            v.sendMessage(tr(vid, "floor.results"));
            int i = 1;
            for (UUID id : order) {
                if (i > 8) break;
                Progress pr = progress.get(id);
                String line;
                if (mode == Mode.DESCENT && pr != null && pr.finished())
                    line = tr(vid, "floor.result.done", i, nameOf(id), RaceLogic.clock(pr.finalTicks()), pr.falls());
                else if (mode == Mode.DESCENT)
                    line = tr(vid, "floor.result.dnf", i, nameOf(id), deepest.getOrDefault(id, 1));
                else
                    line = tr(vid, alive.contains(id) ? "floor.result.alive" : "floor.result.out", i, nameOf(id), deepest.getOrDefault(id, 1));
                v.sendMessage(line);
                i++;
            }
        }
        UUID best = order.isEmpty() ? null : order.get(0);
        return new Result(best == null ? "-" : nameOf(best), best, best == null ? null : nameOf(best), order);
    }

    @Override
    protected void cleanupGame() {
        blocks.restoreAll();                 // the whole arena comes back, however the game ended
        secs.clear();
        sectionBlocks.clear(); vanishAt.clear();
        groups = List.of();
        collapseAt = new long[0];
        progress.clear(); deepest.clear(); levelPaid.clear(); alive.clear(); eliminationOrder.clear();
        tokensTaken.clear(); tokenOf.clear(); hintAt.clear();
        ranking = List.of();
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) GamePlayerUtil.unfreezePlayer(p);
        }
    }
}
