package nl.kmc.elytra.managers;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.core.domain.PointAward;
import nl.kmc.game.api.*;
import nl.kmc.game.api.GamePlayerUtil;
import nl.kmc.elytra.ElytraEndriumPlugin;
import nl.kmc.elytra.models.BoostHoop;
import nl.kmc.elytra.models.Checkpoint;
import nl.kmc.elytra.models.RunnerState;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.*;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;

import java.util.*;

/**
 * V2 Elytra Endrium manager — players race through checkpoints while gliding.
 *
 * <p>Crash detection respawns players at their last checkpoint. Points awarded
 * per checkpoint hit and for finishing. First to complete all checkpoints wins,
 * or highest score when time runs out.
 */
public final class ElytraEndriumGameManagerV2 extends BaseGameManager {

    private final ElytraEndriumPlugin plugin;

    private final Map<UUID, RunnerState> runners      = new LinkedHashMap<>();
    private final Map<UUID, Long>        groundedAt   = new HashMap<>();
    private final Map<UUID, Long>        boostCooldown = new HashMap<>();
    private final Map<UUID, Long>        cpCooldown    = new HashMap<>();
    private final List<UUID>             finishOrder   = new ArrayList<>();

    private BukkitTask gameTimerTask;
    private BukkitTask crashCheckTask;
    private BukkitTask cpPollTask;
    private final Map<UUID, Location> lastPollPos = new HashMap<>();
    private final Map<UUID, Long> returnCooldown = new HashMap<>();
    private BukkitTask finishGraceTask;
    private BossBar    bossBar;
    private int        remainingSeconds;
    private long       gameStartMs;
    private final java.util.Map<UUID, Long> splitStart = new java.util.HashMap<>();
    private StandardStartFlow startFlow;

    public ElytraEndriumGameManagerV2(ElytraEndriumPlugin plugin, GameRegistration reg, StatisticsService stats) {
        super(plugin, reg, stats);
        this.plugin = plugin;
    }

    @Override
    protected void onPrepare() {
        runners.clear();
        finishOrder.clear();
        groundedAt.clear();
        boostCooldown.clear();
        cpCooldown.clear();

        Location launch = plugin.getCourseManager().getLaunchSpawn();
        PotionEffectType jumpType;
        try { jumpType = RegistryAccess.registryAccess().getRegistry(RegistryKey.MOB_EFFECT)
                .get(NamespacedKey.minecraft("jump_boost")); } catch (Exception e) { jumpType = null; }
        int countdownSec = plugin.getConfig().getInt("game.countdown-seconds", 15);

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.teleport(launch != null ? launch : p.getLocation());
            GamePlayerUtil.resetPlayer(p);
            equipElytra(p);
            int ticks = countdownSec * 20;
            GamePlayerUtil.freezePlayer(p, ticks);
            nl.kmc.game.api.GamePlayerUtil.freezeJump(p, ticks);
            runners.put(p.getUniqueId(), new RunnerState(p.getUniqueId(), p.getName()));
        }

        bossBar = Bukkit.createBossBar(ChatColor.YELLOW + "" + ChatColor.BOLD + "Elytra Endrium",
                BarColor.YELLOW, BarStyle.SOLID);
        Bukkit.getOnlinePlayers().forEach(bossBar::addPlayer);

        List<Player> parts = runners.keySet().stream()
                .map(Bukkit::getPlayer).filter(Objects::nonNull).toList();

        startFlow = new StandardStartFlow(plugin, api, registration.getId(),
                () -> getState().isRunning(), this::broadcast,
                new StandardStartFlow.Callbacks() {
                    @Override public List<Player> participants() { return parts; }
                    @Override public String introTitle() { return "§6§lELYTRA ENDRIUM"; }
                    @Override public String introSubtitle() { return "@ee.intro-sub"; }
                    @Override public List<String> defaultTutorialMessages() {
                        return List.of("@ee.tut.1", "@ee.tut.2", "@ee.tut.3", "@ee.tut.4");
                    }
                    @Override public Location flyoverCenter() { return launch; }
                    @Override public void onFinished() { beginFlight(); }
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

    private void beginFlight() {
        gameStartMs      = System.currentTimeMillis();
        splitStart.clear();
        remainingSeconds = plugin.getConfig().getInt("game.max-duration-seconds", 480);

        for (UUID uuid : runners.keySet()) {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null) continue;

            Vector facing = p.getLocation().getDirection();
            Vector launchVel = facing.normalize()
                    .multiply(plugin.getConfig().getDouble("game.launch-speed", 1.5));
            launchVel.setY(Math.max(launchVel.getY(), 0.5));
            p.setVelocity(launchVel);
            p.setGliding(true);

            p.sendTitle(api.tr(uuid, "ee.go.title"), api.tr(uuid, "ee.go.sub"), 0, 40, 10);
            applyRaceLook(p);
        }

        bossBar.setColor(BarColor.GREEN);
        updateBossBar();

        gameTimerTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (tournamentPaused()) return;
            remainingSeconds--;
            updateBossBar();
            if (remainingSeconds <= 0) end();
        }, 20L, 20L);

        crashCheckTask = Bukkit.getScheduler().runTaskTimer(plugin, this::checkAllCrashes, 10L, 10L);
        // Swept checkpoint detection every 2 ticks: a fast flight through several rings in a row never skips one.
        cpPollTask = Bukkit.getScheduler().runTaskTimer(plugin, this::pollCheckpoints, 2L, 2L);
    }

    @Override
    protected void onGameEnd() {
        if (cpPollTask != null) { cpPollTask.cancel(); cpPollTask = null; }
        if (finishGraceTask != null) { finishGraceTask.cancel(); finishGraceTask = null; }
        lastPollPos.clear();
        for (UUID id : runners.keySet()) {
            Player rp = Bukkit.getPlayer(id);
            if (rp != null) nl.kmc.game.api.FeetOnlyVisibility.clear(rp);
        }
        if (gameTimerTask  != null) { gameTimerTask.cancel();  gameTimerTask  = null; }
        if (crashCheckTask != null) { crashCheckTask.cancel(); crashCheckTask = null; }
        if (bossBar        != null) { bossBar.removeAll();     bossBar        = null; }
        if (startFlow      != null) { startFlow.cancel();      startFlow      = null; }

        // Rank: finished players by time, then unfinished by checkpoint count then total points
        List<RunnerState> ranked = new ArrayList<>(runners.values());
        ranked.sort((a, b) -> {
            if (a.isFinished() != b.isFinished()) return a.isFinished() ? -1 : 1;
            if (a.isFinished()) return Long.compare(a.getFinishTimeMs(), b.getFinishTimeMs());
            if (a.getHighestCheckpoint() != b.getHighestCheckpoint())
                return Integer.compare(b.getHighestCheckpoint(), a.getHighestCheckpoint());
            return Integer.compare(b.getTotalPoints(), a.getTotalPoints());
        });

        List<UUID> orderedUUIDs = new ArrayList<>();
        String winnerDesc = ranked.isEmpty() ? "No winner" : ranked.get(0).getName();
        UUID mvpUuid = ranked.isEmpty() ? null : ranked.get(0).getUuid();
        String mvpName = ranked.isEmpty() ? null : ranked.get(0).getName();

        for (int i = 0; i < ranked.size(); i++) {
            RunnerState rs = ranked.get(i);
            orderedUUIDs.add(rs.getUuid());
            api.points().awardPlayerPlacement(rs.getUuid(), i + 1, ranked.size(), registration.getId());
            api.games().recordGameParticipation(rs.getUuid(), rs.getName(), registration.getId(), i == 0);
        }

        returnToLobby();
        runners.clear();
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
        RunnerState rs = runners.get(player.getUniqueId());
        if (rs != null) {
            s.extra.put("checkpoints", rs.getHighestCheckpoint());
            s.extra.put("score", rs.getTotalPoints());
        }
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
    protected java.util.List<String> getScoreboardLines(org.bukkit.entity.Player viewer) {
        if (!getState().isRunning()) return defaultScoreboardLines(viewer);
        java.util.UUID id = viewer.getUniqueId();
        java.util.List<String> l = new java.util.ArrayList<>();
        l.add(api.tr(id, "sb.common.time", String.format("%02d:%02d", remainingSeconds / 60, remainingSeconds % 60)));
        int totalCp = plugin.getCourseManager().getCheckpoints().size();
        RunnerState me = runners.get(id);
        if (me != null) {
            l.add("");
            l.add(totalCp > 0 ? api.tr(id, "sb.elytra.checkpoints-of", me.getHighestCheckpoint(), totalCp)
                              : api.tr(id, "sb.elytra.checkpoints", me.getHighestCheckpoint()));
            l.add(me.isFinished() ? api.tr(id, "sb.elytra.finished") : api.tr(id, "sb.elytra.flying"));
            String gap = raceGapLine(id);
            if (gap != null) l.add(gap);
            l.add(api.tr(id, "sb.common.points", me.getTotalPoints()));
        }
        return l;
    }

    /** Live position vs. the leader: ranked by checkpoints reached, then distance to the next one. */
    private String raceGapLine(UUID viewer) {
        List<RaceGapIndicator.Racer> racers = new ArrayList<>();
        for (RunnerState rs : runners.values()) {
            Player p = Bukkit.getPlayer(rs.getUuid());
            if (p == null) continue;
            double dist = 0;
            Checkpoint next = plugin.getCourseManager().getCheckpoint(rs.getHighestCheckpoint() + 1);
            if (!rs.isFinished() && next != null && next.getPos1() != null && next.getPos2() != null
                    && p.getWorld().equals(next.getPos1().getWorld())) {
                Location center = next.getPos1().clone().add(next.getPos2()).multiply(0.5);
                dist = p.getLocation().distance(center);
            }
            racers.add(new RaceGapIndicator.Racer(rs.getUuid(), rs.getHighestCheckpoint(), dist, rs.isFinished()));
        }
        return RaceGapIndicator.lineFor(viewer, racers);
    }

    @Override
    protected ArenaValidator getArenaValidator() {
        return new ArenaValidator() {
            @Override public String getGameName() { return "Elytra Endrium"; }
            @Override public ValidationResult validate() {
                ValidationResult r = new ValidationResult();
                if (!plugin.getCourseManager().isReady())
                    r.addError("Elytra course not ready: " + plugin.getCourseManager().getReadinessReport());
                return r;
            }
        };
    }

    // ── Public API ────────────────────────────────────────────────────────────

    public void handleCheckpointEntry(Player p, Checkpoint cp) {
        if (!getState().isRunning()) return;
        RunnerState rs = runners.get(p.getUniqueId());
        if (rs == null || rs.isFinished()) return;

        int expectedNext = rs.getHighestCheckpoint() + 1;
        if (cp.getIndex() != expectedNext) return;

        boolean newProgress = rs.reach(cp.getIndex(), cp.getPoints());
        if (!newProgress) return;

        api.points().givePoints(p.getUniqueId(), cp.getPoints(), PointAward.Reason.OBJECTIVE, registration.getId());

        // Sector record: time since the previous checkpoint (or the launch).
        long nowMs = System.currentTimeMillis();
        long from = splitStart.getOrDefault(p.getUniqueId(), gameStartMs);
        if (from > 0) api.games().recordSector(registration.getId(), "Elytra Endrium", cp.getIndex(),
                p.getUniqueId(), p.getName(), nowMs - from);
        splitStart.put(p.getUniqueId(), nowMs);

        Checkpoint finish = plugin.getCourseManager().getFinish();
        if (finish != null && cp.getIndex() == finish.getIndex()) {
            handleFinish(p, rs);
        } else {
            p.sendActionBar(net.kyori.adventure.text.Component.text(
                    api.tr(p.getUniqueId(), "ee.cp-reached", cp.getDisplayName(), cp.getPoints())));
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.5f);
        }
        updateBossBar();
    }

    public void handleBoostEntry(Player p, BoostHoop hoop) {
        if (!getState().isRunning()) return;
        if (runners.get(p.getUniqueId()) == null) return;

        long now = System.currentTimeMillis();
        Long expire = boostCooldown.get(p.getUniqueId());
        if (expire != null && now < expire) return;
        boostCooldown.put(p.getUniqueId(), now + 1000);

        Vector boost = hoop.computeBoostVelocity(p.getLocation().getDirection());
        p.setVelocity(p.getVelocity().add(boost));
        p.setGliding(true);
        p.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1f, 1.5f);
    }

    public Map<UUID, RunnerState> getRunnersMap() { return Collections.unmodifiableMap(runners); }

    // ── Internals ─────────────────────────────────────────────────────────────

    private void handleFinish(Player p, RunnerState rs) {
        int placement = finishOrder.size() + 1;
        rs.markFinished(placement);
        finishOrder.add(p.getUniqueId());

        long elapsedMs = System.currentTimeMillis() - gameStartMs;
        api.games().recordSector(registration.getId(), "Elytra Endrium", 0, p.getUniqueId(), p.getName(), elapsedMs);
        api.games().recordHighlight(p.getUniqueId(), "racer", Math.max(1, runners.size() - placement + 1), registration.getId());
        api.games().announceFinish(p.getUniqueId(), placement, runners.size(), registration.getId());
        int finishBonus = plugin.getConfig().getInt("points.finish-bonus", 200);
        api.points().givePoints(p.getUniqueId(), finishBonus, PointAward.Reason.OBJECTIVE, registration.getId());

        tellKey("ee.finished", p.getName(), placement, formatMs(elapsedMs), finishBonus);
        p.sendTitle("§6§l#" + placement, api.tr(p.getUniqueId(), "ee.time", formatMs(elapsedMs)), 10, 60, 20);
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        nl.kmc.core.Ghosts.apply(p);

        if (plugin.getConfig().getBoolean("game.end-on-first-finish", false)) { end(); return; }
        if (finishOrder.size() == 1 && finishGraceTask == null) {
            int grace = plugin.getConfig().getInt("game.finish-grace-seconds", 60);
            if (grace > 0 && runners.size() > 1) {
                tellKey("ee.grace", grace);
                finishGraceTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (getState().isRunning()) { tellKey("ee.time-up"); end(); }
                }, grace * 20L);
            }
        }
        if (finishOrder.size() >= runners.size()) end();
    }

    private void checkAllCrashes() {
        if (!getState().isRunning()) return;
        long now = System.currentTimeMillis();
        long graceMs = plugin.getConfig().getLong("game.ground-grace-ms", 1500);

        for (UUID uuid : runners.keySet()) {
            RunnerState rs = runners.get(uuid);
            if (rs == null || rs.isFinished()) continue;
            Player p = Bukkit.getPlayer(uuid);
            if (p == null || nl.kmc.core.Ghosts.isOut(p)) continue;

            boolean grounded = p.isOnGround() || p.isInWater() || p.isInLava();
            if (grounded) {
                Long since = groundedAt.get(uuid);
                if (since == null) {
                    groundedAt.put(uuid, now);
                } else if (now - since >= graceMs) {
                    handleCrash(p, rs);
                    groundedAt.remove(uuid);
                }
            } else {
                groundedAt.remove(uuid);
                if (!p.isGliding() && p.getInventory().getChestplate() != null
                        && p.getInventory().getChestplate().getType() == Material.ELYTRA) {
                    p.setGliding(true);
                }
            }
        }
    }

    private void handleCrash(Player p, RunnerState rs) {
        rs.recordCrash();
        Location respawn = rs.getHighestCheckpoint() <= 0 ? plugin.getCourseManager().getLaunchSpawn()
                : plugin.getCourseManager().getCheckpoint(rs.getHighestCheckpoint()) != null
                ? plugin.getCourseManager().getCheckpoint(rs.getHighestCheckpoint()).getRespawn()
                : plugin.getCourseManager().getLaunchSpawn();

        nl.kmc.core.Ghosts.apply(p);
        p.getInventory().clear();
        p.setHealth(20); p.setFoodLevel(20);
        p.setFireTicks(0); p.setFallDistance(0);
        p.sendTitle(api.tr(p.getUniqueId(), "ee.crash.title"), api.tr(p.getUniqueId(), "ee.crash.sub"), 0, 25, 5);

        final Location finalRespawn = respawn;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!getState().isRunning() || rs.isFinished()) return;
            p.teleport(finalRespawn != null ? finalRespawn : p.getLocation());
            p.setGameMode(GameMode.ADVENTURE);
            p.setHealth(20); p.setFoodLevel(20);
            p.setFireTicks(0); p.setFallDistance(0);
            p.getActivePotionEffects().forEach(e -> p.removePotionEffect(e.getType()));
            equipElytra(p);
            applyRaceLook(p);

            Vector facing = finalRespawn != null ? finalRespawn.getDirection().normalize() : new Vector(0, 1, 0);
            Vector relaunch = facing.multiply(plugin.getConfig().getDouble("game.relaunch-speed", 1.2));
            relaunch.setY(Math.max(relaunch.getY(), 0.4));
            p.setVelocity(relaunch);
            p.setGliding(true);
        }, 20L);
    }

    // ── Race look, return-to-checkpoint item, swept checkpoint polling ───────

    private static final String RETURN_KEY = "ee_return_item";

    /** Boots-only look + the "back to previous checkpoint" item in slot 8. */
    private void applyRaceLook(Player p) {
        var team = plugin.getKmcCore().getTeamManager().getTeamByPlayer(p.getUniqueId());
        nl.kmc.game.api.FeetOnlyVisibility.apply(p, team != null ? team.getColor() : null);
        ItemStack item = new ItemStack(Material.HEART_OF_THE_SEA);
        var meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(api.tr(p.getUniqueId(), "ee.return.name"));
            meta.setLore(java.util.List.of(api.tr(p.getUniqueId(), "ee.return.lore1"),
                    api.tr(p.getUniqueId(), "ee.return.lore2")));
            meta.getPersistentDataContainer().set(new NamespacedKey(plugin, RETURN_KEY),
                    org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
            item.setItemMeta(meta);
        }
        p.getInventory().setItem(8, item);
    }

    public boolean isReturnItem(ItemStack it) {
        return it != null && it.hasItemMeta() && it.getItemMeta().getPersistentDataContainer()
                .has(new NamespacedKey(plugin, RETURN_KEY), org.bukkit.persistence.PersistentDataType.BYTE);
    }

    /** Sends the runner back to their last reached checkpoint (or the launch spawn) and relaunches them. */
    public void returnToCheckpoint(Player p) {
        if (!getState().isRunning()) return;
        RunnerState rs = runners.get(p.getUniqueId());
        if (rs == null || rs.isFinished()) return;
        long now = System.currentTimeMillis();
        Long until = returnCooldown.get(p.getUniqueId());
        if (until != null && now < until) return;
        returnCooldown.put(p.getUniqueId(), now + 3000);

        Checkpoint cp = rs.getHighestCheckpoint() <= 0 ? null
                : plugin.getCourseManager().getCheckpoint(rs.getHighestCheckpoint());
        Location dest = cp != null ? cp.getRespawn() : plugin.getCourseManager().getLaunchSpawn();
        if (dest == null) return;
        p.teleport(dest);
        p.setFallDistance(0f);
        Vector facing = dest.getDirection().normalize();
        Vector v = facing.multiply(plugin.getConfig().getDouble("game.relaunch-speed", 1.2));
        v.setY(Math.max(v.getY(), 0.4));
        p.setVelocity(v);
        p.setGliding(true);
        p.sendActionBar(net.kyori.adventure.text.Component.text(api.tr(p.getUniqueId(), "ee.return.done",
                cp != null ? cp.getDisplayName() : api.tr(p.getUniqueId(), "ee.start"))));
    }

    /**
     * Every 2 ticks: samples the path from the last position to the current one, so a runner flying quickly
     * through several checkpoint rings in a row registers every one (move events alone skip them).
     */
    private void pollCheckpoints() {
        if (!getState().isRunning()) return;
        for (UUID id : new ArrayList<>(runners.keySet())) {
            RunnerState rs = runners.get(id);
            Player p = Bukkit.getPlayer(id);
            if (rs == null || rs.isFinished() || p == null || !p.isOnline() || nl.kmc.core.Ghosts.isOut(p)) continue;
            Location now = p.getLocation();
            Location prev = lastPollPos.put(id, now);
            if (prev == null || prev.getWorld() != now.getWorld()) prev = now;

            double dist = prev.distance(now);
            int steps = (int) Math.min(40, Math.ceil(dist));   // one sample per block along the path
            for (int s = 0; s <= Math.max(1, steps); s++) {
                double t = steps == 0 ? 1.0 : (double) s / Math.max(1, steps);
                Location sample = prev.clone().add(now.clone().subtract(prev).toVector().multiply(t));
                Checkpoint cp = plugin.getCourseManager().findCheckpointAt(sample);
                if (cp != null) handleCheckpointEntry(p, cp);
                var hoop = plugin.getCourseManager().findBoostAt(sample);
                if (hoop != null) handleBoostEntry(p, hoop);
                if (rs.isFinished()) break;
            }
        }
    }

    private void equipElytra(Player p) {
        ItemStack elytra = new ItemStack(Material.ELYTRA);
        var meta = elytra.getItemMeta();
        if (meta != null) { meta.setUnbreakable(true); elytra.setItemMeta(meta); }
        p.getInventory().setChestplate(elytra);
    }

    private void updateBossBar() {
        if (bossBar == null) return;
        int finished = finishOrder.size();
        int min = remainingSeconds / 60, sec = remainingSeconds % 60;
        int total = plugin.getConfig().getInt("game.max-duration-seconds", 480);
        bossBar.setTitle(ChatColor.YELLOW + "" + ChatColor.BOLD + "Elytra Endrium §8| §e"
                + finished + "/" + runners.size() + " ✔ §8| §b" + String.format("%02d:%02d", min, sec));
        bossBar.setProgress(Math.max(0, Math.min(1.0, (double) remainingSeconds / total)));
    }

    private void returnToLobby() {
        Location lobby = plugin.getKmcCore().getArenaManager().getLobby();
        runners.keySet().forEach(uuid -> {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null) return;
            GamePlayerUtil.resetPlayer(p);
            p.setGliding(false);
            nl.kmc.game.api.GamePlayerUtil.teleportToLobby(p, lobby);
        });
    }

    private static String formatMs(long ms) {
        return String.format("%02d:%02d", ms / 60000, (ms % 60000) / 1000);
    }

}
