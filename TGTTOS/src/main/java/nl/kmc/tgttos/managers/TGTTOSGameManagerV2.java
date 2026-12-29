package nl.kmc.tgttos.managers;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.core.event.GameObjectiveEvent;
import nl.kmc.game.api.*;
import nl.kmc.tgttos.TGTTOSPlugin;
import nl.kmc.tgttos.models.Map;
import nl.kmc.tgttos.models.RunnerState;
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
 * V2 TGTTOS (That Guy Throws The Sheep) manager.
 *
 * <p>N rounds on rotating maps. Players race from start to finish.
 * Points awarded per round placement. No elimination — all players finish every round.
 */
public final class TGTTOSGameManagerV2 extends BaseGameManager {

    private final TGTTOSPlugin plugin;

    private final java.util.Map<UUID, RunnerState> runners = new LinkedHashMap<>();
    private final List<Map> rotation = new ArrayList<>();

    public enum MapPhase { RACING, COUNTDOWN }

    private int  currentMap;          // 1..mapsPerGame
    private int  mapFinishCounter;    // placement counter for the current map
    private int  countdownRemaining;  // seconds left in the dynamic-finish countdown
    private int  mapElapsed;          // seconds the current map has been running
    private int  finishThreshold;     // # finishers that triggers the countdown (50%)
    private MapPhase mapPhase = MapPhase.RACING;
    private boolean forcedFog;         // an admin asked for Fog of War on the next map (/tgttos chaos fog)
    private nl.kmc.tgttos.models.MapTwist activeTwist;   // this map's other twist (speed, leap, feather, dark, heavy), if it rolled one
    private nl.kmc.tgttos.models.MapVariant variant;     // another way to play this map, or null
    private BukkitTask nextMapTask;
    /** Finishers of this tick with how early in the tick they crossed: the order of the connections does not decide. */
    private final java.util.Map<UUID, Double> crossed = new LinkedHashMap<>();
    private final java.util.Map<UUID, Long> shovedAt = new HashMap<>();
    /** Who pushed somebody last, and when: a fall right after it counts for him. */
    private final java.util.Map<UUID, java.util.Map.Entry<UUID, Long>> shovedBy = new HashMap<>();
    private final java.util.Set<UUID> halfway = new java.util.HashSet<>();
    private final java.util.Map<UUID, Long> hintAt = new HashMap<>();
    private boolean fogOfWarActive;    // this map's random "restricted visibility" twist

    // Team-finish-bonus bookkeeping for the current map (see points.team-finish-bonus).
    private final java.util.Map<String, Integer> teamRemaining = new HashMap<>();
    private int teamFinishRank;

    private BukkitTask mapTickTask;
    private BossBar    bossBar;

    /** Everything on the map that moves or can be used: chickens, hammers, rings and what the players carry. */
    private final MapPlay play;

    public TGTTOSGameManagerV2(TGTTOSPlugin plugin, GameRegistration reg, StatisticsService stats) {
        super(plugin, reg, stats);
        this.plugin = plugin;
        this.play = new MapPlay(plugin, this);
        Bukkit.getPluginManager().registerEvents(play, plugin);
    }

    @Override
    protected void onPrepare() {
        runners.clear();
        crossed.clear();
        variant = null;
        activeTwist = null;
        if (nextMapTask != null) { nextMapTask.cancel(); nextMapTask = null; }
        rotation.clear();
        currentMap = 0;

        // Build shuffled rotation from configured maps
        rotation.addAll(plugin.getMapManager().getMaps().values());
        Collections.shuffle(rotation);

        for (Player p : Bukkit.getOnlinePlayers()) {
            runners.put(p.getUniqueId(), new RunnerState(p.getUniqueId(), p.getName()));
        }

        // Start line first: players are teleported to the first map NOW (frozen until GO), instead of standing
        // in the lobby until the countdown ends — a lobby that lies below the map's void floor made the first
        // move look like a "void fall".
        if (!rotation.isEmpty()) {
            List<Location> startSpawns = rotation.get(0).getStartSpawns();
            List<Player> everyone = new ArrayList<>(Bukkit.getOnlinePlayers());
            for (int i = 0; i < everyone.size(); i++) {
                Player p = everyone.get(i);
                if (!startSpawns.isEmpty()) {
                    nl.kmc.game.api.GamePlayerUtil.safeTeleport(p, startSlot(startSpawns, i));
                }
                p.setGameMode(GameMode.ADVENTURE);
                p.setHealth(20); p.setFoodLevel(20);
                nl.kmc.game.api.GamePlayerUtil.freezePlayer(p, 20 * 120);
                nl.kmc.game.api.GamePlayerUtil.freezeJump(p, 20 * 120);
            }
        }

        bossBar = Bukkit.createBossBar(ChatColor.YELLOW + "" + ChatColor.BOLD + "TGTTOS",
                BarColor.YELLOW, BarStyle.SOLID);
        Bukkit.getOnlinePlayers().forEach(bossBar::addPlayer);
    }

    @Override
    protected void onCountdownStart() {
        int maps = mapsPerGame();
        tellKey("tgttos.intro", maps);
    }

    @Override
    protected void onGameStart() {
        // Flyover over the first map (auto-generated orbit, or a recorded arena-tgttos route), then GO.
        Map first = rotation.isEmpty() ? null : rotation.get(0);
        List<Location> sp = first != null ? first.getStartSpawns() : List.of();
        if (sp.isEmpty() || sp.get(0).getWorld() == null) { beginMap(); return; }
        double x = 0, y = 0, z = 0;
        for (Location l : sp) { x += l.getX(); y += l.getY(); z += l.getZ(); }
        Location center = new Location(sp.get(0).getWorld(), x / sp.size(), y / sp.size(), z / sp.size());
        boolean played = api.cinematics().playArenaFlyover(registration.getId(),
                new ArrayList<>(Bukkit.getOnlinePlayers()), center,
                plugin.getConfig().getDouble("start-sequence.flyover-radius", 20.0),
                plugin.getConfig().getDouble("start-sequence.flyover-height", 0.0),
                () -> hostSceneThenMap(center));
        if (!played) hostSceneThenMap(center);
    }

    private int sceneGen;

    /** The host presents the game in the arena of the first map (when there is a host scene), then the first map starts. */
    private void hostSceneThenMap(Location center) {
        final int gen = ++sceneGen;
        boolean scene = nl.kmc.game.api.HostArenaScene.play(registration.getId(), center, Bukkit.getOnlinePlayers(), () -> {
            if (gen == sceneGen && getState().isRunning()) beginMap();
        });
        if (!scene && getState().isRunning()) beginMap();
    }

    @Override
    protected void onGameEnd() {
        sceneGen++;
        nl.kmc.game.api.HostArenaScene.cancel(registration.getId());
        if (mapTickTask != null) { mapTickTask.cancel(); mapTickTask = null; }
        if (nextMapTask != null) { nextMapTask.cancel(); nextMapTask = null; }
        crossed.clear();
        play.clear();
        if (bossBar     != null) { bossBar.removeAll();  bossBar     = null; }

        // Final standings after all maps: rank by accumulated map score, tiebreak
        // on average placement (lower is better), then maps won.
        List<RunnerState> ranked = new ArrayList<>(runners.values());
        ranked.sort((a, b) -> {
            if (a.getTotalPoints() != b.getTotalPoints()) return Integer.compare(b.getTotalPoints(), a.getTotalPoints());
            double pa = a.getAveragePlacement() == 0 ? 999 : a.getAveragePlacement();
            double pb = b.getAveragePlacement() == 0 ? 999 : b.getAveragePlacement();
            if (pa != pb) return Double.compare(pa, pb);
            return Integer.compare(b.getMapsWon(), a.getMapsWon());
        });

        broadcastFinalStandings(ranked);

        List<UUID> finishOrder = new ArrayList<>();
        String winnerDesc = ranked.isEmpty() ? "No winner" : ranked.get(0).getName();
        UUID mvpUuid = ranked.isEmpty() ? null : ranked.get(0).getUuid();
        String mvpName = ranked.isEmpty() ? null : ranked.get(0).getName();

        for (int i = 0; i < ranked.size(); i++) {
            RunnerState rs = ranked.get(i);
            finishOrder.add(rs.getUuid());
            api.games().recordGameParticipation(rs.getUuid(), rs.getName(), registration.getId(), i == 0);
        }

        returnToLobby();
        runners.clear();
        fireResult(winnerDesc, mvpUuid, mvpName, finishOrder);
    }

    private void broadcastFinalStandings(List<RunnerState> ranked) {
        for (Player v : Bukkit.getOnlinePlayers()) {
            java.util.UUID vid = v.getUniqueId();
            v.sendMessage("§8§m                                        ");
            v.sendMessage(api.tr(vid, "tgttos.final"));
            v.sendMessage("§8§m                                        ");
            for (int i = 0; i < Math.min(5, ranked.size()); i++) {
                RunnerState rs = ranked.get(i);
                String medal = i == 0 ? "§6#1" : i == 1 ? "§7#2" : i == 2 ? "§c#3" : "§7#" + (i + 1);
                v.sendMessage("  " + medal + " §f" + rs.getName() + " §8— "
                        + api.tr(vid, "tgttos.final-line", rs.getTotalPoints(), rs.getMapsWon(), rs.getDnfCount()));
            }
            v.sendMessage("§8§m                                        ");
        }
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
        if (rs != null) s.extra.put("totalScore", rs.getTotalPoints());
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
        l.add(api.tr(id, "sb.tgttos.round", Math.max(1, currentMap), mapsPerGame()));
        if (mapPhase == MapPhase.COUNTDOWN) l.add(api.tr(id, "sb.tgttos.time", Math.max(0, countdownRemaining)));
        l.add(api.tr(id, "tgttos.sb.finished", mapFinishCounter, runners.size()));
        l.add(api.tr(id, "sb.tgttos.running", activeRacers()));
        RunnerState me = runners.get(id);
        if (me != null) {
            l.add("");
            l.add(me.isCurrentRoundFinished() ? api.tr(id, "sb.tgttos.you-finished") : api.tr(id, "sb.tgttos.you-running"));
            l.add(api.tr(id, "sb.tgttos.rounds-done", me.getMapsFinished()));
            l.add(api.tr(id, "sb.common.points", me.getTotalPoints()));
        }
        return l;
    }

    @Override
    protected ArenaValidator getArenaValidator() {
        return new ArenaValidator() {
            @Override public String getGameName() { return "TGTTOS"; }
            @Override public ValidationResult validate() {
                ValidationResult r = new ValidationResult();
                if (plugin.getMapManager().getMaps().isEmpty())
                    r.addError("No TGTTOS maps configured.");
                return r;
            }
        };
    }

    // ── Public API ────────────────────────────────────────────────────────────

    /** One step of a runner, on foot, gliding or in a boat. The whole step counts, not only where it ended: a fast player can not jump over a line. */
    public void onMoved(Player p, Location before, Location to) {
        RunnerState rs = runners.get(p.getUniqueId());
        Map map = getCurrentMap();
        if (rs == null || rs.isCurrentRoundFinished() || map == null || nl.kmc.core.Ghosts.isOut(p)) return;
        Location from = before.getWorld() == to.getWorld() && before.distanceSquared(to) < 64 ? before : to;
        play.moved(p, from, to);
        if (mapTickTask != null && isHalfway(map, to) && halfway.add(p.getUniqueId())) pay(p.getUniqueId(), "halfway");
        int cpIndex = map.checkpointCrossed(from, to);
        if (cpIndex >= 0) onPlayerReachCheckpoint(p, cpIndex);
        if (!play.hasChickens()) {
            double at = map.finishCrossed(from, to);
            if (at >= 0) { onCrossedFinish(p, at); return; }
        }
        if (map.isBelowVoid(to)) onPlayerFellInVoid(p);
    }

    /** May this player still use what he carries? */
    boolean racing(Player p) {
        RunnerState rs = runners.get(p.getUniqueId());
        return mapTickTask != null && getState().isRunning() && rs != null && !rs.isCurrentRoundFinished() && !nl.kmc.core.Ghosts.isOut(p);
    }

    /** Somebody crossed the finish, {@code at} (0..1) of the way through this tick. The order is decided when everybody of this tick is in. */
    public void onCrossedFinish(Player player, double at) {
        if (!getState().isRunning() || mapTickTask == null) return;
        RunnerState rs = runners.get(player.getUniqueId());
        if (rs == null || rs.isCurrentRoundFinished() || crossed.containsKey(player.getUniqueId())) return;
        int missing = missingCheckpoint(rs);
        if (missing >= 0) {
            long now = System.currentTimeMillis();
            if (now - hintAt.getOrDefault(player.getUniqueId(), 0L) < 2000) return;
            hintAt.put(player.getUniqueId(), now);
            player.sendTitle("", api.tr(player.getUniqueId(), "tgttos.missing-cp", missing + 1), 0, 30, 8);
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 0.8f);
            return;
        }
        crossed.put(player.getUniqueId(), at);
        if (crossed.size() == 1) Bukkit.getScheduler().runTask(plugin, () -> {
            List<java.util.Map.Entry<UUID, Double>> order = new ArrayList<>(crossed.entrySet());
            crossed.clear();
            order.sort(java.util.Map.Entry.comparingByValue());
            for (var e : order) {
                Player p = Bukkit.getPlayer(e.getKey());
                if (p != null) onPlayerReachFinish(p);
            }
        });
    }

    /** The first checkpoint this runner still has to touch, or -1 when he may finish. */
    private int missingCheckpoint(RunnerState rs) {
        if (variant != nl.kmc.tgttos.models.MapVariant.STRICT && !plugin.getConfig().getBoolean("game.require-checkpoints", false)) return -1;
        Map map = getCurrentMap();
        for (int i = 0; map != null && i < map.getCheckpoints().size(); i++) if (!rs.hasTouched(i)) return i;
        return -1;
    }

    /** SHOVE maps: a hit pushes somebody away, at most twice a second, and never in the first seconds of a map. */
    public void shove(Player by, Player target) {
        RunnerState a = runners.get(by.getUniqueId()), b = runners.get(target.getUniqueId());
        boolean stick = play.kit() == nl.kmc.tgttos.models.MapKit.PUSH;
        if ((variant != nl.kmc.tgttos.models.MapVariant.SHOVE && !stick) || mapTickTask == null || a == null || b == null || a == b) return;
        if (a.isCurrentRoundFinished() || b.isCurrentRoundFinished() || nl.kmc.core.Ghosts.isOut(by) || mapElapsed < 5) return;
        long now = System.currentTimeMillis();
        if (now - shovedAt.getOrDefault(target.getUniqueId(), 0L) < 500) return;
        shovedAt.put(target.getUniqueId(), now);
        org.bukkit.util.Vector d = target.getLocation().toVector().subtract(by.getLocation().toVector()).setY(0);
        if (d.lengthSquared() < 0.01) d = by.getLocation().getDirection().setY(0);
        if (d.lengthSquared() < 0.01) return;
        shovedBy.put(target.getUniqueId(), java.util.Map.entry(by.getUniqueId(), now));
        target.setVelocity(d.normalize().multiply(plugin.getConfig().getDouble(stick ? "game.push-stick-strength" : "game.shove-strength", stick ? 0.95 : 0.55)).setY(0.32));
        target.getWorld().playSound(target.getLocation(), Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 0.8f, 1.1f);
    }

    /** Hits are handled here (see {@link #shove}); real damage never happens. */
    @Override protected boolean handlesPlayerPvp() { return true; }

    private void onPlayerReachFinish(Player player) {
        if (!getState().isRunning() || mapTickTask == null) return;
        RunnerState rs = runners.get(player.getUniqueId());
        if (rs == null || rs.isCurrentRoundFinished()) return;

        // Finishers DURING the countdown still get their placement + map points.
        int placement = ++mapFinishCounter;
        int pts = payAcross(rs, placement);
        rs.finishRound(currentMap, placement, pts); // the score of the game itself: it decides the final places
        long elapsedMs = rs.getRoundElapsedMillis();
        var curMap = getCurrentMap();
        api.games().recordSector(registration.getId(), curMap != null ? curMap.getDisplayName() : "map " + currentMap,
                0, player.getUniqueId(), player.getName(), elapsedMs);
        api.games().recordHighlight(player.getUniqueId(), "racer", Math.max(1, runners.size() - placement + 1),
                registration.getId());
        api.games().announceFinish(player.getUniqueId(), placement, runners.size(), registration.getId());

        String medal = placement == 1 ? "§6🥇" : placement == 2 ? "§7🥈" : placement == 3 ? "§c🥉" : "§7#" + placement;
        for (Player v : Bukkit.getOnlinePlayers()) {
            v.sendMessage(medal + " " + api.tr(v.getUniqueId(), "tgttos.finished", player.getName(),
                    formatTime(elapsedMs), pts));
        }
        player.sendTitle(medal, "§7" + formatTime(elapsedMs), 5, 40, 10);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.4f);
        play.finished(player);
        nl.kmc.core.Ghosts.finished(player);

        if (placement == 1) fireObjective(player, GameObjectiveEvent.Type.TGTTOS_FIRST_FINISH, elapsedMs);
        applyTeamFinishBonus(player);

        // Whole field done → end the map immediately.
        if (activeRacers() == 0) { endMap(); return; }
        // Half the field done → kick off the dynamic-finish countdown.
        if (mapPhase == MapPhase.RACING && mapFinishCounter >= finishThreshold) startFinishCountdown(true);
    }

    /** Checkpoints only count as progress going forward — never downgrade a runner's respawn point. */
    public void onPlayerReachCheckpoint(Player player, int index) {
        if (!getState().isRunning()) return;
        RunnerState rs = runners.get(player.getUniqueId());
        if (rs == null || rs.isCurrentRoundFinished() || mapTickTask == null) return;
        if (index <= rs.getLastCheckpointIndex() && rs.hasTouched(index)) return;
        if (index < rs.getLastCheckpointIndex()) {                        // a skipped one: it counts, but the respawn stays further on
            int last = rs.getLastCheckpointIndex();
            rs.setLastCheckpointIndex(index);
            rs.setLastCheckpointIndex(last);
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.8f, 1.2f);
            return;
        }
        rs.setLastCheckpointIndex(index);
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.8f, 1.6f);
        fireObjective(player, GameObjectiveEvent.Type.CHECKPOINT_HIT);
    }

    /** No elimination — fell below the map's void floor, respawn at the last checkpoint (or a start spawn). */
    public void onPlayerFellInVoid(Player player) {
        if (!getState().isRunning()) return;
        RunnerState rs = runners.get(player.getUniqueId());
        if (rs == null || rs.isCurrentRoundFinished()) return;
        Map map = getCurrentMap();
        if (map == null) return;
        if (variant == nl.kmc.tgttos.models.MapVariant.BACKSTEP && mapTickTask != null) rs.setLastCheckpointIndex(Math.max(-1, rs.getLastCheckpointIndex() - 1));

        Location dest = map.respawnPointFor(rs.getLastCheckpointIndex(), map.getStartSpawns(),
                Math.abs(player.getUniqueId().hashCode()));
        if (dest == null) return;
        dest = lookAhead(map, rs.getLastCheckpointIndex(), dest);
        rs.recordDeath();
        var shover = shovedBy.remove(player.getUniqueId());
        if (shover != null && System.currentTimeMillis() - shover.getValue() < 5000) pay(shover.getKey(), "knock");
        play.beforeRespawn(player);
        nl.kmc.game.api.GamePlayerUtil.safeTeleport(player, dest);
        player.setHealth(20); player.setFoodLevel(20);
        play.afterRespawn(player);
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 0.8f);
        java.util.UUID pid = player.getUniqueId();
        player.sendActionBar(net.kyori.adventure.text.Component.text(api.tr(pid, "tgttos.void",
                rs.getLastCheckpointIndex() >= 0
                        ? api.tr(pid, "tgttos.void-cp", rs.getLastCheckpointIndex() + 1)
                        : api.tr(pid, "tgttos.void-start"))));
    }

    /** A checkpoint has no direction of its own: look at the next one, or at the finish. */
    private static Location lookAhead(Map map, int index, Location at) {
        if (index < 0) return at;
        Location next = index + 1 < map.getCheckpoints().size() ? map.getCheckpoints().get(index + 1) : map.getFinishPos1();
        if (next == null) return at;
        Location out = at.clone();
        out.setYaw((float) Math.toDegrees(Math.atan2(at.getX() - next.getX(), next.getZ() - at.getZ())));
        return out;
    }

    /** Once every member of a team currently racing this map has finished, the team gets a rank-based bonus. */
    private void applyTeamFinishBonus(Player finisher) {
        String teamId = api.teams().getTeamByPlayer(finisher.getUniqueId()).map(t -> t.getId()).orElse(null);
        if (teamId == null || !teamRemaining.containsKey(teamId)) return;
        int remaining = teamRemaining.merge(teamId, -1, Integer::sum);
        if (remaining > 0) return;

        int rank = ++teamFinishRank;
        if (rank > 5) return;
        String action = "team" + rank;
        int bonus = api.points().worth(registration.getId(), action);
        List<UUID> members = new ArrayList<>();
        for (RunnerState rs : runners.values()) {
            if (!teamId.equals(api.teams().getTeamByPlayer(rs.getUuid()).map(t -> t.getId()).orElse(null))) continue;
            rs.giveTeamBonus(bonus);
            members.add(rs.getUuid());
        }
        api.points().teamAction(registration.getId(), members, action, 1);
        tellKey("tgttos.team-bonus", bonus);
    }

    /** What reaching the other side pays. @return the part that counts for the places in this game */
    private int payAcross(RunnerState rs, int placement) {
        UUID id = rs.getUuid();
        pay(id, "across");
        int score = api.points().worth(registration.getId(), "across");
        if (placement <= 5) {
            int times = variant == nl.kmc.tgttos.models.MapVariant.GOLDEN ? 2 : 1;
            pay(id, "top" + placement, times);
            score += times * api.points().worth(registration.getId(), "top" + placement);
        }
        if (rs.getCurrentRoundDeaths() == 0) pay(id, "clean");
        if (mapPhase == MapPhase.COUNTDOWN && countdownRemaining <= 10) pay(id, "late");
        return score;
    }

    /** Over half of the way, as the crow flies, from the start to the finish. */
    private static boolean isHalfway(Map map, Location at) {
        if (map.getStartSpawns().isEmpty() || map.getFinishPos1() == null || map.getFinishPos2() == null) return false;
        Location start = map.getStartSpawns().get(0), finish = map.getFinishPos1().clone().add(map.getFinishPos2()).multiply(0.5);
        return at.getWorld() == start.getWorld() && at.distance(finish) <= start.distance(finish) / 2;
    }

    private static String formatTime(long ms) {
        long totalCentis = ms / 10;
        long minutes = totalCentis / 6000;
        long seconds = (totalCentis / 100) % 60;
        long centis  = totalCentis % 100;
        return (minutes > 0 ? minutes + ":" + String.format("%02d", seconds) : String.valueOf(seconds))
                + "." + String.format("%02d", centis);
    }

    public java.util.Map<UUID, RunnerState> getRunnersMap() { return Collections.unmodifiableMap(runners); }

    // ── Round management ──────────────────────────────────────────────────────

    /**
     * The start place of player {@code i}: every spawn is used first, and players beyond the number of spawns
     * stand beside the spawns instead of inside whoever is there, so the whole field starts side by side.
     */
    private static Location startSlot(List<Location> spawns, int i) {
        Location base = spawns.get(i % spawns.size());
        int layer = i / spawns.size();
        if (layer == 0) return base;
        double step = 1.1 * ((layer + 1) / 2);
        double side = layer % 2 == 1 ? step : -step;
        double r = Math.toRadians(base.getYaw());
        return base.clone().add(Math.cos(r) * side, 0, Math.sin(r) * side);
    }

    private void beginMap() {
        currentMap++;
        if (currentMap > mapsPerGame()) { end(); return; }

        mapPhase           = MapPhase.RACING;
        mapFinishCounter   = 0;
        countdownRemaining = 0;
        mapElapsed         = 0;
        teamFinishRank     = 0;
        runners.values().forEach(RunnerState::startRound);

        Map map = getCurrentMap();
        if (map == null) { end(); return; }

        teamRemaining.clear();
        for (RunnerState rs : runners.values()) {
            api.teams().getTeamByPlayer(rs.getUuid()).ifPresent(t ->
                    teamRemaining.merge(t.getId(), 1, Integer::sum));
        }

        List<Location> spawns = map.getStartSpawns();
        List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());
        for (int i = 0; i < online.size(); i++) {
            Player p = online.get(i);
            Location dest = spawns.isEmpty() ? p.getLocation() : startSlot(spawns, i);
            nl.kmc.game.api.GamePlayerUtil.safeTeleport(p, dest);
            p.setGameMode(GameMode.ADVENTURE);
            p.setHealth(20); p.setFoodLevel(20);
            p.getInventory().clear();
            nl.kmc.game.api.GamePlayerUtil.freezePlayer(p, 20 * 60);
            nl.kmc.game.api.GamePlayerUtil.freezeJump(p, 20 * 60);
        }
        play.prepare(map, runners.size());

        // Threshold = 50% of the players actually racing this map.
        int pct = plugin.getConfig().getInt("game.finish-threshold-percent", 50);
        finishThreshold = Math.max(1, (int) Math.ceil(runners.size() * pct / 100.0));

        tellKey("tgttos.map", currentMap, mapsPerGame(), map.getDisplayName());
        tellKey("tgttos.map-rule", minSec(countdownSeconds()), pct);
        for (Player p : Bukkit.getOnlinePlayers()) p.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.7f, 1.2f);

        fogOfWarActive = forcedFog || Math.random() < plugin.getConfig().getDouble("game.fog-of-war-chance", 0.15);
        forcedFog = false;
        if (fogOfWarActive) {
            tellKey("tgttos.fog");
            for (Player p : online) {
                p.sendTitle("§8§l🌫 FOG OF WAR", api.tr(p.getUniqueId(), "tgttos.fog-sub"), 8, 50, 12);
                applyFogOfWar(p);
            }
        }

        crossed.clear();
        shovedAt.clear();
        shovedBy.clear();
        halfway.clear();
        variant = nl.kmc.tgttos.models.MapVariant.pick(plugin.getConfig().getDouble("game.variant-chance", 0.35),
                map.getVariants() != null ? map.getVariants() : plugin.getConfig().getStringList("game.variants"), map.getCheckpoints().size(), new java.util.Random());
        if (variant != null) {
            tellKey("tgttos.variant." + variant.id);
            for (Player p : online) p.sendTitle("", api.tr(p.getUniqueId(), "tgttos.variant." + variant.id), 5, 60, 12);
        }
        activeTwist = nl.kmc.tgttos.models.MapTwist.pick(plugin.getConfig().getDouble("game.twist-chance", 0.3),
                map.getTwists() != null ? map.getTwists() : plugin.getConfig().getStringList("game.twists"), new java.util.Random());
        if (activeTwist != null) {
            tellKey("tgttos.twist." + activeTwist.id);
            for (Player p : online) {
                p.sendTitle(api.tr(p.getUniqueId(), "tgttos.twist-title." + activeTwist.id), api.tr(p.getUniqueId(), "tgttos.twist-sub"), 8, 50, 12);
                applyTwist(p);
            }
        }

        introCount = Math.max(1, plugin.getConfig().getInt("game.map-intro-seconds", 5));
        nextMapTask = Bukkit.getScheduler().runTaskTimer(plugin, this::introTick, 20L, 20L);
    }

    private int introCount;

    /** Everybody stands ready: the name of the map, what you get there, 3-2-1, go. */
    private void introTick() {
        if (tournamentPaused() || !getState().isRunning()) return;
        Map map = getCurrentMap();
        if (introCount > 0) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                String count = introCount <= 3 ? "§e§l" + introCount : "§6§l" + map.getDisplayName();
                p.sendTitle(count, api.tr(p.getUniqueId(), "tgttos.kit." + map.getKit().id), 0, 25, 5);
                if (introCount <= 3) p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1f);
            }
            introCount--;
            return;
        }
        nextMapTask.cancel();
        nextMapTask = null;
        mapTickTask = Bukkit.getScheduler().runTaskTimer(plugin, this::mapTick, 20L, 20L);
        for (Player p : Bukkit.getOnlinePlayers()) {
            nl.kmc.game.api.GamePlayerUtil.unfreezePlayer(p);
            RunnerState rs = runners.get(p.getUniqueId());
            if (rs == null) continue;
            rs.startRound();                                              // the clock starts at GO
            if (activeTwist != null) applyTwist(p);
            p.sendTitle("§a§lGO!", api.tr(p.getUniqueId(), play.hasChickens() ? "tgttos.chicken" : "tgttos.hud-race"), 0, 25, 8);
            p.playSound(p.getLocation(), Sound.ENTITY_CHICKEN_AMBIENT, 1f, 0.7f);
        }
        play.go();
    }

    /** The effect of this map's twist, refreshed every second for everybody who is still racing (so it ends by itself). */
    private void applyTwist(Player p) {
        if (activeTwist == null) return;
        switch (activeTwist) {
            case SPEED -> p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 40, 0, true, false, false));
            case LEAP -> p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 40, 0, true, false, false));
            case FEATHER -> p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 40, 0, true, false, false));
            case DARK -> p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 60, 0, true, false, false));
            case HEAVY -> p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 0, true, false, false));
        }
    }

    /** One-second tick: drive the threshold check, countdown, and live display. */
    private void mapTick() {
        if (tournamentPaused()) return;
        if (!getState().isRunning()) return;
        mapElapsed++;

        if (fogOfWarActive) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                RunnerState rs = runners.get(p.getUniqueId());
                if (rs != null && !rs.isCurrentRoundFinished()) applyFogOfWar(p);
            }
        }
        if (activeTwist != null) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                RunnerState rs = runners.get(p.getUniqueId());
                if (rs != null && !rs.isCurrentRoundFinished()) applyTwist(p);
            }
        }
        applyRubberBanding();

        if (mapPhase == MapPhase.RACING) {
            int maxSec = plugin.getConfig().getInt("game.max-map-seconds", 300);
            if (mapFinishCounter >= finishThreshold)          startFinishCountdown(true);
            else if (maxSec > 0 && mapElapsed >= maxSec)      startFinishCountdown(false);
        } else { // COUNTDOWN
            countdownRemaining--;
            if (countdownRemaining <= 0) { forceEndMap(); return; }
        }
        if (activeRacers() == 0) { forceEndMap(); return; }                 // everybody who is still here is done
        updateProgressDisplay();
    }

    /** Begins the dynamic-finish countdown (the 50% trigger or the safety cap). */
    private void startFinishCountdown(boolean halfReached) {
        if (mapPhase == MapPhase.COUNTDOWN) return;
        mapPhase = MapPhase.COUNTDOWN;
        countdownRemaining = countdownSeconds();

        if (halfReached) {
            tellKey("tgttos.half");
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.sendTitle(api.tr(p.getUniqueId(), "tgttos.half-title"),
                        api.tr(p.getUniqueId(), "tgttos.half-sub", minSec(countdownRemaining)), 8, 50, 12);
                p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.2f);
            }
        }
        tellKey("tgttos.countdown", minSec(countdownRemaining));
        updateProgressDisplay();
    }

    /** Countdown hit zero — anyone still racing is a DNF. */
    private void forceEndMap() {
        runners.values().forEach(rs -> {
            if (rs.isCurrentRoundFinished()) return;
            rs.recordDnf(currentMap);
            Player p = Bukkit.getPlayer(rs.getUuid());
            if (p != null) {
                p.sendTitle("§c§lDNF", api.tr(p.getUniqueId(), "tgttos.dnf-sub"), 5, 45, 10);
                p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 0.8f);
                nl.kmc.core.Ghosts.finished(p);
            }
            tellKey("tgttos.dnf", rs.getName());
        });
        endMap();
    }

    /** Cleans up the current map and advances (or ends the game after the last map). */
    private void endMap() {
        if (mapTickTask != null) { mapTickTask.cancel(); mapTickTask = null; }
        play.clear();
        if (currentMap >= mapsPerGame()) { end(); return; }
        tellKey("tgttos.next-map");
        variant = null;
        nextMapTask = Bukkit.getScheduler().runTaskLater(plugin, () -> { nextMapTask = null; if (getState().isRunning()) beginMap(); },
                20L * Math.max(1, plugin.getConfig().getInt("game.intermission-seconds", 8)));
    }

    public Map getCurrentMap() {
        return rotation.isEmpty() || currentMap < 1 ? null : rotation.get((currentMap - 1) % rotation.size());
    }

    /** Live progress: boss bar + action bar (finished / racing / time), for players + spectators. */
    private void updateProgressDisplay() {
        long finished = mapFinishCounter;
        long racing   = activeRacers();
        boolean cd    = mapPhase == MapPhase.COUNTDOWN;
        List<java.util.Map.Entry<Player, Double>> raceOrder = liveRaceOrder();

        if (bossBar != null) {
            bossBar.setColor(cd ? BarColor.RED : BarColor.YELLOW);
            if (cd) bossBar.setProgress(Math.max(0, Math.min(1, countdownRemaining / (double) Math.max(1, countdownSeconds()))));
            else bossBar.setProgress(Math.max(0, Math.min(1, finished / (double) Math.max(1, runners.size()))));
            String leaderTag = raceOrder.isEmpty() ? "" : " §8| §6🏁 " + raceOrder.get(0).getKey().getName();
            bossBar.setTitle("§e§lTGTTOS §8| §7Map §e" + currentMap + "/" + mapsPerGame()
                    + " §8| §a✔ " + finished + "/" + runners.size()
                    + " §8| §c🏃 " + racing + (cd ? " §8| §c⏱ " + minSec(countdownRemaining) : "") + leaderTag);
        }

        for (Player p : Bukkit.getOnlinePlayers()) {
            String hud = api.tr(p.getUniqueId(), "tgttos.hud", finished, runners.size(), racing)
                    + (cd ? " §8| §c⏱ " + minSec(countdownRemaining) : api.tr(p.getUniqueId(), "tgttos.hud-race"));
            p.sendActionBar(net.kyori.adventure.text.Component.text(hud + raceGapSuffix(p, raceOrder)));
        }
    }

    /** Per-player "you're closest / X blocks behind the leader" tag for the action bar. */
    private String raceGapSuffix(Player viewer, List<java.util.Map.Entry<Player, Double>> raceOrder) {
        if (raceOrder.isEmpty()) return "";
        if (raceOrder.get(0).getKey().equals(viewer)) return " §8| " + api.tr(viewer.getUniqueId(), "tgttos.leader");
        for (var entry : raceOrder) {
            if (entry.getKey().equals(viewer)) {
                double gap = entry.getValue() - raceOrder.get(0).getValue();
                return " §8| §7-" + Math.round(gap) + "m";
            }
        }
        return "";
    }

    // ── Fog of War / rubber-banding ────────────────────────────────────────────

    /** Fog of War now (a map is running) or on the next map. @return a message for the admin */
    public String forceFog() {
        if (getState().isRunning() && mapTickTask != null && !fogOfWarActive) {
            fogOfWarActive = true;
            tellKey("tgttos.fog");
            for (Player p : Bukkit.getOnlinePlayers()) {
                RunnerState rs = runners.get(p.getUniqueId());
                if (rs == null || rs.isCurrentRoundFinished()) continue;
                p.sendTitle("§8§l🌫 FOG OF WAR", api.tr(p.getUniqueId(), "tgttos.fog-sub"), 8, 50, 12);
                applyFogOfWar(p);
            }
            return "§aFog of War is nu actief op deze map.";
        }
        forcedFog = true;
        return "§aDe volgende map krijgt Fog of War.";
    }

    /** Short, refreshed Blindness — players only make out what's right in front of them. */
    private void applyFogOfWar(Player p) {
        p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 40, 0, true, false, false));
    }

    /**
     * Gives whoever is currently furthest from the finish a brief Speed II —
     * recomputed every tick, so it always follows whoever is actually last
     * (never sticks to a player who has since caught up).
     */
    private void applyRubberBanding() {
        if (!plugin.getConfig().getBoolean("game.rubber-banding", true)) return;
        List<java.util.Map.Entry<Player, Double>> order = liveRaceOrder();
        // Needs a real field to matter — with 1-2 racers left it'd just flip-flop uselessly.
        if (order.size() < 3) return;
        Player last = order.get(order.size() - 1).getKey();
        last.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 40, 1, true, false, false));
    }

    /**
     * Still-racing players on the current map with their live distance (in
     * blocks) to the finish centre, closest first. Shared by rubber-banding
     * and the live race-position display.
     */
    private List<java.util.Map.Entry<Player, Double>> liveRaceOrder() {
        Map map = getCurrentMap();
        if (map == null || map.getFinishPos1() == null || map.getFinishPos2() == null) return List.of();
        Location f1 = map.getFinishPos1(), f2 = map.getFinishPos2();
        if (f1.getWorld() == null) return List.of();
        Location finishCenter = new Location(f1.getWorld(),
                (f1.getX() + f2.getX()) / 2.0, (f1.getY() + f2.getY()) / 2.0, (f1.getZ() + f2.getZ()) / 2.0);

        List<java.util.Map.Entry<Player, Double>> out = new ArrayList<>();
        for (var entry : runners.entrySet()) {
            if (entry.getValue().isCurrentRoundFinished()) continue;
            Player p = Bukkit.getPlayer(entry.getKey());
            if (p != null && p.getWorld().equals(finishCenter.getWorld()))
                out.add(java.util.Map.entry(p, p.getLocation().distance(finishCenter)));
        }
        out.sort(java.util.Map.Entry.comparingByValue());
        return out;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void fireObjective(Player p, GameObjectiveEvent.Type type) { fireObjective(p, type, 0); }

    private void fireObjective(Player p, GameObjectiveEvent.Type type, long elapsedMs) {
        try { new GameObjectiveEvent(p, registration.getId(), type, elapsedMs).callEvent(); }
        catch (Throwable t) { plugin.getLogger().warning("GameObjectiveEvent failed: " + t); }
    }

    private int mapsPerGame()      { return Math.max(1, plugin.getConfig().getInt("game.maps-per-game", plugin.getConfig().getInt("game.total-rounds", 5))); }
    private int countdownSeconds() { return Math.max(5, plugin.getConfig().getInt("game.finish-countdown-seconds", 120)); }
    private long activeRacers()    { return runners.values().stream().filter(r -> !r.isCurrentRoundFinished() && Bukkit.getPlayer(r.getUuid()) != null).count(); }
    private static String minSec(int s) { return (s / 60) + ":" + String.format("%02d", s % 60); }

    private void returnToLobby() {
        fogOfWarActive = false;
        activeTwist = null;
        Location lobby = plugin.getKmcCore().getArenaManager().getLobby();
        runners.keySet().forEach(uuid -> {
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
