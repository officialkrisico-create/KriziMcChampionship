package nl.kmc.skywars.managers;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.game.api.*;
import nl.kmc.skywars.util.ShrinkingRingRenderer;
import nl.kmc.skywars.SkyWarsPlugin;
import nl.kmc.skywars.models.Island;
import nl.kmc.skywars.models.PlayerStats;
import nl.kmc.skywars.models.Team;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.*;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

/**
 * V2 SkyWars game manager — extends {@link BaseGameManager} for tournament integration.
 *
 * <p>Lifecycle driven by BaseGameManager. Game-specific logic:
 *   onPrepare()         → map KMCTeams → islands, stock chests, TP + freeze players
 *   onCountdownStart()  → unfreeze
 *   onGameStart()       → enable PvP, start game timer + void check
 *   onGameEnd()         → rank teams, award placement points, fireResult()
 */
public final class SkyWarsGameManagerV2 extends BaseGameManager {

    private final SkyWarsPlugin plugin;

    private final Map<UUID, PlayerStats> stats = new LinkedHashMap<>();
    private final Map<String, Team>      teams = new LinkedHashMap<>();
    private int eliminationCounter;

    private final SupplyContracts contracts;
    private BukkitTask gameTimerTask;
    private BukkitTask voidCheckTask;
    private BukkitTask deathmatchRingTask;
    private BukkitTask restockTask;
    private BossBar    bossBar;

    private int  remainingSeconds;
    private long gameStartMs;

    private final AssistTracker assistTracker = new AssistTracker();

    private ShrinkingRingRenderer ringRenderer;
    private boolean deathmatchActive = false;
    private StandardStartFlow startFlow;
    /** False until the start flow (intro, tutorial, countdown) is over: chests stay closed until then. */
    private volatile boolean combatLive;

    public boolean isCombatLive() { return combatLive; }
    private Difficulty previousDifficulty;
    private nl.kmc.game.api.ShrinkingBorderRing borderRing;
    private BukkitTask borderRingTask;

    public SkyWarsGameManagerV2(SkyWarsPlugin plugin, GameRegistration reg, StatisticsService stats) {
        super(plugin, reg, stats);
        this.plugin = plugin;
        this.contracts = new SupplyContracts(plugin, this);
    }

    // ── BaseGameManager abstract methods ──────────────────────────────────────

    @Override
    protected void onPrepare() {
        if (plugin.getKits() != null) plugin.getKits().reset();
        stats.clear();
        teams.clear();
        eliminationCounter = 0;
        assistTracker.clearAll();
        deathmatchActive   = false;
        ringRenderer = new ShrinkingRingRenderer(
                plugin.getConfig().getDouble("game.deathmatch-ring-start", 40),
                plugin.getConfig().getDouble("game.deathmatch-ring-shrink-per-sec", 0.5));

        if (!buildTeamMap()) {
            log.severe("[SkyWars] onPrepare() failed: could not build team map.");
            end();
            return;
        }

        int stocked = plugin.getChestStocker().stockAll();
        tellKey("sw.stocked", stocked);

        var swWorld = plugin.getArenaManager().getWorld();
        // Peaceful would switch off hunger and make health regenerate far too fast.
        if (swWorld != null && swWorld.getDifficulty() == Difficulty.PEACEFUL) {
            previousDifficulty = Difficulty.PEACEFUL;
            swWorld.setDifficulty(Difficulty.NORMAL);
        }

        combatLive = false;
        teleportAndFreezePlayers();

        bossBar = Bukkit.createBossBar(
                ChatColor.YELLOW + "" + ChatColor.BOLD + "SkyWars starting…",
                BarColor.YELLOW, BarStyle.SOLID);
        Bukkit.getOnlinePlayers().forEach(bossBar::addPlayer);

        List<Player> parts = stats.keySet().stream()
                .map(Bukkit::getPlayer).filter(Objects::nonNull).toList();

        startFlow = new StandardStartFlow(plugin, api, registration.getId(),
                () -> getState().isRunning(), this::broadcast,
                new StandardStartFlow.Callbacks() {
                    @Override public List<Player> participants() { return parts; }
                    @Override public String introTitle() { return "§e§lSKYWARS"; }
                    @Override public String introSubtitle() { return "@sw.intro-sub"; }
                    @Override public List<String> defaultTutorialMessages() {
                        return List.of("@sw.tut.1", "@sw.tut.2", "@sw.tut.4", "@sw.tut.3");
                    }
                    @Override public Location flyoverCenter() { return plugin.getArenaManager().getMiddleSpawn(); }
                    @Override public void onFinished() { beginCombat(); }
                });
        startFlow.prepareAndFreeze();
    }

    @Override
    protected void onCountdownStart() {
        // Presentation (intro/flyover/tutorial/countdown) runs from onGameStart instead.
    }

    @Override
    protected void onGameStart() {
        if (plugin.getConfig().getBoolean("show.enabled", true) && plugin.getArenaManager().getMiddleSpawn() != null) {
            show = new SkyShow(plugin, () -> tournamentPaused(), this::living);
            show.storm();
        }
        collided = false;
        startFlow.start();
        var kits = plugin.getKits();
        if (kits != null && kits.enabled()) {             // everybody picks a kit while the intro runs
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!getState().isRunning() || combatLive) return;
                for (UUID id : stats.keySet()) { Player p = Bukkit.getPlayer(id); if (p != null) kits.openMenu(p); }
            }, 60L);
        }
    }

    private void beginCombat() {
        combatLive = true;
        if (show != null) show.reveal();
        firstBlood = false;
        openedInMiddle.clear();
        outlastBegin(stats.size());
        if (plugin.getKits() != null) for (UUID id : stats.keySet()) { Player p = Bukkit.getPlayer(id); if (p != null) plugin.getKits().give(p); }
        gameStartMs    = System.currentTimeMillis();
        remainingSeconds = plugin.getConfig().getInt("game.max-duration-seconds", 600);

        var world = plugin.getArenaManager().getWorld();
        if (world != null) world.setPVP(true);

        if (bossBar != null) bossBar.setColor(BarColor.RED);
        updateBossBar();
        tellKey("sw.pvp-live");

        gameTimerTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (tournamentPaused()) return;
            remainingSeconds--;
            updateBossBar();
            contracts.second();
            showSecond();
            // Other plugins (Multiverse world settings) may switch PvP off again — keep it on while we fight.
            var w = plugin.getArenaManager().getWorld();
            if (w != null && !w.getPVP()) w.setPVP(true);
            int dmTrigger = plugin.getConfig().getInt("game.deathmatch-trigger-seconds", 360);
            int totalSec  = plugin.getConfig().getInt("game.max-duration-seconds", 600);
            if (!deathmatchActive && remainingSeconds <= totalSec - dmTrigger) beginDeathmatch();
            if (remainingSeconds <= 0) end();
        }, 20L, 20L);

        voidCheckTask = Bukkit.getScheduler().runTaskTimer(plugin, this::checkVoidFalls, 5L, 5L);
        if (show == null || !show.canCollide() || collideAt() <= 0) startBorderRing(0);      // otherwise it comes when the islands have collided
        contracts.start(teams, plugin.getChestStocker().seed());

        // Optional periodic chest restock (0 = off). Pauses during deathmatch.
        int restockSec = plugin.getConfig().getInt("game.chest-restock-seconds", 0);
        if (restockSec > 0) {
            restockTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
                if (!getState().isRunning() || deathmatchActive || tournamentPaused()) return;
                int n = plugin.getChestStocker().restockKnown();
                tellKey("sw.restock", n);
            }, restockSec * 20L, restockSec * 20L);
        }
    }

    @Override
    protected void onGameEnd() {
        combatLive = false;
        contracts.stop();
        if (show != null) { show.clear(); show = null; }
        cancelTasks();

        var world = plugin.getArenaManager().getWorld();
        if (world != null) world.setPVP(false);
        if (world != null && previousDifficulty != null) { world.setDifficulty(previousDifficulty); previousDifficulty = null; }

        if (bossBar != null) { bossBar.removeAll(); bossBar = null; }

        // Rank teams: alive members desc → total kills desc
        var teamList = new ArrayList<>(teams.values());
        teamList.sort((a, b) -> {
            int diff = Integer.compare(countAlive(b), countAlive(a));
            if (diff != 0) return diff;
            return Integer.compare(teamKills(b), teamKills(a));
        });

        broadcast("§6═══════════════════════════════════");
        tellKey("sw.results");
        for (int i = 0; i < teamList.size(); i++) {
            Team t = teamList.get(i);
            String medal = i == 0 ? "§6🥇" : i == 1 ? "§7🥈" : i == 2 ? "§c🥉" : "§7#" + (i + 1);
            for (Player rp : Bukkit.getOnlinePlayers()) {
                rp.sendMessage("  " + medal + " " + t.getChatColor() + t.getDisplayName()
                        + " §8- " + api.tr(rp.getUniqueId(), "sw.result-line", countAlive(t), teamKills(t)));
            }
        }

        // Per-player placement
        List<PlayerStats> ranked = new ArrayList<>(stats.values());
        ranked.sort((a, b) -> {
            if (a.isAlive() != b.isAlive()) return a.isAlive() ? -1 : 1;
            if (a.getEliminationOrder() != b.getEliminationOrder())
                return Integer.compare(b.getEliminationOrder(), a.getEliminationOrder());
            return Integer.compare(b.getKills(), a.getKills());
        });

        List<UUID> finishOrder = new ArrayList<>();
        for (int i = 0; i < ranked.size(); i++) {
            PlayerStats ps = ranked.get(i);
            finishOrder.add(ps.getUuid());
            api.games().recordGameParticipation(ps.getUuid(), ps.getName(), registration.getId(), i == 0);
        }

        String winnerDesc = teamList.isEmpty() ? "No winner" :
                teamList.get(0).getChatColor() + teamList.get(0).getDisplayName();

        // Best killer = MVP candidate
        UUID   mvpUuid = null;
        String mvpName = null;
        int    topKills = 0;
        for (PlayerStats ps : stats.values()) {
            if (ps.getKills() > topKills) {
                topKills = ps.getKills();
                mvpUuid  = ps.getUuid();
                mvpName  = ps.getName();
            }
        }

        // Return players to lobby
        var lobby = plugin.getKmcCore().getArenaManager().getLobby();
        for (UUID uuid : stats.keySet()) {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null) continue;
            p.setGameMode(GameMode.ADVENTURE);
            p.getInventory().clear();
            p.getActivePotionEffects().forEach(e -> p.removePotionEffect(e.getType()));
            p.setHealth(20);
            p.setFoodLevel(20);
            nl.kmc.game.api.GamePlayerUtil.teleportToLobby(p, lobby);
        }
        Location mid = plugin.getArenaManager().getMiddleSpawn();
        if (mid != null && mid.getWorld() != null)                // things on the ground would be loot in the next match
            for (var item : mid.getWorld().getEntitiesByClass(org.bukkit.entity.Item.class)) if (item.getLocation().distanceSquared(mid) < 150 * 150) item.remove();
        plugin.getChestStocker().chestsBack();
        int back = plugin.getMapMemory().restore();               // no bridges and holes in the next match
        if (back > 0) log.info("[SkyWars] " + back + " blocks of the map put back.");

        stats.clear();
        teams.clear();

        fireResult(winnerDesc, mvpUuid, mvpName, finishOrder);
    }

    @Override
    protected PlayerGameState capturePlayerState(Player player) {
        PlayerGameState state = new PlayerGameState();
        state.inventory = player.getInventory().getContents().clone();
        state.armor      = player.getInventory().getArmorContents().clone();
        state.health     = player.getHealth();
        state.maxHealth  = player.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH) != null
                ? player.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue() : 20;
        state.location   = player.getLocation();
        state.effects    = new ArrayList<>(player.getActivePotionEffects());
        PlayerStats ps = stats.get(player.getUniqueId());
        if (ps != null) {
            state.extra.put("kills",            ps.getKills());
            state.extra.put("alive",            ps.isAlive());
            state.extra.put("teamId",           ps.getTeamId());
            state.extra.put("eliminationOrder", ps.getEliminationOrder());
        }
        return state;
    }

    @Override
    protected void restorePlayerState(Player player, PlayerGameState snapshot) {
        player.teleport(snapshot.location);
        player.getInventory().setContents(snapshot.inventory);
        player.getInventory().setArmorContents(snapshot.armor);
        player.setHealth(Math.min(snapshot.health, snapshot.maxHealth));
        player.getActivePotionEffects().forEach(e -> player.removePotionEffect(e.getType()));
        snapshot.effects.forEach(player::addPotionEffect);
        player.sendMessage(api.tr(player.getUniqueId(), "game.state-restored"));
    }

    @Override
    protected java.util.List<String> getScoreboardLines(Player viewer) {
        if (!getState().isRunning()) return defaultScoreboardLines(viewer);
        java.util.UUID id = viewer.getUniqueId();
        java.util.List<String> l = new java.util.ArrayList<>();
        l.add(api.tr(id, "sb.common.time", String.format("%02d:%02d", remainingSeconds / 60, remainingSeconds % 60)));
        long aliveP = stats.values().stream().filter(PlayerStats::isAlive).count();
        java.util.Set<String> aliveT = new java.util.HashSet<>();
        stats.values().stream().filter(PlayerStats::isAlive).forEach(ps -> aliveT.add(ps.getTeamId()));
        l.add(api.tr(id, "sb.common.teams-left", aliveT.size()));
        l.add(api.tr(id, "sb.common.players-left", aliveP));
        PlayerStats me = stats.get(id);
        if (me != null) {
            l.add("");
            l.add(me.isAlive() ? api.tr(id, "sb.common.alive") : api.tr(id, "sb.common.eliminated"));
            l.add(api.tr(id, "sb.common.kills", me.getKills()));
        }
        var c = contracts.current();
        if (c != null && me != null) {
            l.add("");
            l.add(api.tr(id, "sb.sw.contract", c.secondsLeft()));
            l.add(api.tr(id, "sw.contract.task." + c.type().name().toLowerCase(java.util.Locale.ROOT), c.target()));
            l.add(c.finished(me.getTeamId()) ? api.tr(id, "sb.sw.contract-done") : api.tr(id, "sw.contract.progress", c.progress(me.getTeamId()), c.target()));
        }
        if (deathmatchActive) { l.add(""); l.add(api.tr(id, "sb.common.deathmatch")); }
        return l;
    }

    @Override protected boolean handlesPlayerPvp() { return true; }

    @Override
    protected ArenaValidator getArenaValidator() {
        return new ArenaValidator() {
            @Override public String getGameName() { return "Team SkyWars"; }
            @Override public ValidationResult validate() {
                ValidationResult r = new ValidationResult();
                var arena = plugin.getArenaManager();
                if (!arena.isReady()) r.addError("Arena not ready: " + arena.getReadinessReport());
                if (arena.getIslands().size() < 2) r.addError("Minimum 2 islands required.");
                if (arena.getMiddleSpawn() == null) r.addWarning("No middle island spawn set.");
                return r;
            }
        };
    }

    // ── Public game events ────────────────────────────────────────────────────

    public void recordAttack(UUID victim, UUID attacker) {
        assistTracker.recordHit(victim, attacker);
    }

    public Player getRecentAttacker(UUID victim) {
        UUID id = assistTracker.getKiller(victim);
        return id != null ? Bukkit.getPlayer(id) : null;
    }

    public void handleDeath(Player victim, Player killer, String reason) {
        if (!getState().isRunning()) return;
        PlayerStats ps = stats.get(victim.getUniqueId());
        if (ps == null || !ps.isAlive()) return;

        if (show != null && "game.reason.void".equals(reason)) {
            var t = plugin.getKmcCore().getTeamManager().getTeamByPlayer(victim.getUniqueId());
            show.star(victim.getLocation(), nl.kmc.kmccore.fx.Boxes.concrete(t == null ? ChatColor.WHITE : t.getColor()));
        }
        final int place = (int) stats.values().stream().filter(PlayerStats::isAlive).count();
        ps.eliminate(eliminationCounter++);
        nl.kmc.core.Ghosts.apply(victim);
        victim.getInventory().clear();
        victim.getActivePotionEffects().forEach(e -> victim.removePotionEffect(e.getType()));
        victim.setHealth(20);
        victim.setFoodLevel(20);

        if (killer != null && !killer.equals(victim)) {
            api.games().announceElimination(victim.getUniqueId(), killer.getUniqueId(), registration.getId());
            PlayerStats ks = stats.get(killer.getUniqueId());
            if (ks != null) ks.incrementKills();
            contracts.onKill(killer);
            UUID assistId = assistTracker.getAssist(victim.getUniqueId());
            pay(killer.getUniqueId(), "kill");
            if (!firstBlood) { firstBlood = true; pay(killer.getUniqueId(), "first"); }
            if ("game.reason.void".equals(reason)) pay(killer.getUniqueId(), "void");
            if (assistId != null) {
                pay(assistId, "assist");
                Player assistPlayer = Bukkit.getPlayer(assistId);
                if (assistPlayer != null)
                    assistPlayer.sendMessage(api.tr(assistId, "game.assist", api.points().worth(registration.getId(), "assist"), victim.getName()));
            }
            assistTracker.clear(victim.getUniqueId());

            broadcast("§c☠ §7" + victim.getName() + " §8← §e" + killer.getName()
                    + nl.kmc.game.api.GamePlayerUtil.placeTag(place));
        } else {
            assistTracker.clear(victim.getUniqueId());
            for (Player rp : Bukkit.getOnlinePlayers())
                rp.sendMessage("§c☠ §7" + victim.getName() + " §7" + api.tr(rp.getUniqueId(), reason)
                        + nl.kmc.game.api.GamePlayerUtil.placeTag(place));
        }

        victim.sendTitle(api.tr(victim.getUniqueId(), "game.eliminated.title"),
                "§7" + api.tr(victim.getUniqueId(), reason), 10, 50, 10);

        outlast("outlast", stats.values().stream().filter(PlayerStats::isAlive).map(PlayerStats::getUuid).toList());

        checkWinCondition();
        updateBossBar();
    }

    void announce(String key, Object... args) { tellKey(key, args); }

    public SupplyContracts contracts() { return contracts; }

    void payContract(UUID id, boolean first) { pay(id, first ? "contract1" : "contract"); }

    int contractPoints(boolean first) { return api.points().worth(registration.getId(), first ? "contract1" : "contract"); }

    private boolean firstBlood;
    private final Set<org.bukkit.block.Block> openedInMiddle = new HashSet<>();

    /** The first one to open a chest in the middle gets something for it: the first four chests of a round. */
    public void onChestOpened(Player p, org.bukkit.block.Block b) {
        PlayerStats ps = stats.get(p.getUniqueId());
        var am = plugin.getArenaManager();
        if (ps != null && ps.isAlive() && openedInMiddle.size() < 4 && SupplyContracts.within(b.getLocation(), am.getMiddleSpawn(), am.getMiddleRadius()) && openedInMiddle.add(b)) pay(p.getUniqueId(), "middle");
    }

    public boolean isPvpAllowed() { return getState() == GameState.ACTIVE || deathmatchActive; }

    public Map<UUID, PlayerStats> getStatsMap() { return Collections.unmodifiableMap(stats); }

    // ── Internal helpers ──────────────────────────────────────────────────────

    private boolean buildTeamMap() {
        var islands = new ArrayList<>(plugin.getArenaManager().getIslands().values());
        if (islands.size() < 2) return false;

        Set<String> teamsWithPlayers = new LinkedHashSet<>();
        Map<UUID, String> playerToKmcTeam = new HashMap<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            var t = plugin.getKmcCore().getTeamManager().getTeamByPlayer(p.getUniqueId());
            if (t != null) {
                teamsWithPlayers.add(t.getId());
                playerToKmcTeam.put(p.getUniqueId(), t.getId());
            }
        }

        // Assign teams to islands (bound first, then round-robin)
        Set<String> usedIslands = new HashSet<>();
        Map<String, Team> kmcToSw = new HashMap<>();
        for (Island island : islands) {
            String bound = island.getTeamId();
            if (bound == null || !teamsWithPlayers.contains(bound)) continue;
            var kmcTeam = plugin.getKmcCore().getTeamManager().getTeam(bound);
            if (kmcTeam == null) continue;
            Team t = new Team(bound, kmcTeam.getDisplayName(), kmcTeam.getColor(), island);
            teams.put(bound, t);
            kmcToSw.put(bound, t);
            usedIslands.add(island.getId());
        }
        List<Island> freeIslands = islands.stream().filter(i -> !usedIslands.contains(i.getId())).toList();
        int idx = 0;
        for (String kmcId : teamsWithPlayers) {
            if (kmcToSw.containsKey(kmcId) || idx >= freeIslands.size()) continue;
            var kmcTeam = plugin.getKmcCore().getTeamManager().getTeam(kmcId);
            if (kmcTeam == null) continue;
            Team t = new Team(kmcId, kmcTeam.getDisplayName(), kmcTeam.getColor(), freeIslands.get(idx++));
            teams.put(kmcId, t);
            kmcToSw.put(kmcId, t);
        }
        if (teams.size() < 2) return false;

        // Assign players to teams + build stats map
        var teamList = new ArrayList<>(teams.values());
        int wrap = 0;
        for (Player p : Bukkit.getOnlinePlayers()) {
            String kmcId = playerToKmcTeam.get(p.getUniqueId());
            Team target  = kmcId != null && kmcToSw.containsKey(kmcId)
                    ? kmcToSw.get(kmcId)
                    : teamList.get(wrap++ % teamList.size());
            target.addMember(p.getUniqueId());
            stats.put(p.getUniqueId(), new PlayerStats(p.getUniqueId(), p.getName(), target.getId()));
        }
        return !stats.isEmpty();
    }

    /** A stack of building blocks (game.start-blocks, default oak planks) so everybody can bridge from the start. */
    private void giveStartBlocks(Player p) {
        org.bukkit.Material m = org.bukkit.Material.matchMaterial(plugin.getConfig().getString("game.start-blocks", "OAK_PLANKS"));
        int amount = plugin.getConfig().getInt("game.start-blocks-amount", 64);
        if (m != null && m.isItem() && amount > 0) p.getInventory().addItem(new org.bukkit.inventory.ItemStack(m, Math.min(amount, m.getMaxStackSize())));
    }

    private void teleportAndFreezePlayers() {
        int countdownTicks = plugin.getConfig().getInt("game.countdown-seconds", 15) * 20;
        for (Team t : teams.values()) {
            int memberIdx = 0;
            for (UUID uuid : t.getMembers()) {
                Player p = Bukkit.getPlayer(uuid);
                if (p == null) { memberIdx++; continue; }
                p.teleport((Location) t.getIsland().getSpawnForMember(memberIdx++));
                GamePlayerUtil.resetPlayer(p);
                p.setGameMode(GameMode.SURVIVAL);   // SkyWars is about building bridges and looting — not adventure mode
                giveStartBlocks(p);
                GamePlayerUtil.freezePlayer(p, countdownTicks);
            }
        }
    }

    /**
     * {@code /sw chaos <restock|deathmatch|ring>}: the timed events of the game, right now.
     * @return a message for the admin
     */
    public String forceEvent(String what) {
        if (!getState().isRunning()) return "§cEr is geen game bezig.";
        switch (what == null ? "" : what.toLowerCase(java.util.Locale.ROOT)) {
            case "restock" -> {
                int n = plugin.getChestStocker().restockKnown();
                tellKey("sw.restock", n);
                return "§aAlle " + n + " kisten van de map zijn opnieuw gevuld (kapotte kisten komen terug).";
            }
            case "deathmatch", "ring" -> {
                if (deathmatchActive) return "§7Het deathmatch loopt al.";
                beginDeathmatch();
                return "§aHet deathmatch begint nu.";
            }
            case "contract" -> {
                if (!combatLive) return "§cDe ronde is nog niet begonnen.";
                return contracts.next(null) ? "§aEr is een nieuw contract." : "§cEr zijn geen contracten ingesteld (contracts.tasks).";
            }
            case "turn" -> { return show != null && show.turnRing() ? "§aDe ring draait." : "§cDe ring kan nu niet draaien."; }
            case "moon" -> { if (show == null) return "§cDe show staat uit."; show.moon(0.99); show.breakMoon(); return "§aDe maan breekt."; }
            case "collide" -> { return collide() ? "§aDe eilanden botsen." : "§cDe eilanden kunnen nu niet botsen."; }
            default -> { return "§cKies uit: restock, deathmatch, contract, turn, moon, collide"; }
        }
    }

    // ── The sky: what happens when ────────────────────────────────────────────

    private SkyShow show;
    private boolean collided;

    private List<Player> living() {
        List<Player> l = new ArrayList<>();
        for (PlayerStats ps : stats.values()) { Player p = ps.isAlive() ? Bukkit.getPlayer(ps.getUuid()) : null; if (p != null && !nl.kmc.core.Ghosts.isOut(p)) l.add(p); }
        return l;
    }

    /** Where the spawn of this island is now: islands can move. */
    Location where(Island i) { return show == null ? i.getSpawn() : show.now(i); }

    private int at(String key, int def) { return plugin.getConfig().getInt("show." + key, def); }
    private int collideAt() { return at("collide-at-seconds", 260); }

    private void showSecond() {
        if (show == null) return;
        int now = plugin.getConfig().getInt("game.max-duration-seconds", 600) - remainingSeconds, breaks = at("moon-at-seconds", 150);
        for (int s : plugin.getConfig().contains("show.ring-at-seconds") ? plugin.getConfig().getIntegerList("show.ring-at-seconds") : List.of(75, 205)) {
            if (now == s - 5) sky("turn");
            if (now == s) show.turnRing();
        }
        if (breaks > 0 && now < breaks) show.moon(now / (double) breaks);
        if (breaks > 0 && now == breaks - 8) sky("moon");
        if (breaks > 0 && now == breaks) show.breakMoon();
        if (!collided && collideAt() > 0 && now >= collideAt()) { if (show.canCollide() && !show.busy()) collide(); else if (!show.canCollide()) { collided = true; } }
    }

    private void sky(String key) { titleKey("sw.sky." + key, 6, 60, 14); }

    private boolean collide() {
        if (collided || show == null || !show.collide(far -> { if (getState().isRunning() && borderRingTask == null) startBorderRing(far + 5); })) return false;
        collided = true;
        sky("collide");
        return true;
    }

    private void beginDeathmatch() {
        deathmatchActive = true;
        tellKey("game.deathmatch.chat");
        titleKey("game.deathmatch", 10, 60, 20);

        var glow = GamePlayerUtil.glowing();
        if (glow != null) {
            stats.values().stream().filter(PlayerStats::isAlive).forEach(ps -> {
                Player p = Bukkit.getPlayer(ps.getUuid());
                if (p != null) p.addPotionEffect(new PotionEffect(glow, Integer.MAX_VALUE, 0, true, false, true));
            });
        }
    }

    /**
     * The shared closing particle ring (nl.kmc.game.api.ShrinkingBorderRing): it starts at the
     * outer islands and shrinks toward the middle island, damaging anyone outside it.
     */
    private void startBorderRing(double from) {
        Location mid = plugin.getArenaManager().getMiddleSpawn();
        if (mid == null) return;
        double far = 0;
        for (var isl : plugin.getArenaManager().getIslands().values()) {
            Location s = isl.getSpawn();
            if (s == null || s.getWorld() == null || !s.getWorld().equals(mid.getWorld())) continue;
            far = Math.max(far, Math.hypot(s.getX() - mid.getX(), s.getZ() - mid.getZ()));
        }
        double start = plugin.getConfig().getDouble("game.border-start-radius", 0);
        if (from > 0) start = from;
        else if (start <= 0) start = Math.max(30, far + 14);
        double min = plugin.getConfig().getDouble("game.border-min-radius", 8);
        int shrinkSec = plugin.getConfig().getInt("game.border-shrink-seconds", 0);
        if (shrinkSec <= 0) shrinkSec = Math.max(30, remainingSeconds - 20);
        double perSec = (start - min) / shrinkSec;
        double damage = plugin.getConfig().getDouble("game.border-damage", 1.0);
        double buffer = plugin.getConfig().getDouble("game.border-buffer", 2.0);

        borderRing = new nl.kmc.game.api.ShrinkingBorderRing(mid, start, min, perSec, damage, buffer, org.bukkit.Particle.FLAME);
        borderRingTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!getState().isRunning()) return;
            var alive = stats.values().stream().filter(PlayerStats::isAlive)
                    .map(ps -> Bukkit.getPlayer(ps.getUuid()))
                    .filter(java.util.Objects::nonNull).toList();
            borderRing.tick(alive);
        }, 20L, 20L);
    }

    private void checkVoidFalls() {
        if (!getState().isRunning()) return;
        int voidY = plugin.getArenaManager().getVoidYLevel();
        for (UUID uuid : new ArrayList<>(stats.keySet())) {
            PlayerStats ps = stats.get(uuid);
            if (ps == null || !ps.isAlive()) continue;
            Player p = Bukkit.getPlayer(uuid);
            if (p == null || nl.kmc.core.Ghosts.isOut(p)) continue;
            if (p.getLocation().getY() < voidY) handleDeath(p, getRecentAttacker(uuid), "game.reason.void");
        }
    }

    private void checkWinCondition() {
        Set<String> aliveTeams = new HashSet<>();
        stats.values().stream().filter(PlayerStats::isAlive).forEach(ps -> aliveTeams.add(ps.getTeamId()));
        if (aliveTeams.size() == 1) for (PlayerStats ps : stats.values()) if (aliveTeams.contains(ps.getTeamId())) pay(ps.getUuid(), "last");
        if (aliveTeams.size() <= 1) end();
    }

    private void updateBossBar() {
        if (bossBar == null) return;
        int aliveTeams = 0, alivePlayers = 0;
        for (Team t : teams.values()) {
            int n = countAlive(t);
            if (n > 0) { aliveTeams++; alivePlayers += n; }
        }
        int min = remainingSeconds / 60, sec = remainingSeconds % 60;
        String phase = deathmatchActive ? "§4DEATHMATCH" : "§cPVP";
        bossBar.setTitle(ChatColor.translateAlternateColorCodes('&',
                phase + " §8| §e" + aliveTeams + "T §7(" + alivePlayers
                + "👤) §8| §b" + String.format("%02d:%02d", min, sec)));
        int totalSec = plugin.getConfig().getInt("game.max-duration-seconds", 600);
        bossBar.setProgress(Math.max(0, Math.min(1, (double) remainingSeconds / totalSec)));
    }

    private int countAlive(Team team) {
        return (int) team.getMembers().stream()
                .filter(uuid -> { PlayerStats ps = stats.get(uuid); return ps != null && ps.isAlive(); })
                .count();
    }

    private int teamKills(Team team) {
        return team.getMembers().stream()
                .mapToInt(uuid -> { PlayerStats ps = stats.get(uuid); return ps != null ? ps.getKills() : 0; })
                .sum();
    }

    private void cancelTasks() {
        cancel(gameTimerTask);      gameTimerTask      = null;
        cancel(voidCheckTask);      voidCheckTask      = null;
        cancel(deathmatchRingTask); deathmatchRingTask = null;
        cancel(restockTask);        restockTask        = null;
        cancel(borderRingTask);     borderRingTask     = null;
        if (startFlow != null) { startFlow.cancel(); startFlow = null; }
    }

    private void cancel(BukkitTask t) { if (t != null) t.cancel(); }

}
