package nl.kmc.skybound;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.game.api.GamePlayerUtil;
import nl.kmc.game.api.arcade.ArcadeGameManager;
import nl.kmc.game.api.arcade.ArenaConfig;
import nl.kmc.game.api.arcade.RaceLogic;
import nl.kmc.game.api.arcade.RaceLogic.Progress;
import nl.kmc.game.api.arcade.RaceLogic.Reach;
import nl.kmc.kmccore.fx.Impulse;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.*;
import org.bukkit.boss.BarColor;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.*;

/**
 * Skybound Sprint: a precision parkour time trial over a floating, multilevel course. Everybody runs the same
 * mandatory checkpoints in order; safe routes, shortcuts, launch pads and bonus zones decide the time. The fastest
 * final time (penalties for falls included) wins. All rules for progress and ranking live in {@link RaceLogic};
 * the course comes from {@link SprintCourse}. There is one game loop for everybody (no per-player tasks).
 */
public final class SkyboundSprintManager extends ArcadeGameManager {

    private final SkyboundSprintPlugin plugin;
    private SprintCourse course;
    private final Map<UUID, Progress> progress = new LinkedHashMap<>();
    private final List<UUID> finishOrder = new ArrayList<>();
    /** Per player and pad: the game tick from which the pad works again. */
    private final Map<String, Long> padReady = new HashMap<>();
    private final Map<UUID, Long> hintAt = new HashMap<>();
    private final Map<UUID, Long> returnReady = new HashMap<>();
    private final Map<UUID, Long> splitStart = new HashMap<>();
    /** The penalty somebody had when his stretch began: the same at the end means he did not fall. */
    private final Map<UUID, Long> cleanFrom = new HashMap<>();
    private record Split(UUID who, long ticks) { }
    private final Map<Integer, Split> fastest = new HashMap<>();
    private List<Progress> ranking = List.of();
    private long durationTicks;
    private NamespacedKey backKey;
    static final int TICKS = STEP;
    /** Where everybody was one step ago, and until when an obstacle leaves somebody alone. */
    private final Map<UUID, double[]> lastAt = new HashMap<>();
    private final Map<UUID, Long> safeUntil = new HashMap<>();
    /** Until when somebody drips with mud. */
    private final Map<UUID, Long> muddyUntil = new HashMap<>();
    /** When the stretch began that is paid: with many checkpoints one stretch runs over two of them. */
    private final Map<UUID, Long> stretchStart = new HashMap<>();
    /** Somebody who hangs on a ring: the seat he hangs on, and since when. */
    private record Hang(Obstacle ring, ItemDisplay seat, long since) { }
    private final Map<UUID, Hang> hanging = new HashMap<>();
    private record LetGo(Obstacle ring, long at) { }
    private final Map<UUID, LetGo> letGo = new HashMap<>();
    private SprintShow show;
    private BukkitTask carry;
    private long nextEvent, flipAt = -1, foamUntil;
    private int events;
    private final Random rnd = new Random();

    public SkyboundSprintManager(SkyboundSprintPlugin plugin, GameRegistration reg, StatisticsService stats, ArenaConfig arena) {
        super(plugin, reg, stats, arena);
        this.plugin = plugin;
    }

    // ── Hooks ─────────────────────────────────────────────────────────────────

    @Override protected String titleColored() { return "§b§lSKYBOUND SPRINT"; }
    @Override protected String introSubKey() { return "@sprint.intro-sub"; }
    @Override protected List<String> tutorialKeys() {
        return List.of("@sprint.tut.1", "@sprint.tut.2", "@sprint.tut.3", "@sprint.tut.4", "@sprint.tut.5", "@sprint.tut.6");
    }
    @Override protected Combat combat() { return Combat.NONE; }

    @Override
    protected List<String> arenaProblems() { return SprintCourse.load(arena, gamePlugin.getConfig()).problems; }

    @Override protected List<Location> spawnPoints() { return arena.locs("spawns"); }

    @Override
    protected Location flyoverCenter() {
        World w = arena.world();
        if (w == null) return null;
        // the middle of the whole course: that is also what the runners look at before the start
        double x = 0, y = 0, z = 0;
        int n = 0;
        for (int i = 1; arena.loc("cpspawn." + i) != null; i++) { Location l = arena.loc("cpspawn." + i); x += l.getX(); y += l.getY(); z += l.getZ(); n++; }
        var fin = arena.region("finish");
        if (fin != null) { x += fin.centerX(); y += fin.centerY(); z += fin.centerZ(); n++; }
        return n == 0 ? null : new Location(w, x / n, y / n + 4, z / n);
    }

    @Override
    protected void prepareGame() {
        course = SprintCourse.load(arena, gamePlugin.getConfig());
        backKey = new NamespacedKey(gamePlugin, "sprint_back");
        progress.clear();
        finishOrder.clear();
        padReady.clear();
        hintAt.clear();
        returnReady.clear();
        splitStart.clear();
        cleanFrom.clear();
        fastest.clear();
        lastAt.clear();
        safeUntil.clear();
        muddyUntil.clear();
        stretchStart.clear();
        letGo.clear();
        Impulse.works(log);
        show = new SprintShow(gamePlugin, this::paused);
        events = 0; flipAt = -1; foamUntil = 0;
        nextEvent = gamePlugin.getConfig().getInt("events.first-seconds", 45) * 20L;
        ranking = List.of();
        if (course.world != null && !course.obstacles.all().isEmpty()) { course.obstacles.show(course.world); course.obstacles.tick(0); }
        for (UUID id : players) progress.put(id, new Progress(id));
        durationTicks = gamePlugin.getConfig().getInt("game.max-seconds", 600) * 20L;
    }

    @Override
    protected void beginPlay() {
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            p.getInventory().clear();
            p.getInventory().setItem(8, backItem(id));
            p.setGameMode(GameMode.ADVENTURE);
            splitStart.put(id, 0L);
        }
        carry = Bukkit.getScheduler().runTaskTimer(gamePlugin, this::carry, 1, 1);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!isParticipant(p.getUniqueId())) continue;
            p.sendTitle(tr(p.getUniqueId(), "sprint.go.title"), tr(p.getUniqueId(), "sprint.go.sub", course.checkpoints.size()), 0, 30, 10);
            p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 0.7f, 1.4f);
        }
    }

    // ── The loop ──────────────────────────────────────────────────────────────

    @Override
    protected void playTick() {
        int total = course.checkpoints.size();
        course.obstacles.tick(ticks);
        List<Location> running = new ArrayList<>();
        for (UUID id : players) { Player q = Bukkit.getPlayer(id); Progress pr = progress.get(id); if (q != null && pr != null && !pr.finished() && isActive(id)) running.add(q.getLocation()); }
        course.obstacles.weigh(running);
        course.obstacles.shuffleDoors(ticks, course.world, running);
        events(running.size());
        show.tick(STEP);
        for (UUID id : players) {
            Progress pr = progress.get(id);
            if (pr == null || pr.finished() || !isActive(id)) { lastAt.remove(id); drop(id); continue; }
            Player p = Bukkit.getPlayer(id);
            if (hanging.containsKey(id)) { hang(p); continue; }
            Location l = p.getLocation();
            if (rnd.nextInt(Math.max(4, running.size())) == 0) show.bubble(p, course.voidY);
            if (ticks % 6 == 0 && muddyUntil.getOrDefault(id, 0L) > ticks) show.trail(p);
            if (foamUntil > ticks && ticks % 8 == 0) show.foam(p);

            if (l.getY() < course.voidY) { fall(p, pr); continue; }

            obstacles(p, l);

            // launch pads: the block under the feet
            if (!course.padAt.isEmpty()) {
                var pad = course.padAt.get(SprintCourse.key(l.getBlockX(), (int) Math.floor(l.getY() - 0.2), l.getBlockZ()));
                if (pad != null) launch(p, pad);
            }

            // the next mandatory checkpoint
            if (pr.reached() < total) {
                var next = course.checkpoints.get(pr.reached());
                if (next.region().contains(l.getX(), l.getY(), l.getZ())) reached(p, pr, next.index(), total);
                else warnOutOfOrder(p, pr, l, total);
            }

            for (var z : course.shortcuts)
                if (z.region().contains(l.getX(), l.getY(), l.getZ()) && pr.takeShortcut(z.id())) optional(p, "shortcut", "sprint.shortcut", z.id());
            for (var z : course.bonuses)
                if (z.region().contains(l.getX(), l.getY(), l.getZ()) && pr.takeBonus(z.id())) optional(p, "bonus", "sprint.bonus", z.id());

            if (course.finish.contains(l.getX(), l.getY(), l.getZ())) tryFinish(p, pr, total);
        }

        if (ticks % 10 == 0) refreshRanking();
        long left = Math.max(0, durationTicks - ticks) / 20;
        long done = progress.values().stream().filter(Progress::finished).count();
        bar("§b§lSKYBOUND SPRINT §8| §e" + RaceLogic.clock(ticks) + " §8| §a" + done + "/" + players.size() + " ✔",
                1.0 - (double) ticks / Math.max(1, durationTicks), left <= 30 ? BarColor.RED : BarColor.BLUE);

        boolean allDone = true;
        for (UUID id : players) {
            if (gone.contains(id)) continue;
            Progress pr = progress.get(id);
            if (pr != null && !pr.finished()) { allDone = false; break; }
        }
        if (allDone || ticks >= durationTicks) end();
    }

    /** Pushes a runner who was touched by an obstacle since the last step; both movements are followed all the way. */
    private void obstacles(Player p, Location l) {
        UUID id = p.getUniqueId();
        double[] now = {l.getX(), l.getY(), l.getZ()}, was = lastAt.put(id, now);
        if (course.obstacles.all().isEmpty() || safeUntil.getOrDefault(id, 0L) > ticks) return;
        if (was == null || Math.abs(was[0] - now[0]) + Math.abs(was[1] - now[1]) + Math.abs(was[2] - now[2]) > 8) was = now;      // just teleported
        for (Obstacle o : course.obstacles.all()) {
            if (o.type == Obstacle.Type.RING) { if (grab(p, o, now)) return; continue; }
            if (o.type == Obstacle.Type.DOOR) { if (door(p, o, l)) return; continue; }
            Obstacle.Push push = course.obstacles.hit(o, ticks, was, now);
            if (push == null) continue;
            safeUntil.put(id, ticks + 12);
            p.setVelocity(new Vector(push.x(), push.y(), push.z()));
            p.setFallDistance(0f);
            if (o.type == Obstacle.Type.BALL || o.type == Obstacle.Type.TRAMPOLINE) {
                p.playSound(l, Sound.ENTITY_SLIME_JUMP, 1f, 0.8f);
                p.getWorld().spawnParticle(Particle.CLOUD, l, 6, 0.3, 0.1, 0.3, 0.05);
                return;
            }
            p.playSound(l, Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1f, 0.8f);
            p.getWorld().spawnParticle(Particle.CRIT, l.clone().add(0, 1, 0), 12, 0.3, 0.4, 0.3, 0.1);
            return;
        }
    }

    // ── Doors and rings ───────────────────────────────────────────────────────

    /** @return true when he ran into a painted door */
    private boolean door(Player p, Obstacle o, Location l) {
        int what = course.obstacles.door(o, ticks, l);
        if (what == 0) return false;
        Location at = l.clone().add(0, 1, 0);
        if (what == 1) { show.door(at, Material.YELLOW_CONCRETE); return false; }
        double w = Math.toRadians(o.yaw);
        safeUntil.put(p.getUniqueId(), ticks + 14);
        p.setVelocity(new Vector(-Math.sin(w) * 0.55, 0.28, -Math.cos(w) * 0.55));
        p.playSound(l, Sound.ITEM_SHIELD_BLOCK, 1f, 0.6f);
        p.getWorld().playSound(l, Sound.BLOCK_WOOD_HIT, 1f, 0.6f);
        p.getWorld().spawnParticle(Particle.CRIT, at, 10, 0.3, 0.4, 0.3, 0.1);
        actionBar(p, tr(p.getUniqueId(), "sprint.door-fake"));
        return true;
    }

    private boolean grab(Player p, Obstacle o, double[] at) {
        UUID id = p.getUniqueId();
        LetGo last = letGo.get(id);
        if (last != null && (last.ring() == o ? last.at() + 40 : last.at() + 4) > ticks) return false;
        if (p.isOnGround() || !o.grabs(course.obstacles.time(o, ticks), at[0], at[1], at[2])) return false;
        Location seat = seat(o, p.getWorld(), l(p).getYaw());
        ItemDisplay d = p.getWorld().spawn(seat, ItemDisplay.class, e -> { e.setPersistent(false); e.addScoreboardTag(ObstacleField.TAG); e.setTeleportDuration(STEP); });
        if (!d.addPassenger(p)) { d.remove(); return false; }
        hanging.put(id, new Hang(o, d, ticks));
        p.playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_CHAIN, 1f, 1.3f);
        actionBar(p, tr(id, "sprint.ring"));
        return true;
    }

    private static Location l(Player p) { return p.getLocation(); }

    /** The seat hangs so that the feet are {@link Obstacle#HANG} below the ring. */
    private Location seat(Obstacle o, World w, float yaw) {
        double[] c = o.ball(course.obstacles.time(o, ticks));
        return new Location(w, c[0], c[1] - Obstacle.HANG + 0.6, c[2]);
    }

    private void hang(Player p) {
        UUID id = p.getUniqueId();
        Hang h = hanging.get(id);
        long since = ticks - h.since();
        int most = gamePlugin.getConfig().getInt("obstacles.hang-seconds", 8) * 20;
        boolean off = !h.seat().getPassengers().contains(p);                       // he got off with the sneak key
        if (off || since > 6 && p.getCurrentInput().isJump() || since > most) { release(p, h); return; }
        h.seat().teleport(seat(h.ring(), p.getWorld(), 0), io.papermc.paper.entity.TeleportFlag.EntityState.RETAIN_PASSENGERS);
        if (ticks % 20 == 0) actionBar(p, tr(id, "sprint.ring"));
    }

    private void release(Player p, Hang h) {
        UUID id = p.getUniqueId();
        drop(id);
        letGo.put(id, new LetGo(h.ring(), ticks));
        Obstacle.Push v = h.ring().letGo(course.obstacles.time(h.ring(), ticks));
        lastAt.remove(id);
        p.setFallDistance(0f);
        p.setVelocity(new Vector(v.x(), v.y(), v.z()));
        p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 0.6f, 1.7f);
    }

    /** Off the ring, without a jump. */
    private void drop(UUID id) {
        Hang h = hanging.remove(id);
        if (h == null) return;
        h.seat().eject();
        h.seat().remove();
    }

    // ── Floors that carry you ─────────────────────────────────────────────────

    /** Every tick: belts, logs, bridges and the seesaw move whoever stands on them; foam makes the floor slippery. */
    private void carry() {
        if (!live || paused() || course == null) return;
        for (UUID id : players) {
            Progress pr = progress.get(id);
            if (pr == null || pr.finished() || !isActive(id) || hanging.containsKey(id)) continue;
            Player p = Bukkit.getPlayer(id);
            if (!p.isOnGround()) continue;
            Location l = p.getLocation();
            double[] c = course.obstacles.carry(ticks, l);
            double x = c == null ? 0 : c[0], z = c == null ? 0 : c[1];
            if (p.getClientBrandName() == null) {                                  // a /kmcbot has no client that could move it
                if (c != null) p.teleport(l.add(x, 0, z));
                continue;
            }
            Material under = l.clone().add(0, -0.3, 0).getBlock().getType();
            double grip = under == Material.BLUE_ICE ? 0.989 * 0.91 : under == Material.ICE || under == Material.PACKED_ICE ? 0.98 * 0.91 : 0.6 * 0.91;
            x *= 1 - grip; z *= 1 - grip;
            double[] was = lastAt.get(id);
            if (foamUntil > ticks && c == null && was != null) {                   // he slides on in the direction he goes
                double mx = Math.max(-0.35, Math.min(0.35, l.getX() - was[0])), mz = Math.max(-0.35, Math.min(0.35, l.getZ() - was[2]));
                x += mx * 0.22; z += mz * 0.22;
            }
            if (Math.abs(x) + Math.abs(z) > 0.0005) Impulse.send(p, x, 0, z);
        }
    }

    // ── What happens to the whole course ──────────────────────────────────────

    private void events(int running) {
        if (flipAt == ticks) {
            flipAt = -1;
            course.obstacles.turnRound();
            tell("sprint.turn.title", "sprint.turn.sub", Sound.BLOCK_PISTON_CONTRACT, 0.5f);
        }
        if (!gamePlugin.getConfig().getBoolean("events.enabled", true) || running == 0 || ticks < nextEvent) return;
        nextEvent = ticks + Math.max(20, gamePlugin.getConfig().getInt("events.every-seconds", 50)) * 20L;
        if (events++ % 2 == 0 && course.obstacles.canTurn()) {
            flipAt = ticks + 40;
            tell("sprint.turn.warn", "sprint.turn.warn-sub", Sound.BLOCK_BELL_RESONATE, 1f);
        } else {
            foamUntil = ticks + gamePlugin.getConfig().getInt("events.foam-seconds", 14) * 20L;
            tell("sprint.foam.title", "sprint.foam.sub", Sound.WEATHER_RAIN, 1.6f);
        }
    }

    /** For the admin and the tests: this happens now. */
    public boolean event(String what) {
        if (!live) return false;
        switch (what) {
            case "turn" -> flipAt = ticks + 2 * STEP;
            case "foam" -> foamUntil = ticks + 280;
            default -> { return false; }
        }
        return true;
    }

    private void tell(String title, String sub, Sound sound, float pitch) {
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !isActive(id)) continue;
            p.sendTitle(tr(id, title), tr(id, sub), 4, 34, 8);
            p.playSound(p.getLocation(), sound, 1f, pitch);
        }
    }

    private void refreshRanking() { ranking = RaceLogic.rank(new ArrayList<>(progress.values())); }

    private int placeOf(UUID id) {
        for (int i = 0; i < ranking.size(); i++) if (ranking.get(i).id.equals(id)) return RaceLogic.place(ranking, i);
        return ranking.size() + 1;
    }

    // ── Checkpoints, finish ───────────────────────────────────────────────────

    private void reached(Player p, Progress pr, int index, int total) {
        UUID id = p.getUniqueId();
        if (pr.reach(index, ticks) != Reach.OK) return;
        if (pays(index, total, gamePlugin.getConfig().getInt("game.paid-checkpoints", 7))) {
            act("cp:" + id + ":" + index, id, "checkpoint");
            act("first:" + index, id, "first");
            section(pr, index);
        }
        var box = course.checkpoints.get(index - 1).region();
        show.confetti(index, new Location[]{new Location(p.getWorld(), box.minX() + 0.5, box.minY() + 2, box.minZ() + 0.5), new Location(p.getWorld(), box.maxX() - 0.5, box.minY() + 2, box.maxZ() - 0.5)}, ticks);
        api.games().recordHighlight(id, "parkour", 1, registration.getId());
        long from = splitStart.getOrDefault(id, 0L);
        long splitMs = (ticks - from) * 50L;
        long bestMs = -1;
        try {
            bestMs = api.games().bestSector(registration.getId(), "Skybound Sprint", index, id);    // before the new time overwrites it
            api.games().recordSector(registration.getId(), "Skybound Sprint", index, id, p.getName(), splitMs);
        } catch (Throwable ignored) { }
        splitStart.put(id, ticks);
        reportObjective(id, teamId(id), nl.kmc.core.event.GameObjectiveEvent.Type.CHECKPOINT_HIT);
        p.sendTitle("", tr(id, "sprint.cp-title", index, total), 0, 25, 8);
        actionBar(p, tr(id, "sprint.cp", index, total, RaceLogic.clock(ticks + pr.penaltyTicks())) + "  " + splitText(id, splitMs, bestMs));
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 0.8f + 0.9f * index / Math.max(1, total));
        p.getWorld().spawnParticle(Particle.FIREWORK, p.getLocation().add(0, 1, 0), 20, 0.4, 0.5, 0.4, 0.05);
    }

    /**
     * Does this checkpoint give points? A long course has more places to come back to, but not more to earn than a short one:
     * {@code most} of them are paid, spread over the course.
     */
    static boolean pays(int index, int total, int most) { return most <= 0 || total <= most || index * most / total > (index - 1) * most / total; }

    /** The split of the stretch just run, against your own best on that stretch: green = faster, red = slower. */
    static String splitDelta(long splitMs, long bestMs) {
        double d = (splitMs - bestMs) / 1000.0;
        return (d <= 0 ? "§a" : "§c") + String.format(java.util.Locale.ROOT, "%+.2fs", d);
    }

    private String splitText(UUID id, long splitMs, long bestMs) {
        String time = RaceLogic.clock(Math.max(1, splitMs / 50));
        if (bestMs <= 0) return tr(id, "sprint.split-first", time);
        return tr(id, "sprint.split", time, splitDelta(splitMs, bestMs));
    }

    /** Standing in a later checkpoint without the earlier ones: tell the runner (at most every 3 s). */
    private void warnOutOfOrder(Player p, Progress pr, Location l, int total) {
        for (int i = pr.reached() + 1; i < total; i++) {
            if (!course.checkpoints.get(i).region().contains(l.getX(), l.getY(), l.getZ())) continue;
            if (hintAt.getOrDefault(p.getUniqueId(), -100L) + 60 > ticks) return;
            hintAt.put(p.getUniqueId(), ticks);
            actionBar(p, tr(p.getUniqueId(), "sprint.cp-order", pr.reached() + 1));
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 0.8f);
            return;
        }
    }

    private void tryFinish(Player p, Progress pr, int total) {
        UUID id = p.getUniqueId();
        if (!pr.canFinish(total)) {
            if (hintAt.getOrDefault(id, -100L) + 60 > ticks) return;
            hintAt.put(id, ticks);
            actionBar(p, tr(id, "sprint.finish-missing", total - pr.reached()));
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 0.8f);
            return;
        }
        if (!pr.finish(ticks, total)) return;
        finishOrder.add(id);
        refreshRanking();
        section(pr, total + 1);
        act("finish:" + id, id, "finish");
        if (pr.falls() <= 3) act("few:" + id, id, "few");
        int place = placeOf(id);
        String time = RaceLogic.clock(pr.finalTicks());
        try {
            api.games().recordSector(registration.getId(), "Skybound Sprint", 0, id, p.getName(), pr.finalTicks() * 50L);
            api.games().announceFinish(id, place, players.size(), registration.getId());
        } catch (Throwable ignored) { }
        reportObjective(id, teamId(id), nl.kmc.core.event.GameObjectiveEvent.Type.RACE_FINISHED);
        if (pr.falls() == 0 && pr.penaltyTicks() == 0)
            reportObjective(id, teamId(id), nl.kmc.core.event.GameObjectiveEvent.Type.PARKOUR_PERFECT_RUN);
        for (Player v : Bukkit.getOnlinePlayers()) {
            if (!isParticipant(v.getUniqueId())) continue;
            v.sendMessage(tr(v.getUniqueId(), "sprint.finished", p.getName(), place, time));
        }
        p.sendTitle(tr(id, "sprint.finish.title", place), tr(id, "sprint.finish.sub", time), 5, 50, 15);
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0), 40, 0.5, 0.8, 0.5, 0.3);
        nl.kmc.core.Ghosts.finished(p);          // finished: float on and watch the others
    }

    /** The stretch up to checkpoint {@code index} is done: a point when it went without falling, and its time may be the fastest. */
    private void section(Progress pr, int index) {
        if (pr.penaltyTicks() == cleanFrom.getOrDefault(pr.id, 0L)) act("clean:" + pr.id + ":" + index, pr.id, "clean");
        cleanFrom.put(pr.id, pr.penaltyTicks());
        long took = ticks - stretchStart.getOrDefault(pr.id, 0L);
        stretchStart.put(pr.id, ticks);
        fastest.merge(index, new Split(pr.id, took), (a, b) -> b.ticks() < a.ticks() ? b : a);
    }

    private void optional(Player p, String category, String key, String zoneId) {
        UUID id = p.getUniqueId();
        act(category + ":" + id + ":" + zoneId, id, category);
        int pts = api.points().worth(registration.getId(), category);
        actionBar(p, tr(id, key, pts));
        p.sendMessage(tr(id, key, pts));
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, category.equals("shortcut") ? 1.6f : 1.2f);
        p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, p.getLocation().add(0, 1, 0), 12, 0.4, 0.5, 0.4, 0);
    }

    // ── Falling, returning, launching ─────────────────────────────────────────

    private Location back(Progress pr) {
        List<Location> sp = spawnPoints();
        return course.respawnFor(pr.reached(), sp.isEmpty() ? null : sp.get(0));
    }

    @Override
    protected Location respawnLocation(Player p) {
        Progress pr = progress.get(p.getUniqueId());
        Location l = pr == null ? null : back(pr);
        return l != null ? l : super.respawnLocation(p);
    }

    /** Back after a lost connection: on from the last checkpoint. The clock ran on and this stretch does not count as clean. */
    @Override
    protected boolean onPlayerReturn(Player p) {
        UUID id = p.getUniqueId();
        Progress pr = progress.computeIfAbsent(id, Progress::new);
        if (pr.finished()) return false;
        cleanFrom.put(id, -1L);
        drop(id);
        respawnNow(p);
        lastAt.remove(id);
        safeUntil.put(id, ticks + 40);
        p.getInventory().setItem(8, backItem(id));
        return true;
    }

    private void fall(Player p, Progress pr) {
        UUID id = p.getUniqueId();
        show.splash(p.getLocation());
        muddyUntil.put(id, ticks + gamePlugin.getConfig().getInt("penalty.muddy-seconds", 10) * 20L);
        Location to = back(pr);
        if (to == null) return;
        pr.fell();
        int secs = gamePlugin.getConfig().getInt("penalty.void-seconds", 5);
        pr.addPenalty(secs * 20L);
        teleportBack(p, to);
        p.sendMessage(tr(id, "sprint.void-msg", secs));
        p.sendTitle("", tr(id, "sprint.void-sub", secs), 0, 25, 8);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_HURT, 0.8f, 0.8f);
    }

    private void teleportBack(Player p, Location to) {
        drop(p.getUniqueId());
        p.setFallDistance(0f);
        p.setVelocity(new Vector(0, 0, 0));
        GamePlayerUtil.safeTeleport(p, to);
        int respawnDelay = gamePlugin.getConfig().getInt("penalty.respawn-freeze-ticks", 30);
        lastAt.remove(p.getUniqueId());
        safeUntil.put(p.getUniqueId(), ticks + respawnDelay + 20);
        if (respawnDelay > 0) GamePlayerUtil.freezePlayer(p, respawnDelay);
    }

    private void launch(Player p, SprintCourse.Pad pad) {
        String k = p.getUniqueId() + ":" + pad.id();
        if (padReady.getOrDefault(k, 0L) > ticks) return;
        padReady.put(k, ticks + Math.max(pad.cooldownTicks(), 10));
        double yaw = Math.toRadians(pad.yaw());
        Vector v = new Vector(-Math.sin(yaw) * pad.horizontal(), pad.vertical(), Math.cos(yaw) * pad.horizontal());
        p.setFallDistance(0f);
        p.setVelocity(v);
        World w = p.getWorld();
        w.spawnParticle(Particle.CLOUD, p.getLocation().add(0, 0.3, 0), 18, 0.3, 0.1, 0.3, 0.08);
        w.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.8f, 1.2f);
        w.playSound(p.getLocation(), Sound.BLOCK_PISTON_EXTEND, 0.6f, 1.5f);
    }

    private ItemStack backItem(UUID id) {
        ItemStack it = new ItemStack(Material.FEATHER);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(tr(id, "sprint.back.name"));
        m.setLore(List.of(tr(id, "sprint.back.lore", gamePlugin.getConfig().getInt("penalty.return-seconds", 3))));
        m.getPersistentDataContainer().set(backKey, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(m);
        return it;
    }

    @EventHandler
    public void onBackItem(PlayerInteractEvent e) {
        if (!live || !getState().isRunning()) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack it = e.getItem();
        if (it == null || it.getType() != Material.FEATHER || backKey == null || !it.hasItemMeta()
                || !it.getItemMeta().getPersistentDataContainer().has(backKey, PersistentDataType.BYTE)) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();
        Progress pr = progress.get(id);
        if (pr == null || pr.finished() || !isActive(id)) return;
        if (returnReady.getOrDefault(id, 0L) > ticks) { actionBar(p, tr(id, "sprint.back.wait")); return; }
        returnReady.put(id, ticks + 60);
        Location to = back(pr);
        if (to == null) return;
        int secs = gamePlugin.getConfig().getInt("penalty.return-seconds", 3);
        pr.addPenalty(secs * 20L);
        teleportBack(p, to);
        p.sendMessage(tr(id, "sprint.back.done", secs));
        p.playSound(p.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_1, 0.6f, 1.4f);
    }

    // ── HUD ───────────────────────────────────────────────────────────────────

    @Override
    protected List<String> sidebar(Player viewer) {
        UUID id = viewer.getUniqueId();
        Progress me = progress.get(id);
        int total = course == null ? 0 : course.checkpoints.size();
        List<String> l = new ArrayList<>();
        if (me != null) {
            long t = me.finished() ? me.finalTicks() : ticks + me.penaltyTicks();
            l.add(tr(id, "sprint.sb.time", RaceLogic.clock(t)));
            l.add(tr(id, "sprint.sb.cp", me.reached(), total));
            l.add(tr(id, "sprint.sb.place", placeOf(id), players.size()));
            if (me.penaltyTicks() > 0) l.add(tr(id, "sprint.sb.penalty", me.penaltyTicks() / 20));
            l.add("");
        }
        int shown = 0;
        for (Progress pr : ranking) {
            if (shown++ >= 5) break;
            String n = nameOf(pr.id);
            l.add(pr.finished()
                    ? tr(id, "sprint.sb.top-done", shown, n, RaceLogic.clock(pr.finalTicks()))
                    : tr(id, "sprint.sb.top", shown, n, pr.reached(), total));
        }
        return l;
    }

    // ── Result ────────────────────────────────────────────────────────────────

    @Override
    protected Result finishGame() {
        refreshRanking();
        fastest.forEach((index, s) -> act("split:" + index, s.who(), "split"));
        List<UUID> order = new ArrayList<>();
        for (Progress pr : ranking) {
            order.add(pr.id);
        }

        for (Player v : Bukkit.getOnlinePlayers()) {
            UUID vid = v.getUniqueId();
            v.sendMessage(tr(vid, "sprint.results"));
            int i = 1;
            for (Progress pr : ranking) {
                if (i > 8) break;
                v.sendMessage(pr.finished()
                        ? tr(vid, "sprint.result.done", i, nameOf(pr.id), RaceLogic.clock(pr.finalTicks()), pr.falls())
                        : tr(vid, "sprint.result.dnf", i, nameOf(pr.id), pr.reached(), course.checkpoints.size()));
                i++;
            }
        }
        UUID mvp = ranking.isEmpty() ? null : ranking.get(0).id;
        return new Result(mvp == null ? "-" : nameOf(mvp), mvp, mvp == null ? null : nameOf(mvp), order);
    }

    @Override
    protected void cleanupGame() {
        if (carry != null) { carry.cancel(); carry = null; }
        for (UUID id : List.copyOf(hanging.keySet())) drop(id);
        if (course != null) course.obstacles.clear();
        if (show != null) { show.clear(); show = null; }
        muddyUntil.clear();
        letGo.clear();
        stretchStart.clear();
        lastAt.clear();
        safeUntil.clear();
        progress.clear();
        padReady.clear();
        hintAt.clear();
        returnReady.clear();
        splitStart.clear();
        finishOrder.clear();
        ranking = List.of();
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) GamePlayerUtil.unfreezePlayer(p);
        }
    }
}
