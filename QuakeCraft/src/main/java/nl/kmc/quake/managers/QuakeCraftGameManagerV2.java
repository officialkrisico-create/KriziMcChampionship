package nl.kmc.quake.managers;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.game.api.*;
import nl.kmc.game.api.GamePlayerUtil;
import nl.kmc.quake.QuakeCraftPlugin;
import nl.kmc.quake.models.PlayerState;
import nl.kmc.quake.models.RoundPlan.Rule;
import nl.kmc.quake.models.RoundPlan.Variant;
import nl.kmc.quake.util.TeamUtil;
import nl.kmc.quake.util.WeaponFactory;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.*;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;

import java.util.*;

/**
 * V2 QuakeCraft manager — railgun FPS, first to kill-target or highest kills wins.
 *
 * <p>No elimination: players respawn after death. Team-friendly-fire configurable.
 * Points per kill, killstreak bonuses, and revenge bonuses all apply.
 */
public final class QuakeCraftGameManagerV2 extends BaseGameManager {

    private final QuakeCraftPlugin plugin;

    private final Map<UUID, PlayerState> players    = new LinkedHashMap<>();
    private final Map<UUID, UUID>        lastKilledBy = new HashMap<>();
    private final Map<UUID, Long>        lastKilledAt = new HashMap<>();

    private BukkitTask gameTimerTask;
    private BossBar    bossBar;
    private int        remainingSeconds;

    // ── Rounds: a match is several rounds; the winner is who has the most kills over all of them ─────────
    private int round = 1;
    private int breakLeft;
    /** Kills a player had when the current round began (round kills = kills - this). */
    private final Map<UUID, Integer> roundBase = new HashMap<>();

    private int rounds() { return Math.max(1, plugin.getConfig().getInt("game.rounds", 3)); }

    private int roundSeconds() {
        return rounds() > 1 ? plugin.getConfig().getInt("game.round-duration-seconds", 180)
                            : plugin.getConfig().getInt("game.max-duration-seconds", 600);
    }

    private int roundKills(PlayerState ps) { return ps.getKills() - roundBase.getOrDefault(ps.getUuid(), 0); }

    private World   arenaWorld;
    private boolean arenaWorldPreviousPvp;
    private long    arenaWorldPreviousTime;
    private org.bukkit.scheduler.BukkitTask nightTask;

    /**
     * QuakeCraft match-start state machine, layered on top of the generic
     * {@link BaseGameManager} lifecycle. Combat / scoring / abilities only go
     * live in {@link MatchPhase#RUNNING}. The presentation phases (intro,
     * tutorial, countdown) are config-driven and designed to be reused by
     * future KMC minigames that want a cinematic start.
     */
    public enum MatchPhase { INITIALIZING, INTRODUCTION, TUTORIAL, COUNTDOWN, RUNNING, ROUND_BREAK, ENDING, POST_GAME }

    private MatchPhase phase = MatchPhase.INITIALIZING;

    /** Resolved at INITIALIZING: KMC team id → that team's home spawn for this match. */
    private final Map<String, Location> teamSpawns     = new HashMap<>();
    /** Scheduled start-flow tasks, cancelled if the match aborts early. */
    private final List<BukkitTask>      startFlowTasks = new ArrayList<>();

    public MatchPhase getPhase()        { return phase; }
    /** True only once the match is live — gates every weapon, gadget and the hit handler. */
    /** Combat is on and the tournament is not paused. */
    public boolean    isPlaying() { return isCombatEnabled() && !tournamentPaused(); }
    public boolean    isCombatEnabled() { return phase == MatchPhase.RUNNING && getState().isRunning(); }

    public QuakeCraftGameManagerV2(QuakeCraftPlugin plugin, GameRegistration reg, StatisticsService stats) {
        super(plugin, reg, stats);
        this.plugin = plugin;
    }

    // ── INITIALIZING ────────────────────────────────────────────────────────
    /** Hit-scan shooter: nobody should be readable (or targetable) by the floating nametag. */
    @Override protected boolean respawnsQuickly() { return true; }
    @Override protected boolean hidesNametags() { return true; }

    @Override
    protected void onPrepare() {
        phase = MatchPhase.INITIALIZING;
        players.clear();
        lastKilledBy.clear();
        lastKilledAt.clear();
        teamSpawns.clear();
        cancelStartFlow();

        // Players stay frozen for the entire presentation (intro+tutorial+countdown).
        // + 45 s head-room for the arena flyover; beginRunning() lifts the freeze explicitly.
        int freezeTicks = Math.max(20, totalStartSeconds() * 20) + 45 * 20;
        PotionEffectType jumpType = effect("jump_boost");

        assignTeamSpawns();
        for (Player p : Bukkit.getOnlinePlayers()) {
            players.put(p.getUniqueId(), new PlayerState(p.getUniqueId(), p.getName()));
            p.teleport(teamSpawnFor(p));
            GamePlayerUtil.resetPlayer(p);
            GamePlayerUtil.freezePlayer(p, freezeTicks);
            GamePlayerUtil.freezeJump(p, freezeTicks);
        }

        bossBar = Bukkit.createBossBar(ChatColor.RED + "" + ChatColor.BOLD + "QuakeCraft",
                BarColor.RED, BarStyle.SOLID);
        Bukkit.getOnlinePlayers().forEach(bossBar::addPlayer);
    }

    @Override
    protected void onCountdownStart() {
        // The QuakeCraft presentation (intro/tutorial/countdown) is driven from
        // onGameStart instead, so the generic base countdown stays out of the way.
    }

    // ── Start-flow entry point (base lifecycle has reached ACTIVE) ────────────
    @Override
    protected void onGameStart() {
        round = 1;
        roundBase.clear();
        remainingSeconds = roundSeconds();
        arenaWorld = plugin.getArenaManager().getArenaWorld();
        if (arenaWorld != null) {
            arenaWorldPreviousPvp = arenaWorld.getPVP();      // vanilla PvP stays as it is: only the weapons kill
            applyNight(arenaWorld);
        }
        runStartFlow();
    }

    /** The darkest part of the night, frozen there for the whole match (game.fixed-time, -1 = leave the time alone). */
    private void applyNight(World w) {
        long t = plugin.getConfig().getLong("game.fixed-time", 18000L);
        if (t < 0) return;
        arenaWorldPreviousTime = w.getTime();
        w.setTime(t);
        // Held in place by re-setting the time (no game rule: those differ per server version).
        nightTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> w.setTime(t), 20L, 20L);
    }

    private void restoreTime(World w) {
        if (nightTask == null) return;
        nightTask.cancel();
        nightTask = null;
        w.setTime(arenaWorldPreviousTime);
    }

    // ── RUNNING — combat goes live ────────────────────────────────────────────
    private void beginRunning() {
        unmuteChat();
        phase = MatchPhase.RUNNING;

        PotionEffectType jumpType = effect("jump_boost");
        for (UUID uuid : players.keySet()) {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null) continue;
            GamePlayerUtil.unfreezePlayer(p);
            GamePlayerUtil.unfreezeJump(p);
            giveBaseLoadout(p);
            p.sendTitle(ChatColor.GREEN + "" + ChatColor.BOLD + "GO!",
                    api.tr(p.getUniqueId(), "qc.go-sub"), 0, 40, 10);
        }
        nl.kmc.quake.util.Sfx.playGlobal(plugin, "match.start", Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
        openShow();

        if (bossBar != null) { bossBar.setColor(BarColor.GREEN); }
        updateBossBar();

        gameTimerTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (tournamentPaused()) return;
            if (phase == MatchPhase.ROUND_BREAK) {                       // between two rounds
                if (--breakLeft <= 0) startNextRound();
                else updateBossBar();
                return;
            }
            remainingSeconds--;
            updateBossBar();
            ensureBaseSpeed();
            showSecond();
            boolean last = round >= rounds();
            if (remainingSeconds <= 0) { if (!last) endRound(); else if (!tryOvertime()) end(); return; }
            if (checkKillTargetReached()) { if (last) end(); else endRound(); }
        }, 20L, 20L);

        if (plugin.getConfig().getBoolean("powerup-spawning.enabled", true)) {
            plugin.getPowerupSpawner().start();
        }
        plugin.getMineManager().start();
        plugin.getDecoyManager().start();
    }

    // ── Per-game sidebar scoreboard ───────────────────────────────────────────

    @Override
    protected String getScoreboardTitle() { return "§c§lQUAKECRAFT"; }

    @Override
    protected List<String> getScoreboardLines(Player viewer) {
        java.util.UUID id = viewer.getUniqueId();
        List<String> l = new ArrayList<>();
        int killTarget = plugin.getConfig().getInt("game.kill-target", 25);

        if (phase == MatchPhase.ROUND_BREAK) {
            l.add(api.tr(id, "sb.quake.round", round, rounds()));
            l.add(api.tr(id, "sb.quake.break", breakLeft));
            return l;
        }
        if (phase != MatchPhase.RUNNING) {
            l.add(api.tr(id, "sb.quake.starting"));
            l.add(api.tr(id, "sb.quake.first-to", killTarget));
            return l;
        }

        if (rounds() > 1) l.add(api.tr(id, "sb.quake.round", round, rounds()));
        if (variant != Variant.NONE) l.add(api.tr(id, "qc.variant." + low(variant) + ".title"));
        if (rule != null) l.add(api.tr(id, "qc.rule." + low(rule) + ".title"));
        l.add(api.tr(id, "sb.quake.time", String.format("%02d:%02d", remainingSeconds / 60, remainingSeconds % 60)));
        l.add(api.tr(id, "sb.quake.first-to", killTarget));
        l.add("");
        l.add(api.tr(id, "sb.quake.top"));
        List<PlayerState> ranked = new ArrayList<>(players.values());
        ranked.sort((a, b) -> b.getKills() - a.getKills());
        for (int i = 0; i < Math.min(5, ranked.size()); i++) {
            PlayerState ps = ranked.get(i);
            boolean you = ps.getUuid().equals(id);
            l.add(" §7" + (i + 1) + ". " + (you ? "§a" : "§f") + ps.getName() + " §8- §c" + ps.getKills());
        }

        PlayerState me = players.get(id);
        if (me != null) {
            l.add("");
            l.add(api.tr(id, "sb.quake.kd", me.getKills(), me.getDeaths()));
            if (me.getCurrentStreak() > 1) l.add(api.tr(id, "sb.quake.streak", me.getCurrentStreak()));
        }
        return l;
    }

    // ── Start-flow orchestration ──────────────────────────────────────────────

    /** Chains INTRODUCTION → TUTORIAL → COUNTDOWN → RUNNING as scheduled tasks. */
    private void runStartFlow() {
        muteChat();   // chat stays closed while the game is explained (released in beginRunning)
        cancelStartFlow();
        int introSec = flowEnabled("introduction") ? startSeconds("intro-seconds", 5)  : 0;
        int tutSec   = flowEnabled("tutorial")     ? startSeconds("tutorial-seconds", 10) : 0;
        int cdSec    = flowEnabled("countdown")    ? startSeconds("countdown-seconds", 5)  : 0;

        long t = 0;
        if (introSec > 0) { schedule(t, this::showIntroduction); t += introSec * 20L; }

        // Arena flyover (auto-generated orbit around the spawn spread unless a route was recorded with /qc cam).
        Location center = arenaCenter();
        if (flowEnabled("flyover") && center != null) {
            final int tutF = tutSec, cdF = cdSec;
            schedule(t, () -> {
                boolean played = api.cinematics().playArenaFlyover(registration.getId(),
                        new java.util.ArrayList<>(participants()), center,
                        plugin.getConfig().getDouble("start-sequence.flyover-radius", 30.0),
                        plugin.getConfig().getDouble("start-sequence.flyover-height", 0.0),
                        () -> hostSceneThenIntro(0, tutF, cdF, center));
                if (!played) hostSceneThenIntro(0, tutF, cdF, center);
            });
            return;
        }
        schedule(t, () -> hostSceneThenIntro(0, tutSec, cdSec, center));
    }

    private int sceneGen;

    /** The host presents the game in the arena first (when there is a host scene), then the tutorial and the countdown. */
    private void hostSceneThenIntro(long t, int tutSec, int cdSec, Location center) {
        final int gen = ++sceneGen;
        boolean scene = nl.kmc.game.api.HostArenaScene.play(registration.getId(), center, participants(), () -> {
            if (gen != sceneGen || !getState().isRunning()) return;
            afterIntro(0, nl.kmc.game.api.HostArenaScene.replacesTutorial() ? 0 : tutSec, cdSec);
        });
        if (!scene) afterIntro(t, tutSec, cdSec);
    }

    /** Average of the arena's spawn points (the middle of the playing field), or null without spawns. */
    private Location arenaCenter() {
        var spawns = plugin.getArenaManager().getSpawns();
        if (spawns.isEmpty() || spawns.get(0).getWorld() == null) return null;
        double x = 0, y = 0, z = 0;
        for (Location l : spawns) { x += l.getX(); y += l.getY(); z += l.getZ(); }
        return new Location(spawns.get(0).getWorld(), x / spawns.size(), y / spawns.size(), z / spawns.size());
    }

    private void afterIntro(long t, int tutSec, int cdSec) {
        if (tutSec > 0) {
            final long base = t;
            schedule(t, () -> phase = MatchPhase.TUTORIAL);
            List<String> msgs = tutorialMessages();
            long step = msgs.isEmpty() ? 0 : Math.max(20L, (tutSec * 20L) / msgs.size());
            for (int i = 0; i < msgs.size(); i++) {
                final String m = msgs.get(i);
                schedule(base + i * step, () -> showTutorialLine(m));
            }
            t += tutSec * 20L;
        }

        if (cdSec > 0) {
            final long base = t;
            schedule(t, () -> phase = MatchPhase.COUNTDOWN);
            for (int n = cdSec; n >= 1; n--) {
                final int num = n;
                schedule(base + (cdSec - n) * 20L, () -> showCountdownNumber(num));
            }
            t += cdSec * 20L;
        }

        schedule(t, this::beginRunning);
    }

    private void showIntroduction() {
        phase = MatchPhase.INTRODUCTION;
        for (Player p : participants()) {
            p.sendTitle("§c§lQUAKECRAFT", api.tr(p.getUniqueId(), "qc.intro-sub"), 8, 70, 12);
            p.getWorld().spawnParticle(Particle.FLAME, p.getLocation().add(0, 1, 0), 12, 0.4, 0.6, 0.4, 0.01);
        }
        nl.kmc.quake.util.Sfx.playGlobal(plugin, "match.intro", Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
    }

    private void showCountdownNumber(int n) {
        for (Player p : participants()) p.sendTitle("§e§l" + n, api.tr(p.getUniqueId(), "flow.get-ready"), 0, 22, 4);
        nl.kmc.quake.util.Sfx.playGlobal(plugin, "match.countdown", Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1.2f);
    }

    /** "@key" lines are shown in each player's own language; others are broadcast as they are. */
    private void showTutorialLine(String m) {
        if (m.startsWith("@")) {
            int target = plugin.getConfig().getInt("game.kill-target", 25);
            for (Player p : participants()) p.sendMessage(api.tr(p.getUniqueId(), m.substring(1), target));
        } else {
            broadcast(m);
        }
    }

    private List<String> tutorialMessages() {
        List<String> cfg = plugin.getConfig().getStringList("start-sequence.tutorial-messages");
        if (cfg != null && !cfg.isEmpty())
            return cfg.stream().map(s -> ChatColor.translateAlternateColorCodes('&', s)).toList();
        return List.of("@qc.tut.1", "@qc.tut.2", "@qc.tut.3", "@qc.tut.4", "@qc.tut.5");
    }

    private void schedule(long delayTicks, Runnable r) {
        startFlowTasks.add(Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!getState().isRunning()) return; // match aborted mid-presentation
            r.run();
        }, Math.max(0, delayTicks)));
    }

    private void cancelStartFlow() {
        sceneGen++;
        nl.kmc.game.api.HostArenaScene.cancel(registration.getId());
        for (BukkitTask task : startFlowTasks) if (task != null) task.cancel();
        startFlowTasks.clear();
    }

    private boolean flowEnabled(String key) { return plugin.getConfig().getBoolean("start-flow." + key, true); }
    private int startSeconds(String key, int def) { return Math.max(0, plugin.getConfig().getInt("start-sequence." + key, def)); }
    private int totalStartSeconds() {
        int t = 0;
        if (flowEnabled("introduction")) t += startSeconds("intro-seconds", 5);
        if (flowEnabled("tutorial"))     t += startSeconds("tutorial-seconds", 10);
        if (flowEnabled("countdown"))    t += startSeconds("countdown-seconds", 5);
        return Math.max(1, t);
    }

    private List<Player> participants() {
        List<Player> out = new ArrayList<>();
        for (UUID id : players.keySet()) { Player p = Bukkit.getPlayer(id); if (p != null) out.add(p); }
        return out;
    }

    private PotionEffectType effect(String name) {
        try { return RegistryAccess.registryAccess().getRegistry(RegistryKey.MOB_EFFECT)
                .get(NamespacedKey.minecraft(name)); }
        catch (Exception e) { return null; }
    }

    // ── Team-grouped spawning ─────────────────────────────────────────────────

    /** Assigns each team present a distinct home spawn from the arena spawn list. */
    private void assignTeamSpawns() {
        List<Location> spawns = new ArrayList<>(plugin.getArenaManager().getSpawns());
        Collections.shuffle(spawns);
        if (spawns.isEmpty()) return;
        LinkedHashSet<String> teamIds = new LinkedHashSet<>();
        for (Player p : Bukkit.getOnlinePlayers()) teamIds.add(teamIdOf(p));
        int idx = 0;
        for (String id : teamIds) { teamSpawns.put(id, spawns.get(idx % spawns.size())); idx++; }
    }

    private String teamIdOf(Player p) {
        var t = plugin.getKmcCore().getTeamManager().getTeamByPlayer(p.getUniqueId());
        return t != null ? t.getId() : "solo:" + p.getUniqueId();
    }

    /** Initial spawn: the team's home spawn, with a small spread so teammates don't stack. */
    private Location teamSpawnFor(Player p) {
        Location base = teamSpawns.get(teamIdOf(p));
        if (base == null) base = plugin.getArenaManager().randomSpawn();
        return base == null ? p.getLocation() : spreadAround(base);
    }

    /** Respawn: prefer next to a living teammate, else the team's home spawn. */
    private Location teamRespawnFor(Player target) {
        for (UUID id : players.keySet()) {
            if (id.equals(target.getUniqueId())) continue;
            Player other = Bukkit.getPlayer(id);
            if (other == null || nl.kmc.core.Ghosts.isOut(other)) continue;
            if (TeamUtil.areTeammates(plugin, target, other)) return spreadAround(other.getLocation());
        }
        Location base = teamSpawns.get(teamIdOf(target));
        if (base != null) return spreadAround(base);
        return plugin.getArenaManager().randomSpawn();
    }

    private Location spreadAround(Location base) {
        double r = 1.5;
        return base.clone().add((Math.random() * 2 - 1) * r, 0, (Math.random() * 2 - 1) * r);
    }

    @Override
    protected void onGameEnd() {
        clearBountyGlow();
        closeShow();
        phase = MatchPhase.ENDING;
        cancelStartFlow();
        if (gameTimerTask != null) { gameTimerTask.cancel(); gameTimerTask = null; }
        if (bossBar       != null) { bossBar.removeAll();   bossBar       = null; }

        plugin.getPowerupSpawner().stop();
        plugin.getMineManager().stop();
        plugin.getDecoyManager().stop();

        if (arenaWorld != null) {
            arenaWorld.setPVP(arenaWorldPreviousPvp);
            restoreTime(arenaWorld);
            arenaWorld = null;
        }

        List<PlayerState> ranked = new ArrayList<>(players.values());
        ranked.sort((a, b) -> {
            if (a.getKills() != b.getKills()) return Integer.compare(b.getKills(), a.getKills());
            return Integer.compare(a.getDeaths(), b.getDeaths());
        });

        List<UUID> finishOrder = new ArrayList<>();
        String winnerDesc = ranked.isEmpty() ? "No winner" : ranked.get(0).getName();
        UUID mvpUuid = null; String mvpName = null; int topKills = 0;

        for (int i = 0; i < ranked.size(); i++) {
            PlayerState ps = ranked.get(i);
            finishOrder.add(ps.getUuid());
            api.games().recordGameParticipation(ps.getUuid(), ps.getName(), registration.getId(), i == 0);
            if (ps.getKills() > topKills) { topKills = ps.getKills(); mvpUuid = ps.getUuid(); mvpName = ps.getName(); }
        }

        returnToLobby();
        players.clear();
        phase = MatchPhase.POST_GAME;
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
        PlayerState ps = players.get(player.getUniqueId());
        if (ps != null) { s.extra.put("kills", ps.getKills()); s.extra.put("deaths", ps.getDeaths()); }
        return s;
    }

    @Override
    protected void restorePlayerState(Player player, PlayerGameState snapshot) {
        player.teleport(snapshot.location);
        player.getInventory().setContents(snapshot.inventory);
        player.getInventory().setArmorContents(snapshot.armor);
        player.setHealth(Math.min(snapshot.health, snapshot.maxHealth));
        snapshot.effects.forEach(player::addPotionEffect);
        player.sendMessage(api.tr(player.getUniqueId(), "game.state-restored"));
    }

    @Override
    protected ArenaValidator getArenaValidator() {
        return new ArenaValidator() {
            @Override public String getGameName() { return "QuakeCraft"; }
            @Override public ValidationResult validate() {
                ValidationResult r = new ValidationResult();
                if (!plugin.getArenaManager().isReady())
                    r.addError("QuakeCraft arena not ready: " + plugin.getArenaManager().getReadinessReport());
                return r;
            }
        };
    }

    // ── Public API ────────────────────────────────────────────────────────────

    public void handleHit(Player shooter, Player target, String weapon) {
        handleHit(shooter, target, weapon, false);
    }

    public void handleHit(Player shooter, Player target, String weapon, boolean headshot) {
        if (!isCombatEnabled() || tournamentPaused()) return;
        if (shooter == null || target == null || shooter.equals(target)) return;
        if (target.isDead() || nl.kmc.core.Ghosts.isOut(target)) return;

        PlayerState shooterState = players.get(shooter.getUniqueId());
        PlayerState targetState  = players.get(target.getUniqueId());
        if (shooterState == null || targetState == null) return;
        if (isSpawnProtected(target)) return;   // just respawned: untouchable for a moment

        // Centralized, global friendly-fire immunity — no damage, no kill credit,
        // no assist credit. Every weapon routes through here (or TeamUtil directly).
        if (TeamUtil.areTeammates(plugin, shooter, target)) return;

        // Shield powerup: the hit is soaked up, nobody dies, the shield is gone.
        if (targetState.hasShield()) {
            targetState.breakShield();
            Location at = target.getLocation().add(0, 1, 0);
            target.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, at, 40, 0.4, 0.6, 0.4, 0.3);
            nl.kmc.quake.util.Sfx.play(plugin, at, "shield.break", Sound.ITEM_SHIELD_BREAK, 1f, 1f);
            target.sendActionBar(net.kyori.adventure.text.Component.text(api.tr(target.getUniqueId(), "qc.shield-saved")));
            shooter.sendActionBar(net.kyori.adventure.text.Component.text(api.tr(shooter.getUniqueId(), "qc.shield-enemy", target.getName())));
            return;
        }

        long revengeWindowMs = plugin.getConfig().getLong("game.revenge-window-ms", 10000);
        UUID prevKiller = lastKilledBy.get(shooter.getUniqueId());
        Long prevKilledAt = lastKilledAt.get(shooter.getUniqueId());
        boolean isRevenge = prevKiller != null && prevKiller.equals(target.getUniqueId())
                && prevKilledAt != null && (System.currentTimeMillis() - prevKilledAt) <= revengeWindowMs;
        if (isRevenge) {
            lastKilledBy.remove(shooter.getUniqueId());
            lastKilledAt.remove(shooter.getUniqueId());
        }

        Location fell = target.getLocation();
        final int victimStreak = targetState.getCurrentStreak();       // before the death resets it: the bounty depends on it
        shooterState.addKill();
        targetState.addDeath();
        targetState.clearBuffs();
        lastKilledBy.put(target.getUniqueId(), shooter.getUniqueId());
        lastKilledAt.put(target.getUniqueId(), System.currentTimeMillis());

        final UUID me = shooter.getUniqueId();
        int award = api.points().worth(registration.getId(), "kill") + (headshot ? api.points().worth(registration.getId(), "headshot") : 0);
        pay(me, "kill");
        if (headshot) pay(me, "headshot");
        int metres = shooter.getWorld() == target.getWorld() ? (int) shooter.getLocation().distance(target.getLocation()) : 0;
        int far = weapon.equals("cycle") ? 0 : farSteps(metres);                 // the further, the more: 30, 45 and 60 blocks
        if (far > 0) {
            pay(me, "far", far);
            tell(shooter, "qc.far", metres, far * api.points().worth(registration.getId(), "far"));
        }
        if (!shooter.isOnGround() && !weapon.equals("cycle")) pay(me, "air");
        long now = System.currentTimeMillis();
        int quick = now - lastKillAt.getOrDefault(me, 0L) <= 5000 ? quickKills.getOrDefault(me, 1) + 1 : 1;
        lastKillAt.put(me, now);
        quickKills.put(me, quick);
        if (quick == 2) pay(me, "double");
        if (quick == 3) pay(me, "triple");
        if (shooterState.getCurrentStreak() == 5) pay(me, "streak5");
        if (shooterState.getCurrentStreak() == 10) pay(me, "streak10");
        if (!firstBlood) {
            firstBlood = true;
            pay(me, "first");
            tellKey("qc.first-blood", shooter.getName());
        }
        api.games().recordKill(shooter.getUniqueId(), target.getUniqueId(), registration.getId());

        // Hit/kill feed: "<shooter> heeft <target> geraakt met een <weapon>".
        if (plugin.getConfig().getBoolean("game.hit-messages", true)) {
            for (Player rp : Bukkit.getOnlinePlayers()) {
                rp.sendMessage(api.tr(rp.getUniqueId(), "qc.hit", shooter.getName(), target.getName(),
                        weaponDisplay(rp, weapon)) + (headshot ? " §c§l✪ HEADSHOT" : ""));
            }
        }

        if (isRevenge) {
            pay(shooter.getUniqueId(), "revenge");
            tellKey("qc.revenge", shooter.getName(), target.getName());
        }

        Location deathLoc = target.getLocation().add(0, 1, 0);
        target.getWorld().spawnParticle(Particle.EXPLOSION, deathLoc, 1);
        // Per-weapon impact sound + a kill-confirmation ping to the shooter.
        nl.kmc.quake.util.Sfx.play(plugin, deathLoc, weapon + ".impact", Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.5f);
        nl.kmc.quake.util.Sfx.playTo(plugin, shooter, "kill.confirm", Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 2.0f);
        broadcast("§c☠ §7" + target.getName() + " §8← §e" + shooter.getName() + " §8(" + shooterState.getKills() + ") §6(+" + award + ")");

        showHit(shooter, shooterState, fell, quick);
        respawnAfterDeath(target, shooter);
        checkKillstreak(shooter, shooterState);
        handleBounty(shooter, shooterState, target, victimStreak);
        updateBossBar();
    }

    public Map<UUID, PlayerState> getPlayersMap() { return Collections.unmodifiableMap(players); }
    public boolean isPvpAllowed() { return getState().isRunning(); }

    // ── Internals ─────────────────────────────────────────────────────────────

    /** Weapon name in the viewer's language (keys qc.weapon.*), falling back to the raw id. */
    private String weaponDisplay(Player viewer, String weapon) {
        String key = "qc.weapon." + weapon;
        String t = api.tr(viewer.getUniqueId(), key);
        return t.equals(key) ? weapon : t;
    }

    private boolean checkKillTargetReached() {
        int target = plugin.getConfig().getInt("game.kill-target", 25);
        if (isOvertime() && topKills() > overtimeBaseKills) return true;   // sudden death: next kill wins
        return players.values().stream().anyMatch(ps -> roundKills(ps) >= target);
    }

    // ── Rounds ──────────────────────────────────────────────────────────────────

    /** The round is over (target reached or time up): the best of the round gets a bonus, a short break, then the next round. */
    private void endRound() {
        clearBountyGlow();
        if (phase != MatchPhase.RUNNING) return;
        if (show != null) show.endRound();
        if (cycles != null) { cycles.clear(); cycles = null; }
        phase = MatchPhase.ROUND_BREAK;
        breakLeft = Math.max(3, plugin.getConfig().getInt("game.round-break-seconds", 8));
        int top = 0;
        for (PlayerState ps : players.values()) top = Math.max(top, roundKills(ps));
        List<PlayerState> best = new ArrayList<>();
        for (PlayerState ps : players.values()) if (top > 0 && roundKills(ps) == top) best.add(ps);
        int bonus = api.points().worth(registration.getId(), "win");
        for (PlayerState ps : best) pay(ps.getUuid(), "win");
        String names = best.isEmpty() ? "-" : best.stream().map(PlayerState::getName).collect(java.util.stream.Collectors.joining(", "));
        for (Player p : participants()) {
            UUID id = p.getUniqueId();
            p.sendTitle(api.tr(id, "qc.round.end.title", round), api.tr(id, "qc.round.end.sub", names, top), 0, 50, 10);
            p.sendMessage(api.tr(id, "qc.round.end.chat", round, rounds(), names, top, bonus));
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            nl.kmc.game.api.GamePlayerUtil.freezePlayer(p, breakLeft * 20);
        }
        updateBossBar();
    }

    private void startNextRound() {
        round++;
        firstBlood = false;
        planRound();
        for (PlayerState ps : players.values()) roundBase.put(ps.getUuid(), ps.getKills());
        phase = MatchPhase.RUNNING;
        for (UUID id : players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            GamePlayerUtil.unfreezePlayer(p);
            GamePlayerUtil.unfreezeJump(p);
            nl.kmc.core.Ghosts.clear(p);
            Location spawn = safeRandomRespawn(p);
            if (spawn != null) p.teleport(spawn);
            protectedUntil.put(id, System.currentTimeMillis() + plugin.getConfig().getLong("game.spawn-protection-ms", 2000));
            p.setGameMode(GameMode.ADVENTURE);
            p.setHealth(20); p.setFoodLevel(20);
            p.setFireTicks(0); p.setFallDistance(0);
            p.getActivePotionEffects().forEach(e -> p.removePotionEffect(e.getType()));
            giveBaseLoadout(p);
            p.sendTitle(ChatColor.GREEN + "" + ChatColor.BOLD + "GO!", api.tr(id, "qc.round.start", round, rounds()), 0, 40, 10);
        }
        nl.kmc.quake.util.Sfx.playGlobal(plugin, "match.start", Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
        updateBossBar();
    }

    // ── Overtime: level on kills at the end → sudden death ────────────────────

    private int overtimeBaseKills;

    private int topKills() {
        return players.values().stream().mapToInt(PlayerState::getKills).max().orElse(0);
    }

    @Override
    protected boolean isTiedForTheWin() {
        List<Integer> kills = new ArrayList<>();
        for (PlayerState ps : players.values()) kills.add(ps.getKills());
        if (kills.size() < 2) return false;
        kills.sort(java.util.Comparator.reverseOrder());
        return kills.get(0).equals(kills.get(1));
    }

    @Override
    protected void onOvertimeStart(int seconds) {
        overtimeBaseKills = topKills();
        remainingSeconds = seconds;
        moments = List.of();                                      // sudden death: no more surprises
        updateBossBar();
    }

    private void respawnAfterDeath(Player target) { respawnAfterDeath(target, null); }

    /** The dead player watches the killer for a moment (game.killcam-seconds) before the respawn. */
    private void respawnAfterDeath(Player target, Player killer) {
        if (cycles != null) cycles.remove(target);
        nl.kmc.core.Ghosts.apply(target);
        target.getInventory().clear();
        target.setHealth(20); target.setFoodLevel(20);
        target.setFireTicks(0); target.setFallDistance(0);

        int delay = plugin.getConfig().getInt("game.respawn-delay-seconds", 1) * 20;
        int killcam = plugin.getConfig().getInt("game.killcam-seconds", 3) * 20;
        final boolean watching = killer != null && killcam > 0;
        if (watching) {
            delay = Math.max(delay, killcam);
            final UUID killerId = killer.getUniqueId();
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                Player k = Bukkit.getPlayer(killerId);
                if (!getState().isRunning() || !target.isOnline() || k == null || !k.isOnline() || !k.getWorld().equals(target.getWorld())) return;
                try {
                    target.setGameMode(GameMode.SPECTATOR);
                    target.setSpectatorTarget(k);
                    target.sendActionBar(net.kyori.adventure.text.Component.text(api.tr(target.getUniqueId(), "qc.killcam", k.getName())));
                } catch (Throwable ignored) { }
            }, 8L);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!getState().isRunning() || phase == MatchPhase.POST_GAME) return;
            if (watching) { try { target.setSpectatorTarget(null); } catch (Throwable ignored) { } }
            // Respawn near a living teammate (or the team's home spawn) so teams
            // stay grouped instead of being scattered to opposite sides.
            Location spawn = safeRandomRespawn(target);
            if (spawn != null) target.teleport(spawn);
            protectedUntil.put(target.getUniqueId(), System.currentTimeMillis()
                    + plugin.getConfig().getLong("game.spawn-protection-ms", 2000));
            target.sendActionBar(net.kyori.adventure.text.Component.text(api.tr(target.getUniqueId(), "qc.spawn-protection")));
            target.setGameMode(GameMode.ADVENTURE);
            target.setHealth(20); target.setFoodLevel(20);
            target.setFireTicks(0); target.setFallDistance(0);
            target.getActivePotionEffects().forEach(e -> target.removePotionEffect(e.getType()));
            giveBaseLoadout(target);
        }, delay);
    }

    // ── Spawn protection + random, safe respawns ─────────────────────────────

    private final Map<UUID, Long> protectedUntil = new HashMap<>();

    private boolean isSpawnProtected(Player p) {
        Long until = protectedUntil.get(p.getUniqueId());
        return until != null && System.currentTimeMillis() < until;
    }

    /**
     * A random arena spawn, preferring the ones furthest from living enemies (so nobody respawns in front
     * of someone's gun). Picks randomly among the best few so respawns are not predictable.
     */
    private Location safeRandomRespawn(Player target) {
        List<Location> spawns = new ArrayList<>(plugin.getArenaManager().getSpawns());
        if (spawns.isEmpty()) return teamRespawnFor(target);
        List<Player> enemies = new ArrayList<>();
        for (UUID id : players.keySet()) {
            Player o = Bukkit.getPlayer(id);
            if (o == null || o.equals(target) || o.isDead() || nl.kmc.core.Ghosts.isOut(o)) continue;
            if (!TeamUtil.areTeammates(plugin, target, o)) enemies.add(o);
        }
        final List<Player> en = enemies;
        spawns.sort((a, b) -> Double.compare(nearestEnemy(b, en), nearestEnemy(a, en)));   // furthest first
        int pool = Math.max(1, Math.min(spawns.size(), 3));
        return spreadAround(spawns.get((int) (Math.random() * pool)));
    }

    private static double nearestEnemy(Location l, List<Player> enemies) {
        double best = Double.MAX_VALUE;
        for (Player e : enemies) {
            if (e.getWorld() != l.getWorld()) continue;
            best = Math.min(best, e.getLocation().distanceSquared(l));
        }
        return best;
    }

    /** Speed I for everyone, all game long (it is lost to powerups, milk, etc.). */
    private void ensureBaseSpeed() {
        if (!plugin.getConfig().getBoolean("game.base-speed-boost", true)) return;
        PotionEffectType speed = effect("speed");
        if (speed == null) return;
        for (UUID id : players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || nl.kmc.core.Ghosts.isOut(p)) continue;
            var cur = p.getPotionEffect(speed);
            if (cur == null) p.addPotionEffect(new PotionEffect(speed, Integer.MAX_VALUE, 0, true, false, false));
        }
    }

    private void giveBaseLoadout(Player p) {
        if (onCycles()) {
            if (cycles == null) cycles = new LightCycles(plugin);
            if (phase == MatchPhase.RUNNING) cycles.mount(p, colourOf(p));
            return;
        }
        PlayerState own = players.get(p.getUniqueId());
        if (own != null) { own.heat().cold(); own.shownHeat = 0; }
        if (plugin.getConfig().getBoolean("game.give-base-railgun", true))
            p.getInventory().setItem(0, WeaponFactory.buildRailgun(plugin));
        if (plugin.getConfig().getBoolean("game.base-speed-boost", true)) {
            PotionEffectType speedType;
            try { speedType = RegistryAccess.registryAccess().getRegistry(RegistryKey.MOB_EFFECT)
                    .get(NamespacedKey.minecraft("speed")); } catch (Exception e) { speedType = null; }
            if (speedType != null)
                p.addPotionEffect(new PotionEffect(speedType, Integer.MAX_VALUE, 0, true, false, false));
        }
    }

    /**
     * Bounty: from bounty.min-streak kills in a row a player is marked (glowing + an announcement); whoever kills a marked player gets the
     * bounty (it grows with the streak). The mark goes when the player dies, and when a round or the game ends.
     */
    private void handleBounty(Player shooter, PlayerState shooterState, Player target, int victimStreak) {
        var cfg = plugin.getConfig();
        if (!cfg.getBoolean("bounty.enabled", true)) return;
        int min = cfg.getInt("bounty.min-streak", 3);
        target.setGlowing(false);
        int reward = nl.kmc.quake.models.Bounty.active(victimStreak, min) ? api.points().worth(registration.getId(), "bounty") : 0;
        if (reward > 0) {
            pay(shooter.getUniqueId(), "bounty");
            for (Player rp : Bukkit.getOnlinePlayers())
                rp.sendMessage(api.tr(rp.getUniqueId(), "qc.bounty.claimed", shooter.getName(), target.getName(), reward));
            shooter.playSound(shooter.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 0.8f);
        }
        if (shooterState.getCurrentStreak() == min && nl.kmc.quake.models.Bounty.active(min, min)) {
            if (cfg.getBoolean("bounty.glow", true)) shooter.setGlowing(true);
            for (Player rp : Bukkit.getOnlinePlayers())
                rp.sendMessage(api.tr(rp.getUniqueId(), "qc.bounty.set", shooter.getName(), min));
        }
    }

    private boolean firstBlood;                                    // somebody already made the first kill of this round
    private final Map<UUID, Long> lastKillAt = new HashMap<>();
    private final Map<UUID, Integer> quickKills = new HashMap<>();

    private void clearBountyGlow() {
        for (UUID id : players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isGlowing()) p.setGlowing(false);
        }
    }

    private void checkKillstreak(Player shooter, PlayerState ps) {
        if (!plugin.getConfig().getBoolean("killstreaks.enabled", true)) return;
        var rewards = plugin.getConfig().getConfigurationSection("killstreaks.rewards");
        if (rewards == null) return;
        String key = String.valueOf(ps.getCurrentStreak());
        if (!rewards.contains(key)) return;
        var section = rewards.getConfigurationSection(key);
        if (section == null) return;
        String msg = section.getString("message", "");
        String langKey = "qc.streak." + key;
        for (Player rp : Bukkit.getOnlinePlayers()) {
            // Language file first (nl/en); the config message is the fallback for streaks without a key.
            String text = api.tr(rp.getUniqueId(), langKey, shooter.getName());
            if (text.equals(langKey)) text = ChatColor.translateAlternateColorCodes('&',
                    msg.replace("{player}", shooter.getName()));
            if (!text.isBlank()) {
                rp.sendMessage(text);
                rp.sendActionBar(net.kyori.adventure.text.Component.text(text));
            }
        }
        shooter.playSound(shooter.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, 1.2f);
    }

    // ── The show, the rules of the hall and the variants ──────────────────────

    private QuakeShow show;
    private LightCycles cycles;
    private BukkitTask showTask;
    private List<nl.kmc.quake.models.RoundPlan.Moment> moments = List.of();
    private Variant variant = Variant.NONE;
    private Rule rule;
    private final Random rnd = new Random();
    /** For the admin: the variant of the coming round. */
    private Variant forced;

    private static String low(Enum<?> e) { return e.name().toLowerCase(Locale.ROOT); }

    /** One more step at 30, 45 and 60 blocks. */
    static int farSteps(int metres) { return metres > 60 ? 3 : metres > 45 ? 2 : metres > 30 ? 1 : 0; }

    private void tell(Player p, String key, Object... args) { p.sendActionBar(net.kyori.adventure.text.Component.text(api.tr(p.getUniqueId(), key, args))); }

    private List<Player> living() {
        List<Player> l = new ArrayList<>();
        for (Player p : participants()) if (!nl.kmc.core.Ghosts.isOut(p)) l.add(p);
        return l;
    }

    private Material colourOf(Player p) {
        var t = plugin.getKmcCore().getTeamManager().getTeamByPlayer(p.getUniqueId());
        return nl.kmc.kmccore.fx.Boxes.concrete(t == null ? ChatColor.AQUA : t.getColor());
    }

    private void openShow() {
        closeShow();
        planRound();
        if (plugin.getConfig().getBoolean("show.enabled", true) && !plugin.getArenaManager().getSpawns().isEmpty())
            show = new QuakeShow(plugin, () -> tournamentPaused(), this::living, plugin.getArenaManager().getSpawns());
        for (Player p : participants()) giveBaseLoadout(p);          // the first round can be a special one too
        final int[] n = {0};
        showTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (tournamentPaused() || phase != MatchPhase.RUNNING) return;
            if (cycles != null && ++n[0] % 2 == 0) cycles.tick();
            if (Bukkit.getCurrentTick() % 4 == 0) heat();
        }, 1, 1);
    }

    private void closeShow() {
        if (showTask != null) { showTask.cancel(); showTask = null; }
        if (cycles != null) { cycles.clear(); cycles = null; }
        if (show != null) { show.clear(); show = null; }
        endRule();
        variant = Variant.NONE;
        forced = null;
        for (UUID id : players.keySet()) { Player p = Bukkit.getPlayer(id); if (p != null) { p.setExp(0); p.setLevel(0); } }
    }

    /** What kind of round it becomes and what happens in it. */
    private void planRound() {
        var c = plugin.getConfig();
        variant = Variant.NONE;
        if (forced != null) { variant = forced; forced = null; }
        else if (c.getBoolean("variants.enabled", true) && rounds() > 1 && round == c.getInt("variants.round", 2)) {
            List<Variant> l = new ArrayList<>();
            for (String s : c.contains("variants.list") ? c.getStringList("variants.list") : List.of("arsenal", "cycles"))
                try { l.add(Variant.valueOf(s.toUpperCase(Locale.ROOT))); } catch (IllegalArgumentException e) { plugin.getLogger().warning("variants.list: onbekend: " + s); }
            if (!l.isEmpty()) variant = l.get(rnd.nextInt(l.size()));
        }
        remainingSeconds = variant == Variant.CYCLES ? Math.min(roundSeconds(), c.getInt("variants.cycles.seconds", 90)) : roundSeconds();
        moments = c.getBoolean("show.events", true) ? nl.kmc.quake.models.RoundPlan.of(remainingSeconds, variant, rnd) : List.of();
        planned = remainingSeconds;
        if (variant != Variant.NONE) for (Player p : participants())
            Bukkit.getScheduler().runTaskLater(plugin, () -> { if (variant != Variant.NONE && getState().isRunning()) title(p, "qc.variant." + low(variant)); }, 45);
    }

    private int planned;

    private void title(Player p, String key) { p.sendTitle(api.tr(p.getUniqueId(), key + ".title"), api.tr(p.getUniqueId(), key + ".sub"), 4, 50, 12); }

    private void showSecond() {
        if (phase != MatchPhase.RUNNING || show == null) return;
        for (var m : moments) if (m.second() == planned - remainingSeconds) happen(m.event(), null);
        if (rule != null) for (Player p : living()) ruleEffect(p, rule);
    }

    private void happen(nl.kmc.quake.models.RoundPlan.Event e, Rule which) {
        var c = plugin.getConfig();
        switch (e) {
            case TRAIN -> show.train();
            case GLITCH -> show.glitch(c.getInt("show.glitch-seconds", 6) * 20);
            case DARK -> show.dark(c.getInt("show.dark-seconds", 20) * 20);
            case RULE -> {
                if (rule != null) return;
                rule = which != null ? which : Rule.values()[rnd.nextInt(Rule.values().length)];
                if (rule == Rule.OVERDRIVE) players.values().forEach(s -> s.setOverdrive(true));
                for (Player p : participants()) title(p, "qc.rule." + low(rule));
                for (Player p : living()) ruleEffect(p, rule);
                show.rule(rule, c.getInt("show.rule-seconds", 30) * 20, this::endRule);
                return;
            }
        }
        for (Player p : participants()) title(p, "qc.event." + low(e));
    }

    private void ruleEffect(Player p, Rule r) {
        switch (r) {
            case MOON -> { give(p, "jump_boost", 30, 3); give(p, "slow_falling", 30, 0); }
            case OVERDRIVE -> give(p, "speed", 30, 3);
            case EXPOSED -> give(p, "glowing", 30, 0);
            case BOUNCE -> { }
        }
    }

    private void give(Player p, String type, int ticks, int level) {
        PotionEffectType t = effect(type);
        if (t != null) p.addPotionEffect(new PotionEffect(t, ticks, level, true, false, false));
    }

    private void endRule() { rule = null; players.values().forEach(s -> s.setOverdrive(false)); }

    public boolean bounces() { return rule == Rule.BOUNCE; }
    public boolean onCycles() { return variant == Variant.CYCLES; }

    /** A ray of a weapon, as light in the colour of the team. */
    public void beam(Player shooter, Location from, Location to, boolean fromEyes, String weapon) {
        if (show == null) return;
        boolean big = weapon.equals("railgun") || weapon.equals("sniper");
        show.beam(from, to, fromEyes, colourOf(shooter), weapon.equals("sniper") ? 0.16 : big ? 0.11 : 0.06, weapon.equals("sniper") ? 40 : big ? 26 : 12);
    }

    /** The blow of a heavy weapon pushes you back; aim at the floor and you jump. */
    public void recoil(Player p, String weapon, double def) {
        double power = plugin.getConfig().getDouble("powerups." + weapon + ".recoil", def);
        if (power <= 0) return;
        org.bukkit.util.Vector d = p.getEyeLocation().getDirection().multiply(-power);
        nl.kmc.kmccore.fx.Impulse.send(p, d.getX(), d.getY(), d.getZ());
        p.setFallDistance(0);
    }

    /** Thrown by something big. */
    void launch(Player p, double x, double y, double z) { if (cycles == null || !cycles.bump(p)) nl.kmc.kmccore.fx.Impulse.send(p, x, y, z); }

    /** A powerup weapon in the second slot. */
    public void arm(Player p, PlayerState state, nl.kmc.quake.models.PowerupType type) {
        int uses = plugin.getConfig().getInt("powerups." + type.getConfigKey() + ".uses", 1);
        state.setActivePowerup(new nl.kmc.quake.models.ActivePowerup(type, uses));
        p.getInventory().setItem(1, WeaponFactory.buildPowerup(plugin, type, uses));
        p.getInventory().setHeldItemSlot(1);
        p.sendActionBar(net.kyori.adventure.text.Component.text(ChatColor.YELLOW + "✦ " + type.name().replace('_', ' ') + " (" + uses + "x)"));
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.0f);
    }

    private static final List<nl.kmc.quake.models.PowerupType> ARSENAL = List.of(nl.kmc.quake.models.PowerupType.SHOTGUN, nl.kmc.quake.models.PowerupType.SNIPER, nl.kmc.quake.models.PowerupType.MACHINE_GUN,
            nl.kmc.quake.models.PowerupType.BAZOOKA, nl.kmc.quake.models.PowerupType.GRENADE, nl.kmc.quake.models.PowerupType.AIRSTRIKE, nl.kmc.quake.models.PowerupType.PROXIMITY_MINE);

    /** Everything there is to see after a hit, and the new weapon of the arsenal round. */
    private void showHit(Player shooter, PlayerState state, Location fell, int quick) {
        int streak = state.getCurrentStreak();
        Material colour = colourOf(shooter);
        if (variant == Variant.ARSENAL) {
            var had = state.getActivePowerup();
            List<nl.kmc.quake.models.PowerupType> l = new ArrayList<>(ARSENAL);
            if (had != null) l.remove(had.getType());
            var next = l.get(rnd.nextInt(l.size()));
            Bukkit.getScheduler().runTask(plugin, () -> { if (isCombatEnabled() && variant == Variant.ARSENAL && !nl.kmc.core.Ghosts.isOut(shooter)) arm(shooter, state, next); });   // after the shot itself has been counted
        }
        if (!onCycles()) dress(shooter, colour, streak);
        call(shooter, streak, quick);
        if (show == null) return;
        Player gone = fell.getNearbyPlayers(0.5).stream().filter(p -> !p.equals(shooter)).findFirst().orElse(null);
        show.shatter(fell, gone == null ? Material.WHITE_CONCRETE : colourOf(gone), fell.toVector().subtract(shooter.getLocation().toVector()).lengthSquared() < 0.01 ? null : fell.toVector().subtract(shooter.getLocation().toVector()));
        show.neon(shooter.getLocation(), fell, shooter.getName(), colour);
        show.pulse(fell, colour);
        if (streak == 5) show.suit(shooter, colour, () -> phase == MatchPhase.RUNNING && state.getCurrentStreak() >= 5);
    }

    /** With every hit in a row another part of the suit lights up. */
    private void dress(Player p, Material colour, int streak) {
        if (streak < 1 || streak > 5 || !plugin.getConfig().getBoolean("show.suit", true)) return;
        Color c = Color.fromRGB(QuakeShow.rgb(colour));
        Material[] what = {Material.LEATHER_BOOTS, Material.LEATHER_LEGGINGS, Material.LEATHER_CHESTPLATE, Material.LEATHER_HELMET};
        org.bukkit.inventory.EquipmentSlot[] where = {org.bukkit.inventory.EquipmentSlot.FEET, org.bukkit.inventory.EquipmentSlot.LEGS, org.bukkit.inventory.EquipmentSlot.CHEST, org.bukkit.inventory.EquipmentSlot.HEAD};
        for (int i = 0; i < Math.min(4, streak); i++) {
            var item = new org.bukkit.inventory.ItemStack(what[i]);
            item.editMeta(org.bukkit.inventory.meta.LeatherArmorMeta.class, m -> { m.setColor(c); m.setUnbreakable(true); if (streak == 5) m.setEnchantmentGlintOverride(true); });
            p.getInventory().setItem(where[i], item);
        }
    }

    /** The voice of the hall: big words for several hits in a short time and for a long row. */
    private void call(Player shooter, int streak, int quick) {
        String key = streak == 10 ? "streak10" : streak == 5 ? "streak5" : quick >= 4 ? "quad" : quick == 3 ? "triple" : quick == 2 ? "double" : null;
        if (key == null || !plugin.getConfig().getBoolean("show.voice", true)) return;
        boolean all = streak == 5 || streak == 10;
        for (Player p : participants()) {
            if (!all && !p.equals(shooter)) continue;
            p.sendTitle(api.tr(p.getUniqueId(), "qc.call." + key), "§f" + shooter.getName(), 2, 24, 8);
            p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.35f, 1.9f);
            float[] tune = all ? new float[]{0.7f, 0.94f, 1.05f, 1.41f} : new float[]{0.94f, 1.41f};
            for (int i = 0; i < tune.length; i++) { float t = tune[i]; Bukkit.getScheduler().runTaskLater(plugin, () -> p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO, 1.2f, t), 1 + i * 3L); }
        }
    }

    /** The bar above the hotbar is the heat of the gun; the gun itself glows and smokes. */
    private void heat() {
        if (onCycles()) return;
        long now = System.currentTimeMillis();
        for (Player p : living()) {
            PlayerState s = players.get(p.getUniqueId());
            if (s == null) continue;
            float level = (float) Math.min(0.999, s.heat().level(now));
            if (Math.abs(p.getExp() - level) > 0.01) p.setExp(level);
            int look = s.heat().look(now);
            if (look > 0 && Bukkit.getCurrentTick() % 8 == 0) {
                Location at = p.getEyeLocation();
                at.add(at.getDirection().multiply(0.7)).add(at.getDirection().crossProduct(new org.bukkit.util.Vector(0, 1, 0)).multiply(0.35)).subtract(0, 0.3, 0);
                p.getWorld().spawnParticle(look == 2 ? Particle.FLAME : Particle.SMOKE, at, look * 2, 0.05, 0.05, 0.05, 0.01);
            }
            if (look == s.shownHeat) continue;
            s.shownHeat = look;
            var gun = p.getInventory().getItem(0);
            if (gun == null || !"RAILGUN".equals(WeaponFactory.getWeaponId(plugin, gun))) continue;
            gun.editMeta(m -> { m.setItemModel(look == 0 ? null : NamespacedKey.minecraft(look == 1 ? "copper_hoe" : "netherite_hoe")); m.setEnchantmentGlintOverride(look == 2 ? true : null); });
            p.getInventory().setItem(0, gun);
        }
    }

    /** {@code /qc event <name>}: something of the show right now, or the kind of the next round. */
    public String forceEvent(String what) {
        if (!isCombatEnabled() || show == null) return "§cEr is geen ronde bezig.";
        String w = what.toUpperCase(Locale.ROOT);
        for (Variant v : Variant.values()) if (v.name().equals(w)) { forced = v; return "§aDe volgende ronde wordt: " + low(v); }
        for (Rule r : Rule.values()) if (r.name().equals(w)) { if (rule != null) return "§7Er geldt al een regel."; happen(nl.kmc.quake.models.RoundPlan.Event.RULE, r); return "§aDe zaal verandert: " + low(r); }
        for (var e : nl.kmc.quake.models.RoundPlan.Event.values()) if (e.name().equals(w)) { happen(e, null); return "§aGestart: " + low(e); }
        return "§cKies uit: " + String.join(", ", events());
    }

    public static List<String> events() {
        List<String> l = new ArrayList<>();
        for (var e : nl.kmc.quake.models.RoundPlan.Event.values()) l.add(low(e));
        for (Rule r : Rule.values()) l.add(low(r));
        for (Variant v : Variant.values()) if (v != Variant.NONE) l.add(low(v));
        return l;
    }

    private void updateBossBar() {
        if (bossBar == null) return;
        PlayerState top = players.values().stream().max(Comparator.comparingInt(PlayerState::getKills)).orElse(null);
        int target = plugin.getConfig().getInt("game.kill-target", 25);
        int topKills = top != null ? top.getKills() : 0;
        String leadName = top != null ? top.getName() : "Nobody";
        int min = remainingSeconds / 60, sec = remainingSeconds % 60;
        bossBar.setTitle(ChatColor.RED + "" + ChatColor.BOLD + "QuakeCraft §8| §e" + leadName
                + " §f" + topKills + "/" + target + " §8| §b" + String.format("%02d:%02d", min, sec));
        bossBar.setProgress(Math.max(0, Math.min(1.0, (double) topKills / target)));
    }

    private void returnToLobby() {
        Location lobby = plugin.getKmcCore().getArenaManager().getLobby();
        players.keySet().forEach(uuid -> {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null) return;
            GamePlayerUtil.resetPlayer(p);
            nl.kmc.game.api.GamePlayerUtil.teleportToLobby(p, lobby);
        });
    }

}
