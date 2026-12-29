package nl.kmc.tnttag.managers;

import net.kyori.adventure.text.Component;
import nl.kmc.core.domain.GameRegistration;
import nl.kmc.game.api.*;
import nl.kmc.stats.service.StatisticsService;
import nl.kmc.tnttag.TNTTagPlugin;
import nl.kmc.tnttag.models.PlayerState;
import nl.kmc.tnttag.models.TagRules;
import org.bukkit.*;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

/**
 * TNT Tag V3 — individual battle-royale-style tag. 32 players, points feed the
 * KMC team total. Cinematic start, dynamic TNT holders with accelerating
 * beeping, powerups, chaos events, final-stage drama and a shrinking showdown.
 */
public final class TNTTagGameManagerV2 extends BaseGameManager {

    public enum MatchPhase { INITIALIZING, INTRODUCTION, TUTORIAL, COUNTDOWN, RUNNING, ENDING }

    private final TNTTagPlugin plugin;
    private final Map<UUID, PlayerState> players = new LinkedHashMap<>();
    private final List<BukkitTask> flowTasks = new ArrayList<>();

    private MatchPhase phase = MatchPhase.INITIALIZING;
    private int  eliminationCounter;
    private int  currentRound;
    private int  remainingRoundSeconds;
    private long clock;                    // game ticks played; stands still while the tournament is paused
    private int  tickCounter;              // drives the accelerating beep
    private int  nextRoundTntBonus;        // set by the Double Trouble chaos event
    private boolean showdown;              // Final Showdown (2 players)
    private String activeChaos;            // label of the active chaos event, or null

    private BukkitTask roundTimerTask, tickTask, hudTask, chaosTask;
    private BossBar bossBar;

    public TNTTagGameManagerV2(TNTTagPlugin plugin, GameRegistration reg, StatisticsService stats) {
        super(plugin, reg, stats);
        this.plugin = plugin;
    }

    public MatchPhase getPhase()          { return phase; }
    public boolean    isLive()            { return phase == MatchPhase.RUNNING && getState().isRunning(); }
    public Map<UUID, PlayerState> getPlayersMap() { return Collections.unmodifiableMap(players); }

    // ── INITIALIZING ──────────────────────────────────────────────────────────
    @Override
    protected void onPrepare() {
        phase = MatchPhase.INITIALIZING;
        players.clear();
        eliminationCounter = 0;
        currentRound = 0;
        clock = 0;
        nextRoundTntBonus = 0;
        showdown = false;
        activeChaos = null;
        cancelFlow();

        List<Location> spawns = plugin.getArenaManager().getArena().getSpawns();
        if (spawns.isEmpty()) { log.severe("[TNTTag] No spawns set — cannot start."); end(); return; }

        // + 45 s head-room for the arena flyover; beginRunning() lifts the freeze explicitly.
        int freezeTicks = Math.max(20, totalStartSeconds() * 20) + 45 * 20;
        List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());
        for (int i = 0; i < online.size(); i++) {
            Player p = online.get(i);
            GamePlayerUtil.safeTeleport(p, spawns.get(i % spawns.size()));
            GamePlayerUtil.resetPlayer(p);
            GamePlayerUtil.freezePlayer(p, freezeTicks);
            players.put(p.getUniqueId(), new PlayerState(p.getUniqueId(), p.getName()));
        }

        bossBar = Bukkit.createBossBar("§c§lTNT TAG", BarColor.RED, BarStyle.SOLID);
        Bukkit.getOnlinePlayers().forEach(bossBar::addPlayer);

        // The border is the shared particle ring (nl.kmc.game.api.ShrinkingBorderRing), full size to begin with.
        ring = null;
        ringBaseline = plugin.getArenaManager().getArena().getBorderRadius();
        var arena0 = plugin.getArenaManager().getArena();
        if (arena0.getCenter() != null && ringBaseline > 0) setRing(ringBaseline, ringBaseline, 0);
    }

    @Override protected void onCountdownStart() { /* presentation runs from onGameStart */ }

    // ── Presentation flow ─────────────────────────────────────────────────────
    @Override
    protected void onGameStart() {
        runStartFlow();
    }

    private void runStartFlow() {
        muteChat();   // chat stays closed while the game is explained (released in beginRound)
        cancelFlow();
        int intro = flowOn("introduction") ? seconds("intro-seconds", 5)    : 0;
        int tut   = flowOn("tutorial")     ? seconds("tutorial-seconds", 10) : 0;
        int cd    = flowOn("countdown")    ? seconds("countdown-seconds", 5) : 0;
        long t = 0;

        if (intro > 0) { schedule(t, this::showIntro); t += intro * 20L; }

        // Arena flyover (auto-generated orbit unless a route was recorded with /tag cam) before the tutorial.
        Location center = plugin.getArenaManager().getArena().getCenter();
        if (flowOn("flyover") && center != null) {
            final int tutF = tut, cdF = cd;
            schedule(t, () -> {
                boolean played = api.cinematics().playArenaFlyover(registration.getId(), online(), center,
                        plugin.getConfig().getDouble("start-sequence.flyover-radius", 25.0),
                        plugin.getConfig().getDouble("start-sequence.flyover-height", 0.0),
                        () -> hostSceneThenIntro(0, tutF, cdF, center));
                if (!played) hostSceneThenIntro(0, tutF, cdF, center);
            });
            return;
        }
        schedule(t, () -> hostSceneThenIntro(0, tut, cd, center));
    }

    private int sceneGen;

    /** The host presents the game in the arena first (when there is a host scene), then the tutorial and the countdown. */
    private void hostSceneThenIntro(long t, int tut, int cd, Location center) {
        final int gen = ++sceneGen;
        boolean scene = nl.kmc.game.api.HostArenaScene.play(registration.getId(), center, online(), () -> {
            if (gen != sceneGen || !getState().isRunning()) return;
            afterIntro(0, nl.kmc.game.api.HostArenaScene.replacesTutorial() ? 0 : tut, cd);
        });
        if (!scene) afterIntro(t, tut, cd);
    }

    private void afterIntro(long t, int tut, int cd) {
        if (tut > 0) {
            long base = t; schedule(t, () -> phase = MatchPhase.TUTORIAL);
            List<String> msgs = tutorialLines();
            long step = msgs.isEmpty() ? 0 : Math.max(20L, (tut * 20L) / msgs.size());
            for (int i = 0; i < msgs.size(); i++) { String m = msgs.get(i); schedule(base + i * step, () -> tellAll(m)); }
            t += tut * 20L;
        }
        if (cd > 0) {
            long base = t; schedule(t, () -> phase = MatchPhase.COUNTDOWN);
            for (int n = cd; n >= 1; n--) { int num = n; schedule(base + (cd - n) * 20L, () -> countdownTitle(num)); }
            t += cd * 20L;
        }
        schedule(t, this::beginRunning);
    }

    private void showIntro() {
        phase = MatchPhase.INTRODUCTION;
        for (Player p : online()) {
            p.sendTitle(api.tr(p.getUniqueId(), "tnt.intro.title"), api.tr(p.getUniqueId(), "tnt.intro.sub"), 8, 70, 12);
            p.getWorld().spawnParticle(Particle.LAVA, p.getLocation().add(0, 1, 0), 14, 0.4, 0.6, 0.4, 0);
            p.playSound(p.getLocation(), Sound.ENTITY_TNT_PRIMED, 1f, 0.8f);
        }
    }

    private void countdownTitle(int n) {
        for (Player p : online()) {
            p.sendTitle("§e§l" + n, api.tr(p.getUniqueId(), "tnt.countdown.sub"), 0, 22, 4);
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1.2f);
        }
    }

    private List<String> tutorialLines() {
        // Resolved per player when shown (see runStartFlow): keys tnt.tut.1 .. tnt.tut.5
        return List.of("tnt.tut.1", "tnt.tut.2", "tnt.tut.3", "tnt.tut.4", "tnt.tut.5");
    }

    private void beginRunning() {
        phase = MatchPhase.RUNNING;
        for (Player p : online()) {
            GamePlayerUtil.unfreezePlayer(p);
            p.sendTitle(api.tr(p.getUniqueId(), "tnt.go.title"), api.tr(p.getUniqueId(), "tnt.go.sub"), 0, 30, 10);
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.3f);
        }
        players.values().forEach(PlayerState::startSurvivalTimer);

        startRingTask();
        plugin.getPowerupManager().start();
        startHud();
        startChaosScheduler();
        beginRound();
    }

    // ── Rounds ────────────────────────────────────────────────────────────────
    // ── Custom border ring (same particle ring as SkyWars) ──

    private nl.kmc.game.api.ShrinkingBorderRing ring;
    private BukkitTask ringTask;
    private double ringBaseline;

    private double ringRadius() {
        return ring != null ? ring.getRadius() : plugin.getArenaManager().getArena().getBorderRadius();
    }

    /** (Re)creates the ring: it moves from {@code from} down to {@code to} over {@code seconds}. */
    private void setRing(double from, double to, double seconds) {
        Location c = plugin.getArenaManager().getArena().getCenter();
        if (c == null || c.getWorld() == null || from <= 0) return;
        double speed = seconds <= 0 ? 0 : Math.max(0, from - to) / seconds;
        double dmg = plugin.getConfig().getDouble("game.border-damage", 1.0);
        double buffer = plugin.getConfig().getDouble("game.border-buffer", 2.0);
        ring = new nl.kmc.game.api.ShrinkingBorderRing(c, from, Math.min(from, to), speed, dmg, buffer, Particle.FLAME);
    }

    /** Once a second: draws the ring, shrinks it a step and damages everyone outside it. */
    private void startRingTask() {
        if (ringTask != null) ringTask.cancel();
        ringTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (ring == null || !isLive()) return;
            List<Player> alive = new ArrayList<>();
            for (PlayerState ps : players.values()) {
                if (!ps.isAlive()) continue;
                Player p = Bukkit.getPlayer(ps.getUuid());
                if (p != null) alive.add(p);
            }
            ring.tick(alive);
        }, 20L, 20L);
    }

    private void beginRound() {
        unmuteChat();
        currentRound++;
        long alive = aliveCount();
        if (alive <= 1) { end(); return; }

        players.values().forEach(PlayerState::newRound);
        int count = tntCountFor(alive) + nextRoundTntBonus;
        nextRoundTntBonus = 0;

        List<PlayerState> pool = new ArrayList<>(players.values().stream().filter(PlayerState::isAlive).toList());
        Collections.shuffle(pool);
        for (int i = 0; i < Math.min(count, pool.size()); i++) {
            pool.get(i).receiveBomb(clock);
            pool.get(i).markReceivedTnt();
        }

        remainingRoundSeconds = roundDuration();
        tickCounter = 0;
        updateVisuals();
        tellAll("tnt.round", currentRound, count);
        online().forEach(p -> p.playSound(p.getLocation(), Sound.ENTITY_TNT_PRIMED, 0.7f, 1.2f));

        roundTimerTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (tournamentPaused()) return;
            remainingRoundSeconds--;
            updateBossBar();
            if (remainingRoundSeconds <= 0) explodeRound();
        }, 20L, 20L);

        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 2L, 2L);
    }

    private void explodeRound() {
        if (roundTimerTask != null) { roundTimerTask.cancel(); roundTimerTask = null; }
        if (tickTask       != null) { tickTask.cancel();       tickTask       = null; }

        List<PlayerState> holders = players.values().stream()
                .filter(ps -> ps.isAlive() && ps.isIt()).toList();
        final int placeBefore = (int) aliveCount();      // everybody who goes out in this explosion shares it
        for (PlayerState ps : holders) {
            ps.eliminate(eliminationCounter++);
            Player p = Bukkit.getPlayer(ps.getUuid());
            if (p != null) {
                p.getWorld().createExplosion(p.getLocation(), 0f, false, false);
                p.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, p.getLocation(), 1);
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1.4f, 1f);
                clearTnt(p);
                toSpectator(p);
                p.sendTitle(api.tr(p.getUniqueId(), "tnt.boom.title"), api.tr(p.getUniqueId(), "tnt.boom.sub"), 5, 40, 10);
            }
            tellAllPlaced("tnt.boom.chat", placeBefore, ps.getName());
        }

        players.values().stream().filter(PlayerState::isAlive).forEach(ps -> {
            ps.incrementRoundsSurvived();
            pay(ps.getUuid(), "blast");
            if (ps.bombsThisRound() == 0) pay(ps.getUuid(), "untouched");
            if (ps.bombsThisRound() >= 2) pay(ps.getUuid(), "twice");
        });
        if (aliveCount() == 1) players.values().stream().filter(PlayerState::isAlive).forEach(ps -> pay(ps.getUuid(), "last"));

        checkFinalStages();
        applyProgressiveShrink();

        if (aliveCount() <= 1) { end(); return; }
        long gap = Math.max(20L, plugin.getConfig().getInt("game.intermission-seconds", 4) * 20L);
        schedule(gap, this::beginRound);
    }

    // ── Per-tick: proximity transfer + beeping + visuals ──────────────────────
    private void tick() {
        if (tournamentPaused()) return;
        if (!isLive()) return;
        clock += 2;
        double range = plugin.getConfig().getDouble("game.tag-range", 1.6);
        var holders = players.values().stream().filter(ps -> ps.isAlive() && ps.isIt()).toList();

        for (PlayerState itPs : holders) {
            Player itP = Bukkit.getPlayer(itPs.getUuid());
            if (itP == null) continue;
            // Red aura around the bomb-carrier.
            itP.getWorld().spawnParticle(Particle.FLAME, itP.getLocation().add(0, 1, 0), 4, 0.3, 0.4, 0.3, 0);
            itP.getWorld().spawnParticle(Particle.DUST, itP.getLocation().add(0, 1.2, 0), 3,
                    0.3, 0.3, 0.3, new Particle.DustOptions(Color.RED, 1.4f));

            // Touching: the closest one who can take it now, and never through a wall.
            PlayerState other = TagRules.nearest(players.values().stream()
                    .filter(o -> TagRules.check(itPs, o, clock, holdTicks()) == TagRules.Result.OK || TagRules.check(itPs, o, clock, holdTicks()) == TagRules.Result.SHIELD).toList(),
                    o -> { Player op = Bukkit.getPlayer(o.getUuid());
                        return op == null || op.getWorld() != itP.getWorld() ? Double.MAX_VALUE : op.getLocation().distance(itP.getLocation()); }, range);
            Player o = other == null ? null : Bukkit.getPlayer(other.getUuid());
            if (o != null && itP.hasLineOfSight(o)) attemptTransfer(itPs.getUuid(), other.getUuid());
        }
        for (PlayerState ps : players.values()) {                 // protected: a white ring at the feet
            Player p = ps.isAlive() && ps.isImmune(clock) && tickCounter % 3 == 0 ? Bukkit.getPlayer(ps.getUuid()) : null;
            if (p != null) for (int i = 0; i < 6; i++)
                p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(Math.cos(i * Math.PI / 3) * 0.6, 0.1, Math.sin(i * Math.PI / 3) * 0.6), 1, 0, 0, 0, 0);
        }

        // Accelerating beep + actionbar warning for current holders.
        boolean beat = (tickCounter++ % beepIntervalTicks()) == 0;
        for (PlayerState itPs : holders) {
            Player p = Bukkit.getPlayer(itPs.getUuid());
            if (p == null) continue;
            p.sendActionBar(Component.text(api.tr(p.getUniqueId(), "tnt.hold", remainingRoundSeconds)));
            if (beat) p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, remainingRoundSeconds <= 3 ? 2f : 1.2f);
        }
    }

    /** Beep faster as the timer drops. */
    private int beepIntervalTicks() {
        if (remainingRoundSeconds <= 2)  return 1;
        if (remainingRoundSeconds <= 5)  return 2;
        if (remainingRoundSeconds <= 10) return 4;
        return 8;
    }

    private int holdTicks() { return (int) (plugin.getConfig().getLong("game.tag-cooldown-ms", 1000) / 50); }

    // ── Transfer ──────────────────────────────────────────────────────────────
    public void attemptTransfer(UUID from, UUID to) {
        if (!isLive()) return;
        PlayerState fromPs = players.get(from), toPs = players.get(to);
        TagRules.Result can = TagRules.check(fromPs, toPs, clock, holdTicks());
        if (can == TagRules.Result.INVALID) return;
        if (can == TagRules.Result.HOLD || can == TagRules.Result.IMMUNE) {      // tell why the hit does nothing
            Player f = Bukkit.getPlayer(from);
            if (f != null) {
                f.sendActionBar(Component.text(can == TagRules.Result.IMMUNE
                        ? api.tr(from, "tnt.immune-other", toPs.getName(), String.format(java.util.Locale.ROOT, "%.1f", (toPs.getImmuneUntil() - clock) / 20.0))
                        : api.tr(from, "tnt.hold-first")));
                f.playSound(f.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.7f);
            }
            return;
        }

        // Shield blocks one transfer.
        if (toPs.isShielded()) {
            toPs.setShielded(false);
            toPs.protect(clock + 20);                              // one touch takes one shield, not the bomb right after it
            Player tp = Bukkit.getPlayer(to);
            if (tp != null) { tp.sendTitle(api.tr(tp.getUniqueId(), "tnt.shield.blocked"), "", 0, 25, 5);
                tp.playSound(tp.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1f, 1.2f); }
            return;
        }

        int immune = TagRules.immunityTicks(plugin.getConfig().getDouble("game.immunity-seconds", 4), remainingRoundSeconds);
        fromPs.passBomb(clock, immune);
        toPs.receiveBomb(clock);
        fromPs.incrementTags();
        toPs.markReceivedTnt();

        statsService.recordObjective(from); // counts as a "tag" objective for stats

        int late = TagRules.clutchBonus(remainingRoundSeconds, plugin.getConfig().getInt("game.clutch-seconds", 3),
                api.points().worth(registration.getId(), "late"), api.points().worth(registration.getId(), "buzzer"));
        if (late > 0 && fromPs.payClutch()) {
            fromPs.incrementClutch();
            pay(from, remainingRoundSeconds <= 1 ? "buzzer" : "late");
            tellAll("tnt.clutch", fromPs.getName(), remainingRoundSeconds, late);
            Player fc = Bukkit.getPlayer(from);
            if (fc != null && remainingRoundSeconds <= 1) fireClutch(fc, nl.kmc.core.event.ClutchMomentEvent.ClutchType.LAST_SECOND_TAG,
                    fromPs.getName() + " passed the bomb in the final second!");
        }

        if (fromPs.payTag()) pay(from, "tag");

        updateVisuals();
        Player fp = Bukkit.getPlayer(from), tp = Bukkit.getPlayer(to);
        if (fp != null) { fp.sendTitle(api.tr(from, "tnt.safe.title"), api.tr(from, "tnt.safe.sub", String.format(java.util.Locale.ROOT, "%.0f", Math.ceil(immune / 20.0))), 4, 25, 4); fp.playSound(fp.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 1f, 1.6f); }
        if (tp != null) { tp.sendTitle(api.tr(to, "tnt.transferred.title"), api.tr(to, "tnt.transferred.sub"), 4, 26, 4); tp.playSound(tp.getLocation(), Sound.ENTITY_TNT_PRIMED, 1f, 1f); }
    }

    // ── Final stages ──────────────────────────────────────────────────────────
    private void checkFinalStages() {
        long alive = aliveCount();
        if (alive == 5) {
            players.values().stream().filter(PlayerState::isAlive).forEach(PlayerState::markFinalFive);
            announceStage("tnt.stage.five", Sound.UI_TOAST_CHALLENGE_COMPLETE);
        } else if (alive == 3) {
            announceStage("tnt.stage.three", Sound.UI_TOAST_CHALLENGE_COMPLETE);
        } else if (alive == 2) {
            showdown = true;
            announceStage("tnt.stage.showdown", Sound.ENTITY_ENDER_DRAGON_GROWL);
            plugin.getPowerupManager().setEnabled(false);
            shrinkBorder(plugin.getConfig().getInt("game.showdown-border-seconds", 25));
        }
    }

    /** keyBase.title / keyBase.sub, translated per player. */
    private void announceStage(String keyBase, Sound sound) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            String title = api.tr(id, keyBase + ".title"), sub = api.tr(id, keyBase + ".sub");
            p.sendMessage("§8§m                              ");
            p.sendMessage("  " + title + " §7— " + sub);
            p.sendMessage("§8§m                              ");
            p.sendTitle(title, sub, 8, 50, 12);
            p.playSound(p.getLocation(), sound, 1f, 1f);
        }
    }

    /** An elimination message with the place the player gets: "(36)". */
    private void tellAllPlaced(String key, int place, Object... args) {
        for (Player p : Bukkit.getOnlinePlayers())
            p.sendMessage(api.tr(p.getUniqueId(), key, args) + nl.kmc.game.api.GamePlayerUtil.placeTag(place));
    }

    private void tellAll(String key, Object... args) {
        for (Player p : Bukkit.getOnlinePlayers()) p.sendMessage(api.tr(p.getUniqueId(), key, args));
    }

    // ── Chaos events ──────────────────────────────────────────────────────────
    private void startChaosScheduler() {
        if (!plugin.getConfig().getBoolean("chaos.enabled", true)) return;
        int min = plugin.getConfig().getInt("chaos.min-interval-seconds", 60);
        int max = plugin.getConfig().getInt("chaos.max-interval-seconds", 90);
        scheduleNextChaos(min, max);
    }

    private void scheduleNextChaos(int min, int max) {
        long delay = (min + new Random().nextInt(Math.max(1, max - min + 1))) * 20L;
        chaosTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (isLive() && !showdown && aliveCount() > 3) triggerChaos();
            scheduleNextChaos(min, max);
        }, delay);
    }

    public static final List<String> CHAOS_EVENTS = List.of("LOW_GRAVITY", "SPEED_FRENZY", "DARKNESS", "TRACKER_FAILURE",
            "DOUBLE_TROUBLE", "TELEPORT_MADNESS", "SHRINKING_ARENA");

    /** Starts a chaos event right now (/tnttag chaos <event>). @return a message for the admin */
    public String forceChaos(String name) {
        if (!isLive()) return "§cEr is geen ronde bezig.";
        String ev = name == null ? "" : name.toUpperCase(java.util.Locale.ROOT);
        if (!CHAOS_EVENTS.contains(ev)) return "§cOnbekend event. Kies uit: " + String.join(", ", CHAOS_EVENTS).toLowerCase(java.util.Locale.ROOT);
        var arena = plugin.getArenaManager().getArena();
        if (ev.equals("SHRINKING_ARENA") && (arena.getCenter() == null || arena.getBorderRadius() <= 0))
            return "§cShrinking Arena heeft een midden en een border nodig (/tnttag setcenter en setborder).";
        triggerChaos(ev);
        return "§aChaos-event §e" + ev + "§a gestart.";
    }

    private void triggerChaos() { triggerChaos(null); }

    private void triggerChaos(String forced) {
        List<String> pool = new ArrayList<>(List.of(
                "LOW_GRAVITY", "SPEED_FRENZY", "DARKNESS", "TRACKER_FAILURE", "DOUBLE_TROUBLE", "TELEPORT_MADNESS"));
        var arena = plugin.getArenaManager().getArena();
        boolean canBorder = arena.getCenter() != null && arena.getBorderRadius() > 0;
        if (canBorder) pool.add("SHRINKING_ARENA");

        String ev = forced != null ? forced : pool.get(new Random().nextInt(pool.size()));
        announceChaos(ev);
        activeChaos = ev;

        switch (ev) {
            case "LOW_GRAVITY" -> applyAll("jump_boost", 2, 20 * 20);
            case "SPEED_FRENZY" -> applyAll("speed", 1, 20 * 20);
            case "DARKNESS" -> applyAll("darkness", 0, 20 * 20);
            case "TRACKER_FAILURE" -> trackerFailure(15);
            case "DOUBLE_TROUBLE" -> { addBombs(); tellAll("tnt.chaos.double-note"); }
            case "TELEPORT_MADNESS" -> teleportMadness(15);
            case "SHRINKING_ARENA" -> chaosShrink();
        }
        schedule(20 * 20L, () -> {
            activeChaos = null;
            if (isLive()) players.values().stream().filter(PlayerState::isAlive).forEach(ps -> pay(ps.getUuid(), "event"));
        });
    }

    /**
     * Double Trouble, right now: the bombs double (at least two more), given to players who do not hold one.
     * At least one player always stays without a bomb, so the round can still be survived.
     */
    private void addBombs() {
        List<PlayerState> holders = players.values().stream().filter(ps -> ps.isAlive() && ps.isIt()).toList();
        List<PlayerState> free = new ArrayList<>(players.values().stream()
                .filter(ps -> ps.isAlive() && !ps.isIt()).toList());
        Collections.shuffle(free);
        int extra = Math.min(Math.max(2, holders.size()), Math.max(0, free.size() - 1));
        for (int i = 0; i < extra; i++) {
            PlayerState ps = free.get(i);
            ps.receiveBomb(clock);
            ps.markReceivedTnt();
            Player p = Bukkit.getPlayer(ps.getUuid());
            if (p != null) p.playSound(p.getLocation(), Sound.ENTITY_TNT_PRIMED, 1f, 0.8f);
        }
        updateVisuals();
    }

    /** Temporary border squeeze for ~20s, then it opens back up. */
    private void chaosShrink() {
        var arena = plugin.getArenaManager().getArena();
        Location c = arena.getCenter();
        double r = arena.getBorderRadius();
        if (c == null || c.getWorld() == null || r <= 0) return;
        final double before = ringRadius();
        setRing(before, Math.max(12, r * 0.5), 8);                // squeeze in
        Bukkit.getScheduler().runTaskLater(plugin, () -> {        // open back up
            if (isLive() && !showdown) setRing(before, before, 0);
        }, 20 * 20L);
    }

    private void announceChaos(String ev) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            String label = api.tr(id, "tnt.chaos." + ev.toLowerCase());
            String title = api.tr(id, "tnt.chaos.title");
            p.sendMessage("§8§m                              ");
            p.sendMessage("  " + title + " §7— " + label);
            p.sendMessage("§8§m                              ");
            p.sendTitle(title, label, 8, 50, 12);
            p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 1f, 1f);
        }
    }

    private String chaosLabel(String ev) {
        return switch (ev) {
            case "LOW_GRAVITY" -> "Low Gravity";
            case "SPEED_FRENZY" -> "Speed Frenzy";
            case "DARKNESS" -> "Darkness";
            case "TRACKER_FAILURE" -> "Tracker Failure";
            case "DOUBLE_TROUBLE" -> "Double Trouble";
            case "TELEPORT_MADNESS" -> "Teleport Madness";
            case "SHRINKING_ARENA" -> "Shrinking Arena";
            default -> ev;
        };
    }

    private void trackerFailure(int seconds) {
        PotionEffectType glow = effect("glowing");
        players.values().stream().filter(PlayerState::isIt).forEach(ps -> {
            Player p = Bukkit.getPlayer(ps.getUuid());
            if (p == null) return;
            if (glow != null) p.removePotionEffect(glow);
            clearTnt(p);
        });
        schedule(seconds * 20L, this::updateVisuals);
    }

    private void teleportMadness(int seconds) {
        var spawns = plugin.getArenaManager().getArena().getSpawns();
        if (spawns.isEmpty()) return;
        Random r = new Random();
        for (int t = 0; t < seconds; t += 3) {
            schedule(t * 20L, () -> players.values().stream().filter(PlayerState::isAlive).forEach(ps -> {
                Player p = Bukkit.getPlayer(ps.getUuid());
                if (p != null) { p.teleport(spawns.get(r.nextInt(spawns.size())));
                    p.getWorld().spawnParticle(Particle.PORTAL, p.getLocation(), 30, 0.4, 1, 0.4, 0.1); }
            }));
        }
    }

    private void applyAll(String effect, int amp, int durTicks) {
        PotionEffectType type = effect(effect);
        if (type == null) return;
        players.values().stream().filter(PlayerState::isAlive).forEach(ps -> {
            Player p = Bukkit.getPlayer(ps.getUuid());
            if (p != null) p.addPotionEffect(new PotionEffect(type, durTicks, amp, true, false, false));
        });
    }

    // ── Border ────────────────────────────────────────────────────────────────

    /**
     * Permanently shrinks the arena a little after every round (exponential
     * decay: each round applies the same percentage to whatever's left), so
     * the map genuinely tightens as the match goes on — distinct from the
     * temporary chaos-event squeeze (which reopens) and the showdown's own
     * dedicated full shrink (which this defers to once it kicks in).
     */
    private void applyProgressiveShrink() {
        if (showdown) return;
        var arena = plugin.getArenaManager().getArena();
        Location c = arena.getCenter();
        double baseRadius = arena.getBorderRadius();
        if (c == null || c.getWorld() == null || baseRadius <= 0) return;

        double shrinkPercent = plugin.getConfig().getDouble("game.progressive-shrink-percent", 0.08);
        if (shrinkPercent <= 0) return;
        double minRadius = plugin.getConfig().getDouble("game.progressive-shrink-min-radius", 12);

        double target = Math.max(minRadius, baseRadius * Math.pow(1 - shrinkPercent, currentRound));
        long shrinkSeconds = Math.max(5, plugin.getConfig().getInt("game.intermission-seconds", 4) + 2);
        setRing(ringRadius(), target, shrinkSeconds);
    }

    private void shrinkBorder(int seconds) {
        var arena = plugin.getArenaManager().getArena();
        Location c = arena.getCenter();
        double r = arena.getBorderRadius();
        if (c == null || c.getWorld() == null || r <= 0) return;
        setRing(ringRadius(), Math.max(8, r * 0.25), seconds);
    }

    // ── Spectator / global HUD ────────────────────────────────────────────────
    private void startHud() {
        hudTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!isLive() || tournamentPaused()) return;
            long alive = aliveCount();
            long tnt   = players.values().stream().filter(ps -> ps.isAlive() && ps.isIt()).count();
            String chaosKey = activeChaos;
            String hudKey = "tnt.hud";
            // Spectators (and the dead) see the live HUD; live holders get their own warning.
            for (Player p : Bukkit.getOnlinePlayers()) {
                PlayerState ps = players.get(p.getUniqueId());
                if (ps != null && ps.isAlive() && ps.isIt()) continue; // holders have the bomb warning
                if (ps != null && ps.isAlive() && ps.isImmune(clock)) {
                    p.sendActionBar(Component.text(api.tr(p.getUniqueId(), "tnt.immune", String.format(java.util.Locale.ROOT, "%.1f", (ps.getImmuneUntil() - clock) / 20.0))));
                    continue;
                }
                String chaos = chaosKey != null
                        ? " §8| §5" + api.tr(p.getUniqueId(), "tnt.chaos." + chaosKey.toLowerCase()) : "";
                p.sendActionBar(Component.text(api.tr(p.getUniqueId(), hudKey, alive, tnt, currentRound) + chaos));
            }
        }, 10L, 10L);
    }

    // ── Visuals ───────────────────────────────────────────────────────────────
    private void updateVisuals() {
        PotionEffectType glow = effect("glowing");
        boolean useGlow   = plugin.getConfig().getBoolean("game.glowing", true);
        boolean useHelmet = plugin.getConfig().getBoolean("game.tnt-helmet", true);
        players.values().forEach(ps -> {
            Player p = Bukkit.getPlayer(ps.getUuid());
            if (p == null) return;
            if (glow != null) p.removePotionEffect(glow);
            if (ps.isIt()) {
                if (useGlow && glow != null) p.addPotionEffect(new PotionEffect(glow, Integer.MAX_VALUE, 0, true, false, true));
                if (useHelmet) p.getInventory().setHelmet(new org.bukkit.inventory.ItemStack(Material.TNT));
            } else {
                clearTnt(p);
            }
        });
    }

    private void clearTnt(Player p) {
        var helm = p.getInventory().getHelmet();
        if (helm != null && helm.getType() == Material.TNT) p.getInventory().setHelmet(null);
    }

    private void toSpectator(Player p) {
        nl.kmc.core.Ghosts.apply(p);
        p.getInventory().clear();
        p.getActivePotionEffects().forEach(e -> p.removePotionEffect(e.getType()));
        Location spec = plugin.getArenaManager().getArena().getSpectatorSpawn();
        if (spec != null) p.teleport(spec);
    }

    private void updateBossBar() {
        if (bossBar == null) return;
        long alive = aliveCount();
        long tnt   = players.values().stream().filter(ps -> ps.isAlive() && ps.isIt()).count();
        bossBar.setProgress(Math.max(0, Math.min(1, remainingRoundSeconds / (double) Math.max(1, roundDuration()))));
        bossBar.setColor(remainingRoundSeconds <= 5 ? BarColor.YELLOW : BarColor.RED);
        bossBar.setTitle("§c§lTNT TAG §8| §7R §e" + currentRound + " §8| §c" + tnt + "💣 §8| §a"
                + alive + " §8| §e" + remainingRoundSeconds + "s");
    }

    // ── End ───────────────────────────────────────────────────────────────────
    @Override
    protected void onGameEnd() {
        phase = MatchPhase.ENDING;
        cancelFlow();
        cancelAll();
        if (bossBar != null) { bossBar.removeAll(); bossBar = null; }
        plugin.getPowerupManager().stop();
        if (ringTask != null) { ringTask.cancel(); ringTask = null; }
        ring = null;

        List<PlayerState> ranked = new ArrayList<>(players.values());
        ranked.sort((a, b) -> {
            if (a.isAlive() != b.isAlive()) return a.isAlive() ? -1 : 1;
            if (a.getEliminatedAtRound() != b.getEliminatedAtRound())
                return Integer.compare(b.getEliminatedAtRound(), a.getEliminatedAtRound());
            return Integer.compare(b.getTagsLanded(), a.getTagsLanded());
        });

        List<UUID> finishOrder = new ArrayList<>();
        String winnerDesc = ranked.isEmpty() ? "No winner" : ranked.get(0).getName();
        UUID mvpUuid = null; String mvpName = null; int topRounds = -1;

        for (int i = 0; i < ranked.size(); i++) {
            PlayerState ps = ranked.get(i);
            finishOrder.add(ps.getUuid());
            api.games().recordGameParticipation(ps.getUuid(), ps.getName(), registration.getId(), i == 0);
            if (ps.getRoundsSurvived() > topRounds) { topRounds = ps.getRoundsSurvived(); mvpUuid = ps.getUuid(); mvpName = ps.getName(); }
        }

        // Push survival time to the stats platform for every player.
        for (PlayerState ps : players.values())
            statsService.recordSurvivalSeconds(ps.getUuid(), ps.liveSurvivalMs() / 1000);

        // Clutch moments for the winner.
        if (!ranked.isEmpty()) {
            PlayerState w = ranked.get(0);
            Player wp = Bukkit.getPlayer(w.getUuid());
            if (wp != null) {
                fireClutch(wp, nl.kmc.core.event.ClutchMomentEvent.ClutchType.LAST_SURVIVOR,
                        w.getName() + " is the last one standing!");
                if (!w.hasEverReceivedTnt()) {
                    tellAll("tnt.untouchable", winnerDesc);
                    fireClutch(wp, nl.kmc.core.event.ClutchMomentEvent.ClutchType.PERFECT_GAME,
                            w.getName() + " won TNT Tag untouched!");
                }
            }
        }

        returnToLobby();
        players.clear();
        fireResult(winnerDesc, mvpUuid, mvpName, finishOrder);
    }

    @Override
    protected PlayerGameState capturePlayerState(Player player) {
        PlayerGameState s = new PlayerGameState();
        s.inventory = player.getInventory().getContents().clone();
        s.armor     = player.getInventory().getArmorContents().clone();
        s.health    = player.getHealth();
        s.maxHealth = 20;
        s.location  = player.getLocation();
        s.effects   = new ArrayList<>(player.getActivePotionEffects());
        return s;
    }

    @Override
    protected void restorePlayerState(Player player, PlayerGameState snapshot) {
        player.teleport(snapshot.location);
        player.getInventory().setContents(snapshot.inventory);
        player.getInventory().setArmorContents(snapshot.armor);
        player.setHealth(Math.min(snapshot.health, snapshot.maxHealth));
        snapshot.effects.forEach(player::addPotionEffect);
    }

    @Override
    protected java.util.List<String> getScoreboardLines(Player viewer) {
        if (!isLive()) return defaultScoreboardLines(viewer);
        UUID id = viewer.getUniqueId();
        List<String> l = new ArrayList<>();
        l.add(api.tr(id, "sb.tnttag.round", currentRound));
        l.add(api.tr(id, "sb.tnttag.time", Math.max(0, remainingRoundSeconds)));
        l.add(api.tr(id, "sb.common.players-left", aliveCount()));
        if (activeChaos != null) { l.add(""); l.add("§5§l" + api.tr(id, "tnt.chaos." + activeChaos.toLowerCase())); }
        PlayerState me = players.get(id);
        if (me != null) {
            l.add("");
            if (!me.isAlive())   l.add(api.tr(id, "sb.tnttag.out"));
            else if (me.isIt())  l.add(api.tr(id, "sb.tnttag.it"));
            else                 l.add(api.tr(id, "sb.tnttag.safe"));
        }
        return l;
    }

    /** Border / void elimination (used by the ring damage in TagListener). */
    public void eliminateEnvironmental(Player p) {
        PlayerState ps = players.get(p.getUniqueId());
        if (ps == null || !ps.isAlive()) return;
        final int place = (int) aliveCount();
        ps.eliminate(eliminationCounter++);
        clearTnt(p);
        toSpectator(p);
        tellAllPlaced("tnt.out.border", place, ps.getName());
        updateVisuals();
        updateBossBar();
        if (aliveCount() <= 1) end();
    }

    /** Tagging is a player-hits-player event handled by TagListener (which cancels the real damage itself). */
    @Override protected boolean handlesPlayerPvp() { return true; }

    @Override
    protected ArenaValidator getArenaValidator() {
        return new ArenaValidator() {
            @Override public String getGameName() { return "TNT Tag"; }
            @Override public ValidationResult validate() {
                ValidationResult r = new ValidationResult();
                var a = plugin.getArenaManager().getArena();
                if (!a.isReady()) r.addError("TNT Tag arena not ready: " + a.getReadinessReport());
                if (a.getCenter() == null || a.getBorderRadius() <= 0)
                    r.addWarning("No centre/border set — Final Showdown & border chaos events disabled.");
                if (a.getSpectatorSpawn() == null) r.addWarning("No spectator spawn set.");
                if (a.getPowerupSpawns().isEmpty()) r.addWarning("No powerup spots set — powerups disabled.");
                return r;
            }
        };
    }

    // ── Helpers ───────────────────────────────────────────────────────────────
    private int tntCountFor(long alive) {
        if (showdown || alive <= 4) return 1;
        if (alive <= 7) return 1;
        return Math.max(1, plugin.getConfig().getInt("game.tnt-holders-base", 2));
    }

    private int roundDuration() {
        if (showdown) return plugin.getConfig().getInt("game.showdown-round-seconds", 15);
        List<Integer> timers = plugin.getConfig().getIntegerList("game.round-timers");
        if (timers == null || timers.isEmpty()) timers = List.of(30, 28, 26, 24, 20);
        return timers.get(Math.min(currentRound - 1 < 0 ? 0 : currentRound - 1, timers.size() - 1));
    }

    /** Fires a KMC clutch moment (the stats/achievement engine reacts to it). */
    private void fireClutch(Player p, nl.kmc.core.event.ClutchMomentEvent.ClutchType type, String desc) {
        try { Bukkit.getPluginManager().callEvent(
                new nl.kmc.core.event.ClutchMomentEvent(p, type, desc, registration.getId())); }
        catch (Throwable t) { log.warning("clutch event failed: " + t); }
        api.games().recordHighlight(p.getUniqueId(), "clutch", 1, registration.getId());
    }

    private long aliveCount() { return players.values().stream().filter(PlayerState::isAlive).count(); }
    private List<Player> online() {
        List<Player> out = new ArrayList<>();
        for (UUID id : players.keySet()) { Player p = Bukkit.getPlayer(id); if (p != null) out.add(p); }
        return out;
    }

    private boolean flowOn(String key) {
        if (!"countdown".equals(key) && nl.kmc.core.Series.later(registration.getId())) return false;       // round 2 and 3: only the countdown
        return plugin.getConfig().getBoolean("start-flow." + key, true);
    }
    private int seconds(String key, int def) { return Math.max(0, plugin.getConfig().getInt("start-sequence." + key, def)); }
    private int totalStartSeconds() {
        int t = 0;
        if (flowOn("introduction")) t += seconds("intro-seconds", 5);
        if (flowOn("tutorial"))     t += seconds("tutorial-seconds", 10);
        if (flowOn("countdown"))    t += seconds("countdown-seconds", 5);
        return Math.max(1, t);
    }

    private void schedule(long delay, Runnable r) {
        flowTasks.add(Bukkit.getScheduler().runTaskLater(plugin, () -> { if (getState().isRunning()) r.run(); }, Math.max(0, delay)));
    }
    private void cancelFlow() { sceneGen++; nl.kmc.game.api.HostArenaScene.cancel(registration.getId()); flowTasks.forEach(t -> { if (t != null) t.cancel(); }); flowTasks.clear(); }
    private void cancelAll() {
        if (roundTimerTask != null) { roundTimerTask.cancel(); roundTimerTask = null; }
        if (tickTask       != null) { tickTask.cancel();       tickTask       = null; }
        if (hudTask        != null) { hudTask.cancel();        hudTask        = null; }
        if (chaosTask      != null) { chaosTask.cancel();      chaosTask      = null; }
    }

    private void returnToLobby() {
        Location lobby = plugin.getKmcCore().getArenaManager().getLobby();
        for (UUID id : players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            GamePlayerUtil.resetPlayer(p);
            nl.kmc.game.api.GamePlayerUtil.teleportToLobby(p, lobby);
        }
    }

    private static PotionEffectType effect(String name) {
        try { return io.papermc.paper.registry.RegistryAccess.registryAccess()
                .getRegistry(io.papermc.paper.registry.RegistryKey.MOB_EFFECT)
                .get(NamespacedKey.minecraft(name)); }
        catch (Throwable t) { return null; }
    }
}
