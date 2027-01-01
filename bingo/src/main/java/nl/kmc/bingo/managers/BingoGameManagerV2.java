package nl.kmc.bingo.managers;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.game.api.*;
import nl.kmc.game.api.GamePlayerUtil;
import nl.kmc.bingo.BingoPlugin;
import nl.kmc.bingo.models.BingoCard;
import nl.kmc.bingo.models.TeamCardState;
import nl.kmc.bingo.objectives.BingoObjective;
import nl.kmc.bingo.util.SafeSpawnHelper;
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
 * V2 Bingo manager — teams race to complete bingo objectives on a shared card.
 *
 * <p>All teams get the same card (same seed). First team to complete a line,
 * or the team with the most squares when time runs out, wins.
 */
public final class BingoGameManagerV2 extends BaseGameManager {

    private final BingoPlugin plugin;

    private BingoCard                   currentCard;
    private final Map<String, TeamCardState> teamStates  = new LinkedHashMap<>();
    private final Set<UUID>             participants = new HashSet<>();
    /** squareIndex → how many teams have completed it (for "1e/2e/3e" ordinals). */
    private final Map<Integer, Integer> squareCompletions = new HashMap<>();

    /** How many squares each player got, and the teams that already got the bonus for taking part together. */
    private final Map<UUID, Integer> squaresBy = new HashMap<>();
    private final Set<String> together = new HashSet<>();
    private boolean anyLine;

    private BukkitTask gameTimerTask;
    private BossBar    bossBar;
    private int        remainingSeconds;
    private StandardStartFlow startFlow;

    public BingoGameManagerV2(BingoPlugin plugin, GameRegistration reg, StatisticsService stats) {
        super(plugin, reg, stats);
        this.plugin = plugin;
    }

    @Override
    protected void onPrepare() {
        teamStates.clear();
        participants.clear();
        squareCompletions.clear();
        squaresBy.clear();
        together.clear();
        anyLine = false;

        long seed = System.currentTimeMillis();
        // the world first: in the world of 25 lands the card follows the map
        plugin.getWorldManager().createGameWorldSync();
        var landsWorld = plugin.getWorldManager().lands() ? plugin.getWorldManager().landsWorld() : null;
        currentCard = landsWorld != null
                ? new BingoCard(landsWorld.map.card(new Random(seed)).stream().map(f -> (BingoObjective) new nl.kmc.bingo.objectives.CollectObjective(Material.valueOf(f.item()), f.amount())).toList())
                : plugin.getCardGenerator().generate(seed);

        // Build team states and spawn players
        List<nl.kmc.core.domain.KMCTeam> activeTeams = new ArrayList<>();
        for (nl.kmc.core.domain.KMCTeam team : plugin.getKmcCore().getTeamManager().getAllTeams()) {
            boolean anyOnline = team.getMembers().stream().anyMatch(u -> Bukkit.getPlayer(u) != null);
            if (!anyOnline) continue;
            activeTeams.add(team);
            teamStates.put(team.getId(), new TeamCardState(team.getId(), currentCard));
            participants.addAll(team.getMembers());
        }

        // Spawn inside the freshly-cloned game world (or the template as fallback).
        Location baseSpawn = plugin.getWorldManager().getDefaultSpawn();

        // Bingo always plays in clear daylight — force day + dry weather and lock it.
        if (baseSpawn != null && baseSpawn.getWorld() != null) {
            var w = baseSpawn.getWorld();
            w.setTime(1000);
            w.setStorm(false);
            w.setThundering(false);
            w.setClearWeatherDuration(Integer.MAX_VALUE);
            nl.kmc.game.api.WorldRules.set(w, nl.kmc.game.api.WorldRules.Rule.ADVANCE_TIME, false);
            nl.kmc.game.api.WorldRules.set(w, nl.kmc.game.api.WorldRules.Rule.ADVANCE_WEATHER, false);
        }

        List<Location> anchors = landsWorld != null ? List.of() : SafeSpawnHelper.findTeamSpawns(baseSpawn, activeTeams.size());
        if (landsWorld != null) lands = new nl.kmc.bingo.lands.LandsPlay(plugin, this, plugin.getWorldManager().getGameWorld(), landsWorld,
                Arrays.stream(currentCard.getObjectives()).map(BingoObjective::getDisplayIcon).toList());
        int place = 0;

        PotionEffectType jumpType;
        try { jumpType = RegistryAccess.registryAccess().getRegistry(RegistryKey.MOB_EFFECT)
                .get(NamespacedKey.minecraft("jump_boost")); } catch (Exception e) { jumpType = null; }
        int countdownSec = plugin.getConfig().getInt("game.countdown-seconds", 15);

        for (int i = 0; i < activeTeams.size(); i++) {
            nl.kmc.core.domain.KMCTeam team = activeTeams.get(i);
            Location anchor = i < anchors.size() ? anchors.get(i) : baseSpawn;
            List<UUID> online = team.getMembers().stream()
                    .filter(u -> Bukkit.getPlayer(u) != null).toList();
            List<Location> spots = landsWorld != null ? campSpots(baseSpawn.getWorld(), place, online.size()) : SafeSpawnHelper.findPlayerSpawnsNearAnchor(anchor, online.size());
            place += online.size();
            for (int m = 0; m < online.size(); m++) {
                UUID uuid = online.get(m);
                Player p = Bukkit.getPlayer(uuid);
                if (p == null) continue;
                Location spot = m < spots.size() ? spots.get(m) : anchor;
                GamePlayerUtil.safeTeleport(p, spot);
                p.setGameMode(GameMode.SURVIVAL);
                p.getInventory().clear();
                p.setHealth(20); p.setFoodLevel(20);
                giveKit(p);
                int ticks = countdownSec * 20;
                GamePlayerUtil.freezePlayer(p, ticks);
                nl.kmc.game.api.GamePlayerUtil.freezeJump(p, ticks);
            }
        }

        bossBar = Bukkit.createBossBar(ChatColor.GOLD + "" + ChatColor.BOLD + "Bingo!",
                BarColor.YELLOW, BarStyle.SOLID);
        Bukkit.getOnlinePlayers().forEach(bossBar::addPlayer);

        List<Player> parts = participants.stream()
                .map(Bukkit::getPlayer).filter(Objects::nonNull).toList();
        Location flyoverCenter = baseSpawn;

        startFlow = new StandardStartFlow(plugin, api, registration.getId(),
                () -> getState().isRunning(), this::broadcast,
                new StandardStartFlow.Callbacks() {
                    @Override public List<Player> participants() { return parts; }
                    @Override public String introTitle() { return "§6§lBINGO"; }
                    @Override public String introSubtitle() { return "@bingo.intro-sub"; }
                    @Override public List<String> defaultTutorialMessages() {
                        return landsWorld != null ? List.of("@bingo.lands.tut.1", "@bingo.lands.tut.2", "@bingo.lands.tut.3", "@bingo.lands.tut.4", "@bingo.lands.tut.5")
                                : List.of("@bingo.tut.1", "@bingo.tut.2", "@bingo.tut.3", "@bingo.tut.4");
                    }
                    @Override public Location flyoverCenter() { return flyoverCenter; }
                    @Override public void onFinished() { beginCollecting(); }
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

    private void beginCollecting() {
        remainingSeconds = plugin.getConfig().getInt("game.max-duration-seconds", 900);

        for (UUID uuid : participants) {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null) continue;
            p.sendTitle(ChatColor.GOLD + "" + ChatColor.BOLD + "BINGO!",
                    api.tr(uuid, "bingo.go-sub"), 0, 40, 10);
        }

        if (lands != null) lands.open();
        bossBar.setColor(BarColor.GREEN);
        updateBossBar();

        gameTimerTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (tournamentPaused()) return;
            remainingSeconds--;
            updateBossBar();
            if (remainingSeconds <= 0) end();
        }, 20L, 20L);
    }

    @Override
    protected void onGameEnd() {
        if (gameTimerTask != null) { gameTimerTask.cancel(); gameTimerTask = null; }
        if (bossBar       != null) { bossBar.removeAll();   bossBar       = null; }
        if (startFlow     != null) { startFlow.cancel();    startFlow     = null; }
        if (lands         != null) { lands.clear();         lands         = null; }

        // Rank teams: first by lines completed, then squares completed
        List<TeamCardState> ranked = new ArrayList<>(teamStates.values());
        ranked.sort((a, b) -> {
            int diff = Integer.compare(b.getCompletedLineCount(), a.getCompletedLineCount());
            return diff != 0 ? diff : Integer.compare(b.getCompletedSquareCount(), a.getCompletedSquareCount());
        });

        api.points().rankTeams(registration.getId(), ranked.stream().map(TeamCardState::getTeamId).toList());

        Map<String, Integer> teamRankMap = new HashMap<>();
        for (int i = 0; i < ranked.size(); i++) teamRankMap.put(ranked.get(i).getTeamId(), i + 1);

        List<UUID> finishOrder = new ArrayList<>();
        for (TeamCardState ts : ranked) {
            List<UUID> teamMembers = new ArrayList<>();
            for (UUID uuid : participants) {
                var kmcTeam = plugin.getKmcCore().getTeamManager().getTeamByPlayer(uuid);
                if (kmcTeam != null && kmcTeam.getId().equals(ts.getTeamId())) teamMembers.add(uuid);
            }
            for (UUID uuid : teamMembers) {
                finishOrder.add(uuid);
                Player p = Bukkit.getPlayer(uuid);
                String name = p != null ? p.getName() : uuid.toString();
                api.games().recordGameParticipation(uuid, name, registration.getId(),
                        teamRankMap.getOrDefault(ts.getTeamId(), 99) == 1);
            }
        }

        String winnerDesc = ranked.isEmpty() ? "No winner"
                : "Team " + ranked.get(0).getTeamId() + " (" + ranked.get(0).getCompletedLineCount() + " lines)";

        returnToLobby();
        teamStates.clear();
        participants.clear();
        fireResult(winnerDesc, null, null, finishOrder);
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
        var kmcTeam = plugin.getKmcCore().getTeamManager().getTeamByPlayer(player.getUniqueId());
        if (kmcTeam != null) {
            TeamCardState ts = teamStates.get(kmcTeam.getId());
            if (ts != null) s.extra.put("squares", ts.getCompletedSquareCount());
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
        if (lands != null && lands.season() != null) l.add(api.tr(id, "bingo.season." + lands.season().key() + ".sb"));
        var kt = plugin.getKmcCore().getTeamManager().getTeamByPlayer(id);
        TeamCardState mine = kt != null ? teamStates.get(kt.getId()) : null;
        if (mine != null) {
            l.add("");
            l.add(api.tr(id, "sb.bingo.your-team"));
            l.add(api.tr(id, "sb.bingo.squares", mine.getCompletedSquareCount()));
            l.add(api.tr(id, "sb.bingo.lines", mine.getCompletedLineCount()));
        }
        l.add("");
        l.add(api.tr(id, "sb.bingo.teams"));
        teamStates.values().stream()
                .sorted((a, b) -> b.getCompletedLineCount() - a.getCompletedLineCount())
                .limit(4)
                .forEach(ts -> l.add(api.tr(id, "sb.bingo.team-entry", ts.getTeamId(),
                        ts.getCompletedLineCount(), ts.getCompletedSquareCount())));
        return l;
    }

    @Override
    protected ArenaValidator getArenaValidator() {
        return new ArenaValidator() {
            @Override public String getGameName() { return "Bingo"; }
            @Override public ValidationResult validate() {
                ValidationResult r = new ValidationResult();
                if (!plugin.getWorldManager().templateExists())
                    r.addError("Bingo template world '" + plugin.getWorldManager().getTemplateWorldName() + "' not found.");
                return r;
            }
        };
    }

    // ── The world of 25 lands ─────────────────────────────────────────────────

    private nl.kmc.bingo.lands.LandsPlay lands;

    /** What happens in the world of 25 lands, or null when another world is played in. */
    public nl.kmc.bingo.lands.LandsPlay lands() { return lands; }
    public boolean paused() { return tournamentPaused(); }
    public boolean takesPart(UUID id) { return participants.contains(id); }
    public String text(Player p, String key, Object... args) { return api.tr(p.getUniqueId(), key, args); }

    /** "8x Cactus": what this square asks for. */
    public String squareText(int square) {
        return net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(currentCard.get(square).getDisplayName());
    }

    /** Beside the map of the camp, along its four edges. */
    private static List<Location> campSpots(World w, int from, int n) {
        List<Location> all = new ArrayList<>();
        for (int side = 0; side < 4; side++) for (double k : new double[]{3.6, 5, 6.4, 7.8}) for (int s = -1; s <= 1; s += 2) {
            double a = side < 2 ? (side * 2 - 1) * 12 : s * k, b = side < 2 ? s * k : (side * 2 - 5) * 12;
            Location l = new Location(w, a + 0.5, nl.kmc.bingo.lands.LandMap.CAMP, b + 0.5);
            all.add(l.setDirection(new org.bukkit.util.Vector(-a, 0, -b)));
        }
        List<Location> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(all.get((from + i) % all.size()));
        return out;
    }

    /** Tools (in the world of 25 lands) or the starter kit, and the card to open. */
    private void giveKit(Player p) {
        int slot = 0;
        for (String s : plugin.getConfig().getStringList(lands != null ? "lands.kit" : "game.starter-kit")) {
            String[] a = s.split(":");
            Material m = Material.matchMaterial(a[0]);
            if (m == null) { plugin.getLogger().warning("Bad kit entry in config: " + s); continue; }
            org.bukkit.inventory.ItemStack it = new org.bukkit.inventory.ItemStack(m, m.getMaxStackSize() == 1 ? 1 : a.length > 1 ? Integer.parseInt(a[1].trim()) : 1);
            if (m.getMaxDurability() > 0) it.editMeta(x -> { x.setUnbreakable(true); if (!m.name().endsWith("SWORD")) x.addEnchant(org.bukkit.enchantments.Enchantment.EFFICIENCY, 4, true); });
            p.getInventory().setItem(slot++, it);
        }
        org.bukkit.inventory.ItemStack card = new org.bukkit.inventory.ItemStack(Material.ENCHANTED_BOOK);
        card.editMeta(x -> { x.setDisplayName(api.tr(p.getUniqueId(), "bingo.card-item")); x.getPersistentDataContainer().set(cardKey(), org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1); });
        p.getInventory().setItem(8, card);
    }

    private NamespacedKey cardKey() { return new NamespacedKey(plugin, "card"); }
    private boolean isCard(org.bukkit.inventory.ItemStack it) { return it != null && it.hasItemMeta() && it.getItemMeta().getPersistentDataContainer().has(cardKey()); }

    @org.bukkit.event.EventHandler
    public void onCard(org.bukkit.event.player.PlayerInteractEvent e) {
        if (!isRunning() || !isCard(e.getItem()) || !e.getAction().isRightClick()) return;
        e.setCancelled(true);
        nl.kmc.bingo.util.CardGUI.open(plugin, e.getPlayer());
    }

    @org.bukkit.event.EventHandler
    public void onCardDrop(org.bukkit.event.player.PlayerDropItemEvent e) { if (isRunning() && isCard(e.getItemDrop().getItemStack())) e.setCancelled(true); }

    /** Whoever dies comes back in this world, not on the main one. */
    @org.bukkit.event.EventHandler
    public void onBack(org.bukkit.event.player.PlayerRespawnEvent e) {
        if (!isRunning() || !takesPart(e.getPlayer().getUniqueId())) return;
        Location l = plugin.getWorldManager().getDefaultSpawn();
        if (l != null) e.setRespawnLocation(l);
    }

    private static final int TO_THE_CARD = 44;

    /** The item flies up to the card in the sky, its square flips over, and a full line shoots a beam. */
    private void skyCard(Player player, nl.kmc.core.domain.KMCTeam team, TeamCardState ts, int square, List<Integer> before) {
        var show = lands;
        Material colour = nl.kmc.kmccore.fx.Boxes.concrete(team.getColor());
        show.fx.fly(currentCard.get(square).getDisplayIcon(), player.getLocation().add(0, 2, 0), show.card.at(square), 12, TO_THE_CARD, 4, () -> show.card.got(square, colour));
        show.fx.beam(player.getLocation(), 10, 0.8, 20, Material.SEA_LANTERN, colour);
        player.playSound(player.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1f, 0.8f);
        for (int line : ts.getCompletedLines()) if (!before.contains(line)) show.fx.later(TO_THE_CARD + 30, () -> show.card.line(BingoCard.lineIndices(line), colour));
    }

    /** What a meteor gives this player: everything one open square of his team asks for, the hard ones first; null when the card is full. */
    public org.bukkit.inventory.ItemStack missing(Player p) {
        var team = plugin.getKmcCore().getTeamManager().getTeamByPlayer(p.getUniqueId());
        TeamCardState ts = team == null ? null : teamStates.get(team.getId());
        if (ts == null) return null;
        List<Integer> left = new ArrayList<>();
        for (int i = 0; i < BingoCard.TOTAL; i++) if (!ts.isCompleted(i)) left.add(i);
        Collections.shuffle(left);
        left.sort(Comparator.comparing(i -> !isHard(currentCard.get(i))));
        if (left.isEmpty()) return null;
        BingoObjective o = currentCard.get(left.getFirst());
        return new org.bukkit.inventory.ItemStack(o.getDisplayIcon(), o.getTargetAmount());
    }

    // ── Public API ────────────────────────────────────────────────────────────

    /** A team just completed a square of its card; {@code player} brought in the last item. */
    private void onSquare(Player player, nl.kmc.core.domain.KMCTeam kmcTeam, TeamCardState ts, int squareIndex, List<Integer> before) {
        int prevLines = before.size();
        if (lands != null) skyCard(player, kmcTeam, ts, squareIndex, before);
        BingoObjective objective = currentCard.get(squareIndex);
        UUID by = player.getUniqueId();
        List<UUID> crew = kmcTeam.getMembers().stream().filter(u -> Bukkit.getPlayer(u) != null).toList();
        String game = registration.getId();

        // Ordinal: how manieth team completed THIS item (1e/2e/3e ...).
        int ordinal = squareCompletions.merge(squareIndex, 1, Integer::sum);
        List<String> earned = new ArrayList<>(List.of("square"));
        if (ordinal <= 3) earned.add("rank" + ordinal);
        if (isHard(objective)) earned.add("hard");
        if (remainingSeconds <= 60) earned.add("late");
        int squarePts = 0;
        for (String key : earned) { pay(by, key); squarePts += api.points().worth(game, key); }

        squaresBy.merge(by, 1, Integer::sum);
        if (crew.size() > 1 && crew.stream().allMatch(u -> squaresBy.getOrDefault(u, 0) >= 2) && together.add(kmcTeam.getId()))
            api.points().teamAction(game, crew, "everyone", 1);
        int last = BingoCard.TOTAL - 1, side = BingoCard.SIZE - 1;
        int[] corners = {0, side, last - side, last};
        if (Arrays.stream(corners).anyMatch(c -> c == squareIndex) && Arrays.stream(corners).allMatch(ts::isCompleted))
            api.points().teamAction(game, crew, "corners", 1);

        String item = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(objective.getDisplayName()) + "§7";
        for (Player rp : Bukkit.getOnlinePlayers()) {
            rp.sendMessage(api.tr(rp.getUniqueId(), "bingo.item-done", player.getName(),
                    kmcTeam.getColor() + kmcTeam.getDisplayName() + "§7", item, ordinal, squarePts));
        }

        // Check for line completion (lines are recalculated automatically inside addProgress)
        int newLines = ts.getCompletedLineCount();
        if (newLines > prevLines) {
            int lines = newLines - prevLines, linePts = api.points().worth(game, "line") * lines;
            api.points().teamAction(game, crew, "line", lines);
            if (!anyLine) {
                anyLine = true;
                api.points().teamAction(game, crew, "firstline", 1);
                linePts += api.points().worth(game, "firstline");
            }
            tellKey("bingo.line", kmcTeam.getDisplayName(), linePts);

            // Check full card
            if (ts.getCompletedSquareCount() >= currentCard.getObjectives().length) {
                api.points().teamAction(game, crew, "card", 1);
                tellKey("bingo.full", kmcTeam.getDisplayName());
                end();
                return;
            }
        }

        updateBossBar();
    }

    /** Is this one of the items that take real work to get (card.hard)? */
    public boolean isHard(BingoObjective objective) {
        return plugin.getConfig().getStringList("card.hard").contains(objective.getMatchKey());
    }

    public BingoCard getCurrentCard() { return currentCard; }
    public Map<String, TeamCardState> getTeamStates() { return Collections.unmodifiableMap(teamStates); }

    /** Returns the TeamCardState for a given teamId, or null if not active. */
    public TeamCardState getTeamState(String teamId) { return teamStates.get(teamId); }

    /**
     * Recounts a team's CollectObjective progress by tallying all online
     * team-member inventories. Called by InventoryListener on every item change.
     *
     * @param teamId      the team to recount
     * @param triggeredBy the player whose inventory changed (for credit); may be null
     */
    public void recountTeamInventory(String teamId, java.util.UUID triggeredBy) {
        if (!getState().isRunning()) return;
        TeamCardState ts = teamStates.get(teamId);
        if (ts == null) return;
        nl.kmc.core.domain.KMCTeam team =
                plugin.getKmcCore().getTeamManager().getTeam(teamId);
        if (team == null) return;

        // Aggregate item counts across all online team members
        java.util.Map<org.bukkit.Material, Integer> totals =
                new java.util.EnumMap<>(org.bukkit.Material.class);
        for (java.util.UUID memberId : team.getMembers()) {
            org.bukkit.entity.Player p = org.bukkit.Bukkit.getPlayer(memberId);
            if (p == null) continue;
            for (org.bukkit.inventory.ItemStack stack : p.getInventory().getContents()) {
                if (stack == null || stack.getType() == org.bukkit.Material.AIR) continue;
                totals.merge(stack.getType(), stack.getAmount(), Integer::sum);
            }
        }

        // Update progress for every CollectObjective square
        if (currentCard == null) return;
        for (int idx = 0; idx < currentCard.getObjectives().length; idx++) {
            nl.kmc.bingo.objectives.BingoObjective obj = currentCard.getObjectives()[idx];
            if (!(obj instanceof nl.kmc.bingo.objectives.CollectObjective co)) continue;
            int have = totals.getOrDefault(co.getTarget(), 0);
            List<Integer> lines = ts.getCompletedLines();
            if (!ts.setProgress(idx, have)) continue;
            Player by = triggeredBy != null ? Bukkit.getPlayer(triggeredBy) : null;
            if (by == null) by = team.getMembers().stream().map(Bukkit::getPlayer).filter(Objects::nonNull).findFirst().orElse(null);
            if (by != null) onSquare(by, team, ts, idx, lines);
            if (!getState().isRunning()) return;                     // that was the full card
        }
    }

    // ── Internals ─────────────────────────────────────────────────────────────

    private void updateBossBar() {
        if (bossBar == null) return;
        int total = currentCard != null ? currentCard.getObjectives().length : 25;
        int min = remainingSeconds / 60, sec = remainingSeconds % 60;
        StringBuilder sb = new StringBuilder(ChatColor.GOLD + "" + ChatColor.BOLD + "Bingo §8| ");
        teamStates.values().forEach(ts ->
                sb.append("§e").append(ts.getTeamId())
                  .append(" §7").append(ts.getCompletedSquareCount()).append("/").append(total).append(" §8| "));
        sb.append("§b").append(String.format("%02d:%02d", min, sec));
        bossBar.setTitle(sb.toString());
        bossBar.setProgress(Math.max(0, Math.min(1.0, 1.0 - (double) remainingSeconds
                / plugin.getConfig().getInt("game.max-duration-seconds", 900))));
    }

    private void returnToLobby() {
        Location lobby = plugin.getKmcCore().getArenaManager().getLobby();
        participants.forEach(uuid -> {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null) return;
            GamePlayerUtil.resetPlayer(p);
            nl.kmc.game.api.GamePlayerUtil.teleportToLobby(p, lobby);
        });
        plugin.getWorldManager().disposeGameWorld();
    }

}
