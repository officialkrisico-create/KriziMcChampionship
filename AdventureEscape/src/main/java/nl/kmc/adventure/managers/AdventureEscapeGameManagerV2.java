package nl.kmc.adventure.managers;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.game.api.*;
import nl.kmc.adventure.AdventureEscapePlugin;
import nl.kmc.adventure.models.RacerData;
import nl.kmc.stats.service.StatisticsService;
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
 * V2 Adventure Escape manager — multi-lap racing with checkpoints.
 *
 * <p>First player to complete all configured laps wins. Points awarded per
 * lap and per finish placement. Non-finishers ranked by laps + progress.
 */
public final class AdventureEscapeGameManagerV2 extends BaseGameManager {

    private final AdventureEscapePlugin plugin;

    private final Map<UUID, RacerData> racers      = new LinkedHashMap<>();
    private final List<UUID>           finishOrder = new ArrayList<>();

    private BukkitTask tickTask;
    private BukkitTask timeLimitTask;
    private BossBar    bossBar;
    private StandardStartFlow startFlow;

    /** True from "GO!" until the game ends — the old RaceManager-gated listeners key off this. */
    private volatile boolean raceLive;
    private BukkitTask pollTask;
    private BukkitTask graceTask;
    private final Map<UUID, Location> polled = new HashMap<>();
    private final RaceGates gates;
    private final nl.kmc.game.api.RaceOrder order = new nl.kmc.game.api.RaceOrder();

    public AdventureEscapeGameManagerV2(AdventureEscapePlugin plugin, GameRegistration reg, StatisticsService stats) {
        super(plugin, reg, stats);
        this.plugin = plugin;
        this.gates = new RaceGates(plugin);
    }

    @Override
    protected void onPrepare() {
        racers.clear();
        finishOrder.clear();
        order.clear();

        List<Location> grid = plugin.getArenaManager().getShuffledSpawns();
        List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());

        for (int i = 0; i < online.size(); i++) {
            Player p = online.get(i);
            Location spawn = grid.isEmpty() ? p.getLocation() : grid.get(i % grid.size());
            nl.kmc.game.api.GamePlayerUtil.safeTeleport(p, spawn);
            p.setGameMode(GameMode.ADVENTURE);
            p.getInventory().clear();
            p.setHealth(20); p.setFoodLevel(20);

            // Freezing is handled by StandardStartFlow (lasts through intro/flyover/countdown).
            racers.put(p.getUniqueId(), new RacerData(p.getUniqueId(), p.getName()));
        }

        bossBar = Bukkit.createBossBar(ChatColor.GREEN + "" + ChatColor.BOLD + "Adventure Escape",
                BarColor.GREEN, BarStyle.SOLID);
        Bukkit.getOnlinePlayers().forEach(bossBar::addPlayer);

        List<Player> parts = racers.keySet().stream()
                .map(Bukkit::getPlayer).filter(Objects::nonNull).toList();
        Location center = !grid.isEmpty() ? grid.get(0) : null;

        startFlow = new StandardStartFlow(plugin, api, registration.getId(),
                () -> getState().isRunning(), this::broadcast,
                new StandardStartFlow.Callbacks() {
                    @Override public List<Player> participants() { return parts; }
                    @Override public String introTitle() { return "§a§lADVENTURE ESCAPE"; }
                    @Override public String introSubtitle() { return "@ae.intro-sub"; }
                    @Override public List<String> defaultTutorialMessages() {
                        return List.of("@ae.tut.1", "@ae.tut.2", "@ae.tut.3", "@ae.tut.4");
                    }
                    @Override public Location flyoverCenter() { return center; }
                    @Override public void onFinished() { beginRace(); }
                });
        startFlow.prepareAndFreeze();
    }

    @Override
    protected void onCountdownStart() {
        // Presentation (intro/flyover/tutorial/countdown) runs from onGameStart instead.
    }

    @Override
    protected void onGameStart() {
        startFlow.start();
    }

    private void beginRace() {
        raceLive = true;
        long now = System.currentTimeMillis();

        for (RacerData rd : racers.values()) {
            rd.markRaceStart(now);
            rd.startFirstLap(now);
            Player p = Bukkit.getPlayer(rd.getUuid());
            if (p == null) continue;
            // Only the boots show: invisible racers in team-coloured boots.
            var team = plugin.getKmcCore().getTeamManager().getTeamByPlayer(p.getUniqueId());
            nl.kmc.game.api.FeetOnlyVisibility.apply(p, team != null ? team.getColor() : null);
            p.sendTitle(ChatColor.GREEN + "" + ChatColor.BOLD + "GO!",
                    api.tr(p.getUniqueId(), "ae.go-sub"), 0, 40, 10);
        }

        bossBar.setColor(BarColor.GREEN);
        bossBar.setTitle(ChatColor.GREEN + "🏁 RACE ACTIVE");

        polled.clear();
        gates.start();
        if (plugin.getCheckpointManager() != null) plugin.getCheckpointManager().resetAllRacerState();
        if (plugin.getTrialKeyManager() != null) {
            plugin.getTrialKeyManager().onRaceStart(
                    racers.keySet().stream().map(Bukkit::getPlayer).filter(Objects::nonNull).toList());
        }

        // Position poll every 2 ticks: finish / checkpoints / effect blocks also work for bots and teleports
        // (neither fires move events) and for generous effect-block overlap.
        pollTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!raceLive) return;
            for (UUID id : new ArrayList<>(racers.keySet())) {
                Player p = Bukkit.getPlayer(id);
                if (p == null || !p.isOnline()) continue;
                // look along the whole way since the last time: a rocket or a trident is faster than a gate is thick
                Location here = p.getLocation(), before = polled.put(id, here);
                if (before != null && before.getWorld() == here.getWorld() && before.distanceSquared(here) < 100) {
                    int steps = (int) Math.ceil(before.distance(here) / 0.7);
                    var step = here.toVector().subtract(before.toVector()).multiply(1.0 / Math.max(1, steps));
                    for (int i = 1; i < steps; i++) plugin.getLineCrossListener().check(p, before.clone().add(step.clone().multiply(i)));
                }
                plugin.getLineCrossListener().check(p, here);
                plugin.getBlockStepListener().check(p);
            }
        }, 2L, 2L);

        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            long t = System.currentTimeMillis();
            racers.values().forEach(rd -> rd.tickUpdate(t));
            gates.update(racers.values());
            if (plugin.getCheckpointManager() != null)
                plugin.getCheckpointManager().tickCheckpointDetection(racers.keySet());
        }, 20L, 10L);

        int maxDuration = plugin.getConfig().getInt("game.max-duration-seconds", 600);
        if (maxDuration > 0) {
            timeLimitTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (getState().isRunning()) { tellKey("ae.time-up"); end(); }
            }, maxDuration * 20L);
        }
    }

    @Override
    protected void onGameEnd() {
        raceLive = false;
        gates.stop();
        if (graceTask != null) { graceTask.cancel(); graceTask = null; }
        if (pollTask != null) { pollTask.cancel(); pollTask = null; }
        for (UUID id : racers.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) nl.kmc.game.api.FeetOnlyVisibility.clear(p);
        }
        if (plugin.getTrialKeyManager() != null) plugin.getTrialKeyManager().onRaceEnd();
        if (plugin.getCheckpointManager() != null) plugin.getCheckpointManager().resetAllRacerState();
        if (tickTask     != null) { tickTask.cancel();      tickTask      = null; }
        if (timeLimitTask != null) { timeLimitTask.cancel(); timeLimitTask = null; }
        if (bossBar       != null) { bossBar.removeAll();    bossBar       = null; }
        if (startFlow     != null) { startFlow.cancel();     startFlow     = null; }

        List<RacerData> ranked = ranking();
        ranked.stream().filter(rd -> rd.getBestLapMs() > 0).min(Comparator.comparingLong(RacerData::getBestLapMs)).ifPresent(rd -> {
            pay(rd.getUuid(), "fastest");
            tellKey("ae.fastest-lap", rd.getName(), RacerData.formatMs(rd.getBestLapMs()), api.points().worth(registration.getId(), "fastest"));
        });

        List<UUID> orderedUUIDs = new ArrayList<>();
        String winnerDesc = ranked.isEmpty() ? "No winner" : ranked.get(0).getName();
        UUID mvpUuid = ranked.isEmpty() ? null : ranked.get(0).getUuid();
        String mvpName = winnerDesc;

        for (int i = 0; i < ranked.size(); i++) {
            RacerData rd = ranked.get(i);
            orderedUUIDs.add(rd.getUuid());
            api.games().recordGameParticipation(rd.getUuid(), rd.getName(), registration.getId(), i == 0);
        }

        returnToLobby();
        racers.clear();
        fireResult(winnerDesc, mvpUuid, mvpName, orderedUUIDs);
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
        RacerData rd = racers.get(player.getUniqueId());
        if (rd != null) s.extra.put("laps", rd.getLapsCompleted());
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
    protected java.util.List<String> getScoreboardLines(Player viewer) {
        if (!getState().isRunning()) return defaultScoreboardLines(viewer);
        java.util.UUID id = viewer.getUniqueId();
        java.util.List<String> l = new java.util.ArrayList<>();
        RacerData me = racers.get(id);
        if (me != null) {
            l.add(api.tr(id, "sb.ae.place", ranking().indexOf(me) + 1, racers.size()));
            l.add(api.tr(id, "sb.ae.your-laps", me.getLapsCompleted()));
            l.add(me.hasFinished() ? api.tr(id, "sb.ae.finished") : api.tr(id, "sb.ae.busy"));
            l.add("");
        }
        l.add(api.tr(id, "sb.ae.top"));
        ranking().stream()
                .limit(5)
                .forEach(r -> l.add(api.tr(id, "sb.ae.entry", r.getName(), r.getLapsCompleted())));
        return l;
    }

    @Override
    protected ArenaValidator getArenaValidator() {
        return new ArenaValidator() {
            @Override public String getGameName() { return "Adventure Escape"; }
            @Override public ValidationResult validate() {
                ValidationResult r = new ValidationResult();
                if (!plugin.getArenaManager().isReady())
                    r.addError("Adventure Escape arena not ready: " + plugin.getArenaManager().getReadinessReport());
                return r;
            }
        };
    }

    // ── Public API ────────────────────────────────────────────────────────────

    /** Finishers by their time, then whoever is furthest: laps, checkpoints, distance to the next one. */
    public List<RacerData> ranking() {
        Map<UUID, Double> left = new HashMap<>();
        for (RacerData rd : racers.values()) left.put(rd.getUuid(), toNext(rd));
        List<RacerData> l = new ArrayList<>(racers.values());
        l.sort((a, b) -> {
            if (a.hasFinished() != b.hasFinished()) return a.hasFinished() ? -1 : 1;
            if (a.hasFinished()) return Integer.compare(a.getPlacement(), b.getPlacement());
            if (a.getLapsCompleted() != b.getLapsCompleted()) return Integer.compare(b.getLapsCompleted(), a.getLapsCompleted());
            if (a.getLastCheckpointIndex() != b.getLastCheckpointIndex()) return Integer.compare(b.getLastCheckpointIndex(), a.getLastCheckpointIndex());
            return Double.compare(left.get(a.getUuid()), left.get(b.getUuid()));
        });
        return l;
    }

    private double toNext(RacerData rd) {
        Player p = Bukkit.getPlayer(rd.getUuid());
        Location a = plugin.getArenaManager().getFinishPos1(), b = plugin.getArenaManager().getFinishPos2();
        for (var c : plugin.getArenaManager().getCheckpoints()) if (c.getIndex() == rd.getLastCheckpointIndex() + 1) { a = c.getPos1(); b = c.getPos2(); }
        if (p == null || a == null || b == null || a.getWorld() != p.getWorld()) return Double.MAX_VALUE;
        return p.getLocation().distance(a.clone().add(b).multiply(0.5));
    }

    public boolean isRaceLive() { return raceLive; }

    public List<UUID> getFinishOrder() { return Collections.unmodifiableList(finishOrder); }

    public void onPlayerCrossFinish(Player player) {
        if (!raceLive || !getState().isRunning()) return;
        RacerData rd = racers.get(player.getUniqueId());
        if (rd == null || rd.hasFinished()) return;

        long now = System.currentTimeMillis();
        boolean clean = !rd.fellThisLap();
        long lapTime = rd.completeLap(now);
        if (lapTime > 0) api.games().recordSector(registration.getId(), "Adventure Escape", 0,
                player.getUniqueId(), player.getName(), lapTime);
        int targetLaps = plugin.getArenaManager().getLaps();

        UUID id = rd.getUuid();
        pay(id, "lap");
        if (clean) pay(id, "clean");
        if (rd.faster(lapTime)) pay(id, "faster");
        var pass = order.pass(id, gate(rd.getLapsCompleted(), 0));
        if (pass != null && pass.place() == 1) pay(id, "lead");
        if (rd.getLapsCompleted() == targetLaps - 1) rd.setPlaceAtLastLap(order.place(id));

        if (rd.getLapsCompleted() >= targetLaps) {
            int placement = finishOrder.size() + 1;
            rd.markFinished(now, placement);
            finishOrder.add(rd.getUuid());
            api.games().recordHighlight(rd.getUuid(), "racer",
                    Math.max(1, racers.size() - placement + 1), registration.getId());
            api.games().announceFinish(rd.getUuid(), placement, racers.size(), registration.getId());

            pay(id, "finish");
            if (rd.getPlaceAtLastLap() - placement >= 2) pay(id, "charge");

            tellKey("ae.finished", player.getName(), placement, RacerData.formatMs(rd.getTotalTimeMs()));
            player.sendTitle(ChatColor.GOLD + "#" + placement,
                    api.tr(player.getUniqueId(), "ae.time", RacerData.formatMs(rd.getTotalTimeMs())), 10, 60, 20);
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            nl.kmc.core.Ghosts.finished(player);

            if (finishOrder.size() == 1 && racers.size() > 1) {
                int grace = plugin.getConfig().getInt("game.finish-grace-seconds", 60);
                if (grace > 0) {
                    tellKey("ae.grace", grace);
                    graceTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        if (getState().isRunning()) { tellKey("ae.grace-over"); end(); }
                    }, grace * 20L);
                }
            }
            if (finishOrder.size() >= racers.size()) end();
        } else {
            tellKey("ae.lap", player.getName(), rd.getLapsCompleted(), targetLaps);
            boolean last = rd.getLapsCompleted() == targetLaps - 1;
            player.sendTitle(api.tr(player.getUniqueId(), last ? "ae.last-lap" : "ae.lap-title", rd.getLapsCompleted() + 1, targetLaps),
                    "§7" + RacerData.formatMs(lapTime), 0, 35, 10);
            player.playSound(player.getLocation(), last ? Sound.ENTITY_ENDER_DRAGON_GROWL : Sound.ENTITY_PLAYER_LEVELUP, last ? 0.5f : 1f, 1.4f);
        }
    }

    /** The number of a gate that keeps counting over the laps; checkpoint 0 is the start and finish line. */
    private int gate(int lapsDone, int checkpoint) { return lapsDone * (plugin.getArenaManager().getCheckpointCount() + 1) + checkpoint; }

    /** The next checkpoint of the lap: a point, and one for overtaking since the checkpoint before. */
    public void onCheckpoint(Player player, int index) {
        RacerData rd = racers.get(player.getUniqueId());
        if (!raceLive || rd == null || rd.hasFinished()) return;
        pay(rd.getUuid(), "checkpoint");
        var pass = order.pass(rd.getUuid(), gate(rd.getLapsCompleted(), index));
        if (pass != null && pass.gained() > 0) pay(rd.getUuid(), "overtake");
    }

    /** A shortcut skips checkpoints: they still count for who is in front of whom. */
    public void onShortcut(Player player, int from, int to) {
        RacerData rd = racers.get(player.getUniqueId());
        if (!raceLive || rd == null) return;
        for (int i = from + 1; i < to; i++) order.pass(rd.getUuid(), gate(rd.getLapsCompleted(), i));
    }

    public Map<UUID, RacerData> getRacers() { return Collections.unmodifiableMap(racers); }

    // ── Internals ─────────────────────────────────────────────────────────────

    private void returnToLobby() {
        Location lobby = plugin.getKmcCore().getArenaManager().getLobby();
        racers.keySet().forEach(uuid -> {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null) return;
            p.setGameMode(GameMode.ADVENTURE);
            p.getInventory().clear();
            p.getActivePotionEffects().forEach(e -> p.removePotionEffect(e.getType()));
            p.setHealth(20); p.setFoodLevel(20);
            nl.kmc.game.api.GamePlayerUtil.teleportToLobby(p, lobby);
        });
    }
}
