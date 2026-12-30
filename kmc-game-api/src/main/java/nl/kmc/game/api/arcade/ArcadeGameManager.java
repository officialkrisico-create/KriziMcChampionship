package nl.kmc.game.api.arcade;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.core.domain.KMCTeam;
import nl.kmc.game.api.*;
import nl.kmc.game.api.arcade.ArcadeLogic.OnceGuard;
import nl.kmc.game.api.arcade.ArcadeLogic.ScoreBook;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.*;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

/**
 * Shared skeleton of the six arcade games. It owns everything that is the same for all of them — prepare
 * (teams, teleport, boss bar, intro), the game loop that stops while the tournament is paused, one-time
 * scoring, optional team PvP with respawns, cleanup and the result — so each game only describes its rules.
 *
 * <p>Scoring goes through the normal KMC API ({@code api.points()}); there is no game-specific currency.
 * Every award has a key, so an event can only ever be booked once per run.
 */
public abstract class ArcadeGameManager extends BaseGameManager {

    public enum Combat { NONE, TEAM_PVP }

    /** What a game hands back when it finishes. */
    public record Result(String winner, UUID mvp, String mvpName, List<UUID> order) {}

    /** The period of the game loop in server ticks. */
    protected static final int STEP = 2;

    protected final JavaPlugin gamePlugin;
    protected final ArenaConfig arena;
    protected final ScoreBook book = new ScoreBook();
    protected final OnceGuard once = new OnceGuard();
    protected final List<UUID> players = new ArrayList<>();
    protected final Map<UUID, String> teamOf = new HashMap<>();
    protected final Set<UUID> gone = new HashSet<>();

    protected String runId = "";
    protected volatile boolean live;
    /** Game time in ticks; does not advance while the tournament is paused. */
    protected long ticks;

    private StandardStartFlow startFlow;
    private BossBar bossBar;
    private BukkitTask loop;
    private boolean ownsDryRun;

    // combat state
    private final Map<UUID, Long> deadUntil = new HashMap<>();
    private final Map<UUID, Long> protectedUntil = new HashMap<>();
    private final Map<UUID, UUID> lastAttacker = new HashMap<>();
    private final Map<UUID, Long> lastAttackTick = new HashMap<>();
    /** Place of a player within his team (0, 1, 2 ...): decides where he stands around the team's spawn. */
    private final Map<UUID, Integer> slotOf = new HashMap<>();
    /** What the players who are away were carrying (see {@link #keepsInventory}). */
    private final Map<UUID, ItemStack[]> bags = new HashMap<>();

    protected ArcadeGameManager(JavaPlugin plugin, GameRegistration reg, StatisticsService stats, ArenaConfig arena) {
        super(plugin, reg, stats);
        this.gamePlugin = plugin;
        this.arena = arena;
    }

    // ── Hooks for the games ───────────────────────────────────────────────────

    protected abstract String titleColored();
    protected abstract String introSubKey();
    protected abstract List<String> tutorialKeys();
    /** Human-readable problems that stop the game from starting; empty = ready. */
    protected abstract List<String> arenaProblems();
    protected abstract List<Location> spawnPoints();
    protected abstract Location flyoverCenter();
    /** Players are on their spawns and frozen; set up the arena state for this run. */
    protected void prepareGame() { }
    /** The countdown is over: gameplay starts now (ticks == 0). */
    protected abstract void beginPlay();
    /** Called every {@link #STEP} ticks while the game is live and not paused. */
    protected abstract void playTick();
    /** Time is up / the game decided: award the final points and return the result. */
    protected abstract Result finishGame();
    /** Remove temporary entities, blocks and tasks; always called, also after an abort. */
    protected void cleanupGame() { }
    protected abstract List<String> sidebar(Player viewer);

    protected Combat combat() { return Combat.NONE; }
    protected int respawnSeconds() { return gamePlugin.getConfig().getInt("combat.respawn-seconds", 5); }
    protected int protectionSeconds() { return gamePlugin.getConfig().getInt("combat.spawn-protection-seconds", 3); }
    protected boolean friendlyFire() { return gamePlugin.getConfig().getBoolean("combat.friendly-fire", false); }
    protected Location respawnLocation(Player p) {
        Location l = spawnLocationFor(p.getUniqueId());
        return l != null ? l : p.getLocation();
    }
    protected void onRespawn(Player p) { }
    /** A player went down (lethal damage while team PvP is on). {@code killer} may be null. */
    protected void onPlayerDown(Player victim, UUID killer) { }
    /** Return true to handle a hit yourself (the base class then ignores it). */
    protected boolean onPlayerHit(Player attacker, Player victim, EntityDamageByEntityEvent e) { return false; }
    /** Somebody lost his connection while the game was live (he is in {@link #gone} already). */
    protected void onPlayerLeft(UUID id) { }
    /**
     * Somebody who lost his connection is back while the game is live. By default he plays on from his respawn place.
     * Return false when he is out: then he watches as a ghost until the game is over.
     */
    protected boolean onPlayerReturn(Player p) { respawnNow(p); return true; }
    /** True when a player who comes back gets back what he was carrying. */
    protected boolean keepsInventory() { return false; }
    /** Where a player stands before the game starts. */
    protected Location startPlace(UUID id) { return spawnLocationFor(id); }
    protected boolean allowBlockChange(Player p, org.bukkit.block.Block b) { return false; }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Override
    protected final void onPrepare() {
        gamePlugin.reloadConfig();
        runId = UUID.randomUUID().toString();
        book.clear();
        once.clear();
        players.clear();
        teamOf.clear();
        gone.clear();
        bags.clear();
        deadUntil.clear();
        protectedUntil.clear();
        lastAttacker.clear();
        lastAttackTick.clear();
        slotOf.clear();
        live = false;
        ticks = 0;

        List<String> problems = arenaProblems();
        if (!problems.isEmpty()) {
            log.severe("Arena not ready: " + problems);
            end();
            return;
        }

        List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());
        List<Location> spawns = spawnPoints();
        for (int i = 0; i < online.size(); i++) {
            Player p = online.get(i);
            players.add(p.getUniqueId());
            teamOf.put(p.getUniqueId(), resolveTeam(p));
        }
        // Players of the same team start next to each other: order by team, then by name.
        players.sort(Comparator.comparing((UUID id) -> teamOf.get(id)).thenComparing(UUID::compareTo));
        Map<String, Integer> perTeam = new HashMap<>();
        for (UUID id : players) slotOf.put(id, perTeam.merge(teamOf.get(id), 1, Integer::sum) - 1);
        for (int i = 0; i < players.size(); i++) {
            Player p = Bukkit.getPlayer(players.get(i));
            if (p == null) continue;
            GamePlayerUtil.resetPlayer(p);
            p.setGameMode(GameMode.ADVENTURE);
            Location s = spawns.isEmpty() ? p.getLocation() : spawnLocationFor(players.get(i));
            GamePlayerUtil.safeTeleport(p, s);
        }

        bossBar = Bukkit.createBossBar(titleColored(), BarColor.WHITE, BarStyle.SOLID);
        online.forEach(bossBar::addPlayer);

        prepareGame();

        startFlow = new StandardStartFlow(gamePlugin, api, registration.getId(),
                () -> getState().isRunning(), this::broadcast,
                new StandardStartFlow.Callbacks() {
                    @Override public List<Player> participants() { return present(); }
                    @Override public String introTitle() { return titleColored(); }
                    @Override public String introSubtitle() { return introSubKey(); }
                    @Override public List<String> defaultTutorialMessages() { return tutorialKeys(); }
                    @Override public Location flyoverCenter() { return ArcadeGameManager.this.flyoverCenter(); }
                    @Override public void onFinished() { beginLive(); }
                });
        startFlow.prepareAndFreeze();
    }

    /** Every participant who is here now; somebody who fell away and came back during the presentation belongs to it again. */
    private List<Player> present() {
        List<Player> out = new ArrayList<>();
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && !gone.contains(id)) out.add(p);
        }
        return out;
    }

    /** The team's spawn point (teams are spread over the spawns) with each member on his own spot around it. */
    protected final Location spawnLocationFor(UUID id) {
        List<Location> sp = spawnPoints();
        if (sp.isEmpty()) return null;
        int team = teamIndex(teamId(id));
        Location base = sp.get(team % sp.size());
        int slot = slotOf.getOrDefault(id, 0) + (team / sp.size()) * 4;
        return faceCenter(spreadAround(base, slot));
    }

    /**
     * {@code at} turned to look at the middle of the arena (the flyover centre, else the middle of the spawn
     * points), so everybody starts looking at the action instead of at a wall.
     */
    protected final Location faceCenter(Location at) {
        if (at == null || at.getWorld() == null) return at;
        Location c = null;
        try { c = flyoverCenter(); } catch (Throwable ignored) { }
        if (c == null || c.getWorld() != at.getWorld()) {
            double x = 0, z = 0;
            int n = 0;
            for (Location l : spawnPoints()) {
                if (l == null || l.getWorld() != at.getWorld()) continue;
                x += l.getX(); z += l.getZ(); n++;
            }
            if (n == 0) return at;
            c = new Location(at.getWorld(), x / n, at.getY(), z / n);
        }
        double dx = c.getX() - at.getX(), dz = c.getZ() - at.getZ();
        if (dx * dx + dz * dz < 1.0) return at;
        Location out = at.clone();
        out.setYaw((float) Math.toDegrees(Math.atan2(-dx, dz)));
        out.setPitch(0f);
        return out;
    }

    /**
     * A standing place around {@code base}: slot 0 is the point itself, the next ones form rings of six at
     * 1.5 blocks apart, so nobody spawns inside somebody else. Spots inside blocks are skipped.
     */
    protected static Location spreadAround(Location base, int slot) {
        if (slot <= 0 || base == null || base.getWorld() == null) return base == null ? null : base.clone();
        int ring = 1 + (slot - 1) / 6;
        for (int pass = 0; pass < 2; pass++) {
            for (double r = 1.5 * ring; r >= 0.9; r -= 0.5) {
                double a = Math.toRadians(60.0 * ((slot - 1) % 6) + 20.0 * ring);
                Location l = base.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r);
                boolean room = l.getBlock().isPassable() && l.clone().add(0, 1, 0).getBlock().isPassable();
                boolean floor = !l.clone().add(0, -1, 0).getBlock().isPassable();
                if (room && (floor || pass == 1)) return l;
            }
        }
        return base.clone();
    }

    @Override protected boolean handlesPlayerPvp() { return true; }   // every arcade game decides damage itself

    @Override protected void onCountdownStart() { /* the start flow runs from onGameStart */ }

    @Override
    protected void onGameStart() {
        if (startFlow != null) startFlow.start();
    }

    private void beginLive() {
        if (!getState().isRunning()) return;
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) GamePlayerUtil.unfreezePlayer(p);
        }
        live = true;
        ticks = 0;
        try { beginPlay(); }
        catch (Throwable t) { log.severe("beginPlay failed: " + t); t.printStackTrace(); end(); return; }
        loop = Bukkit.getScheduler().runTaskTimer(gamePlugin, this::tickLoop, STEP, STEP);
    }

    private void tickLoop() {
        if (!live || !getState().isRunning()) return;
        if (paused()) return;                      // the tournament host paused: nothing advances
        ticks += STEP;
        try {
            reviveDead();
            playTick();
        } catch (Throwable t) {
            log.severe("playTick failed: " + t);
            t.printStackTrace();
        }
    }

    /** True while the tournament host has paused the event. */
    protected boolean paused() {
        return tournamentPaused();
    }

    @Override
    protected final void onGameEnd() {
        boolean wasLive = live;
        live = false;
        if (loop != null) { loop.cancel(); loop = null; }
        if (startFlow != null) { startFlow.cancel(); startFlow = null; }
        if (bossBar != null) { bossBar.removeAll(); bossBar = null; }

        Result r = null;
        try { r = wasLive ? finishGame() : null; }
        catch (Throwable t) { log.severe("finishGame failed: " + t); t.printStackTrace(); }
        try { cleanupGame(); }
        catch (Throwable t) { log.severe("cleanupGame failed: " + t); t.printStackTrace(); }

        List<UUID> order = r != null ? r.order() : new ArrayList<>(players);
        for (int i = 0; i < order.size(); i++) {
            UUID id = order.get(i);
            try {
                api.games().recordGameParticipation(id, nameOf(id), registration.getId(), i == 0 && r != null);
            } catch (Throwable ignored) { }
        }

        Location lobby = nl.kmc.kmccore.KMCCore.getInstance().getArenaManager().getLobby();
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            GamePlayerUtil.resetPlayer(p);
            GamePlayerUtil.teleportToLobby(p, lobby);
        }
        players.clear();
        bags.clear();
        deadUntil.clear();
        protectedUntil.clear();

        if (r != null) fireResult(r.winner(), r.mvp(), r.mvpName(), r.order());
        else fireResult("-", null, null, order);
        if (ownsDryRun) { nl.kmc.core.DryRun.end(); ownsDryRun = false; }
    }

    /** Starts the game as a dry run: everything plays, nothing is booked. */
    public boolean startDry() {
        nl.kmc.core.DryRun.begin(registration.getId());
        ownsDryRun = true;
        if (!start()) {
            nl.kmc.core.DryRun.end();
            ownsDryRun = false;
            return false;
        }
        return true;
    }

    // ── Teams / players ───────────────────────────────────────────────────────

    private String resolveTeam(Player p) {
        try {
            var t = api.teams().getTeamByPlayer(p.getUniqueId());
            if (t.isPresent()) return t.get().getId();
        } catch (Throwable ignored) { }
        return "solo_" + p.getUniqueId().toString().substring(0, 8);
    }

    protected final String teamId(UUID id) { return teamOf.getOrDefault(id, "solo_?"); }

    /** Team ids that have at least one participant, in a stable order. */
    protected final List<String> activeTeams() {
        return new ArrayList<>(new TreeSet<>(teamOf.values()));
    }

    protected final int teamIndex(String teamId) { return Math.max(0, activeTeams().indexOf(teamId)); }

    protected final KMCTeam teamObj(String id) {
        try { return api.teams().getTeam(id).orElse(null); } catch (Throwable t) { return null; }
    }

    protected final String teamName(String id) {
        KMCTeam t = teamObj(id);
        return t != null ? t.getColor() + t.getDisplayName() : "§f" + id;
    }

    protected final ChatColor teamColor(String id) {
        KMCTeam t = teamObj(id);
        return t != null ? t.getColor() : ChatColor.WHITE;
    }

    protected final List<UUID> membersOf(String team) {
        List<UUID> out = new ArrayList<>();
        for (UUID id : players) if (team.equals(teamOf.get(id))) out.add(id);
        return out;
    }

    protected final String nameOf(UUID id) {
        Player p = Bukkit.getPlayer(id);
        if (p != null) return p.getName();
        String n = Bukkit.getOfflinePlayer(id).getName();
        return n != null ? n : id.toString().substring(0, 8);
    }

    protected final boolean isParticipant(UUID id) { return players.contains(id) && !gone.contains(id); }

    /** A participant who is online, alive and in the game (not waiting to respawn, not a spectator). */
    protected final boolean isActive(UUID id) {
        if (!isParticipant(id) || deadUntil.containsKey(id)) return false;
        Player p = Bukkit.getPlayer(id);
        return p != null && p.isOnline() && !nl.kmc.core.Ghosts.isOut(p) && !p.isDead();
    }

    protected final List<Player> activePlayers() {
        List<Player> out = new ArrayList<>();
        for (UUID id : players) if (isActive(id)) out.add(Bukkit.getPlayer(id));
        return out;
    }

    // ── Scoring ───────────────────────────────────────────────────────────────

    /**
     * A player did something that pays (see points.yml, actions). {@code once} = a key that makes it count only once in this run, or null.
     * The score book of the game gets the same plain points, so the standings in the game follow the same rules.
     */
    @Override protected void pay(UUID player, String action, int times) { act(null, player, action, times); }

    protected final boolean act(String once, UUID player, String action) { return act(once, player, action, 1); }

    protected final boolean act(String once, UUID player, String action, int times) {
        if (player == null) return false;
        String team = teamId(player);
        int points = api.points().worth(registration.getId(), action) * times;
        if (points <= 0 || !book.add(once == null ? null : runId + ":" + once, player, team, action, points)) return false;
        api.points().action(registration.getId(), player, action, times);
        return true;
    }

    /** A team did something that pays: split over the players who did it, or over the whole team when {@code who} is empty. */
    protected final boolean actTeam(String once, String team, Collection<UUID> who, String action) { return actTeam(once, team, who, action, 1); }

    protected final boolean actTeam(String once, String team, Collection<UUID> who, String action, int times) {
        if (team == null) return false;
        List<UUID> did = new ArrayList<>();
        if (who != null) for (UUID id : who) if (isParticipant(id) && !did.contains(id)) did.add(id);
        if (did.isEmpty()) did.addAll(membersOf(team));
        int points = api.points().worth(registration.getId(), action) * times;
        if (did.isEmpty() || points <= 0 || !book.add(once == null ? null : runId + ":" + once, null, team, action, points)) return false;
        api.points().teamAction(registration.getId(), did, action, times);
        return true;
    }

    /** What a team earned in this game so far, in plain points. */
    protected final int shownTeamPoints(String team) { return book.team(team); }

    /**
     * Tells the rest of KMC that a player reached a game objective (achievements, the host's live
     * announcements). Nothing here changes scores. {@code player} may be null: then an online member of
     * {@code team} is used, and when nobody is online nothing is reported.
     */
    protected final void reportObjective(UUID player, String team, nl.kmc.core.event.GameObjectiveEvent.Type type) {
        try {
            Player p = player != null ? Bukkit.getPlayer(player) : null;
            if (p == null && team != null) {
                for (UUID id : membersOf(team)) {
                    Player m = Bukkit.getPlayer(id);
                    if (m != null && m.isOnline()) { p = m; break; }
                }
            }
            if (p == null) return;
            new nl.kmc.core.event.GameObjectiveEvent(p, registration.getId(), type).callEvent();
        } catch (Throwable ignored) { }
    }

    /** The end order of a team game. */
    protected final void rankTeams(List<String> bestFirst) { api.points().rankTeams(registration.getId(), bestFirst.stream().filter(t -> !t.startsWith("solo_")).toList()); }

    // ── Boss bar / messages ───────────────────────────────────────────────────

    protected final void bar(String title, double progress, BarColor color) {
        if (bossBar == null) return;
        bossBar.setTitle(title);
        bossBar.setColor(color);
        bossBar.setProgress(Math.max(0, Math.min(1, progress)));
    }

    protected final void actionBar(Player p, String text) {
        p.sendActionBar(net.kyori.adventure.text.Component.text(text));
    }

    protected final String tr(UUID id, String key, Object... args) { return api.tr(id, key, args); }

    // ── Kit ───────────────────────────────────────────────────────────────────

    /** Gives the configured kit ({@code kit.items}: "MATERIAL:amount") and, optionally, team-coloured armour. */
    protected final void giveKit(Player p) {
        p.getInventory().clear();
        var cfg = gamePlugin.getConfig();
        for (String s : cfg.getStringList("kit.items")) {
            String[] part = s.split(":");
            Material m = Material.matchMaterial(part[0].trim());
            if (m == null) continue;
            int n = 1;
            try { if (part.length > 1) n = Math.max(1, Integer.parseInt(part[1].trim())); } catch (NumberFormatException ignored) { }
            ItemStack it = new ItemStack(m, n);
            String name = m.name();
            if (name.endsWith("_HELMET")) p.getInventory().setHelmet(it);
            else if (name.endsWith("_CHESTPLATE")) p.getInventory().setChestplate(it);
            else if (name.endsWith("_LEGGINGS")) p.getInventory().setLeggings(it);
            else if (name.endsWith("_BOOTS")) p.getInventory().setBoots(it);
            else p.getInventory().addItem(it);
        }
        if (cfg.getBoolean("kit.team-armor", true)) {
            Color c = colorOf(teamColor(teamId(p.getUniqueId())));
            p.getInventory().setChestplate(dyed(Material.LEATHER_CHESTPLATE, c));
            p.getInventory().setHelmet(dyed(Material.LEATHER_HELMET, c));
        }
    }

    /** Puts the team-coloured helmet (or nothing, without team armour) back on a player. */
    protected final void giveTeamHelmet(Player p) {
        if (gamePlugin.getConfig().getBoolean("kit.team-armor", true))
            p.getInventory().setHelmet(dyed(Material.LEATHER_HELMET, colorOf(teamColor(teamId(p.getUniqueId())))));
        else p.getInventory().setHelmet(null);
    }

    private static ItemStack dyed(Material m, Color c) {
        ItemStack it = new ItemStack(m);
        LeatherArmorMeta meta = (LeatherArmorMeta) it.getItemMeta();
        meta.setColor(c);
        meta.setUnbreakable(true);
        it.setItemMeta(meta);
        return it;
    }

    public static Color colorOf(ChatColor c) {
        if (c == null) return Color.WHITE;
        return switch (c) {
            case RED, DARK_RED -> Color.RED;
            case GOLD -> Color.ORANGE;
            case YELLOW -> Color.YELLOW;
            case GREEN -> Color.LIME;
            case DARK_GREEN -> Color.GREEN;
            case AQUA -> Color.AQUA;
            case DARK_AQUA -> Color.TEAL;
            case BLUE, DARK_BLUE -> Color.BLUE;
            case LIGHT_PURPLE -> Color.FUCHSIA;
            case DARK_PURPLE -> Color.PURPLE;
            case GRAY -> Color.SILVER;
            case DARK_GRAY -> Color.GRAY;
            case BLACK -> Color.BLACK;
            default -> Color.WHITE;
        };
    }

    // ── Combat, respawn ───────────────────────────────────────────────────────

    protected final boolean isProtected(UUID id) {
        return protectedUntil.getOrDefault(id, 0L) > ticks;
    }

    protected final void protect(UUID id, int seconds) {
        protectedUntil.put(id, ticks + seconds * 20L);
    }

    /** The player who hit {@code victim} last within {@code windowSeconds}, or null. */
    protected final UUID recentAttacker(UUID victim, int windowSeconds) {
        UUID a = lastAttacker.get(victim);
        if (a == null) return null;
        return ticks - lastAttackTick.getOrDefault(victim, -100000L) <= windowSeconds * 20L ? a : null;
    }

    protected final void noteAttack(UUID attacker, UUID victim) {
        lastAttacker.put(victim, attacker);
        lastAttackTick.put(victim, ticks);
    }

    /** Puts a player out of the fight until the respawn delay is over. */
    protected final void down(Player p, UUID killer) {
        UUID id = p.getUniqueId();
        if (deadUntil.containsKey(id) || !isParticipant(id)) return;
        try { onPlayerDown(p, killer); } catch (Throwable t) { log.warning("onPlayerDown failed: " + t); }
        p.getInventory().clear();
        p.setHealth(20);
        p.setFireTicks(0);
        p.setFallDistance(0);
        p.getActivePotionEffects().forEach(e -> p.removePotionEffect(e.getType()));
        nl.kmc.core.Ghosts.apply(p);
        deadUntil.put(id, ticks + respawnSeconds() * 20L);
        // a game that does not bring you back this round (sudden death) says so instead of counting down 100000 s
        int back = respawnSeconds();
        p.sendTitle(api.tr(id, "arcade.down.title"),
                back >= 3600 ? api.tr(id, "arcade.down.sub-out") : api.tr(id, "arcade.down.sub", back), 0, 30, 10);
    }

    private void reviveDead() {
        if (deadUntil.isEmpty()) return;
        for (Iterator<Map.Entry<UUID, Long>> it = deadUntil.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            if (ticks < en.getValue() || gone.contains(en.getKey())) continue;      // who is away waits until he is back
            it.remove();
            Player p = Bukkit.getPlayer(en.getKey());
            if (p == null || !isParticipant(en.getKey())) continue;
            respawnNow(p);
        }
    }

    /** He went down by leaving: when he is back he first has to wait like everybody else. */
    protected final void downWhileAway(UUID id) { deadUntil.put(id, ticks + respawnSeconds() * 20L); }

    /** Forgets that somebody is down (a new round starts). */
    protected final void clearDown(UUID id) { deadUntil.remove(id); }

    /** Brings a player back (also used by games that respawn without the PvP flow). */
    protected final void respawnNow(Player p) {
        deadUntil.remove(p.getUniqueId());
        p.setGameMode(GameMode.ADVENTURE);
        GamePlayerUtil.safeTeleport(p, respawnLocation(p));
        p.setHealth(20);
        p.setFoodLevel(20);
        protect(p.getUniqueId(), protectionSeconds());
        if (combat() == Combat.TEAM_PVP) giveKit(p);
        try { onRespawn(p); } catch (Throwable t) { log.warning("onRespawn failed: " + t); }
    }

    // ── Event handlers (public so Bukkit finds them on the superclass) ────────

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void arcadeDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player victim) || !getState().isRunning() || !isParticipant(victim.getUniqueId())) return;
        if (nl.kmc.core.Ghosts.isOut(victim)) { e.setCancelled(true); return; }

        Player attacker = null;
        if (e instanceof EntityDamageByEntityEvent byEntity) {
            if (byEntity.getDamager() instanceof Player pl) attacker = pl;
            else if (byEntity.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player pl) attacker = pl;
            if (attacker != null && isParticipant(attacker.getUniqueId()) && live) {
                if (onPlayerHit(attacker, victim, byEntity)) return;
            }
        }
        if (combat() == Combat.NONE || !live) { e.setCancelled(true); return; }
        if (isProtected(victim.getUniqueId())) { e.setCancelled(true); return; }
        if (attacker != null) {
            if (attacker.equals(victim)) { e.setCancelled(true); return; }
            if (!isParticipant(attacker.getUniqueId())) { e.setCancelled(true); return; }
            if (!friendlyFire() && teamId(attacker.getUniqueId()).equals(teamId(victim.getUniqueId()))) {
                e.setCancelled(true);
                return;
            }
            if (isProtected(attacker.getUniqueId())) protectedUntil.remove(attacker.getUniqueId());
            noteAttack(attacker.getUniqueId(), victim.getUniqueId());
        }
        if (victim.getHealth() - e.getFinalDamage() <= 0) {
            e.setCancelled(true);
            UUID killer = attacker != null ? attacker.getUniqueId() : recentAttacker(victim.getUniqueId(), 8);
            down(victim, killer);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void arcadeFood(FoodLevelChangeEvent e) {
        if (e.getEntity() instanceof Player p && getState().isRunning() && isParticipant(p.getUniqueId())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void arcadeDrop(PlayerDropItemEvent e) {
        if (getState().isRunning() && isParticipant(e.getPlayer().getUniqueId())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void arcadeSwap(PlayerSwapHandItemsEvent e) {
        if (getState().isRunning() && isParticipant(e.getPlayer().getUniqueId())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void arcadeBreak(BlockBreakEvent e) {
        if (getState().isRunning() && isParticipant(e.getPlayer().getUniqueId())
                && !allowBlockChange(e.getPlayer(), e.getBlock())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void arcadePlace(BlockPlaceEvent e) {
        if (getState().isRunning() && isParticipant(e.getPlayer().getUniqueId())
                && !allowBlockChange(e.getPlayer(), e.getBlock())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void arcadeQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();
        if (!getState().isRunning() || !players.contains(id) || !gone.add(id)) return;
        if (live) {
            try { onPlayerLeft(id); } catch (Throwable t) { log.warning("onPlayerLeft failed: " + t); }
            if (keepsInventory()) bags.put(id, p.getInventory().getContents());
        }
        // he takes nothing of this game with him: he may only be back when it is over
        try {
            GamePlayerUtil.resetPlayer(p);
            nl.kmc.core.Ghosts.clear(p);
        } catch (Throwable t) { log.warning("resetting " + p.getName() + " failed: " + t); }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void arcadeJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();
        if (!getState().isRunning() || !gone.contains(id)) return;
        String run = runId;
        Bukkit.getScheduler().runTaskLater(gamePlugin, () -> {
            if (p.isOnline() && getState().isRunning() && run.equals(runId) && gone.contains(id)) bringBack(p);
        }, 5L);
    }

    @Override protected boolean handlesReturn(UUID id) { return players.contains(id); }

    /** Somebody who lost his connection is back: he takes his place again, or he watches when he is out. */
    private void bringBack(Player p) {
        UUID id = p.getUniqueId();
        gone.remove(id);
        addParticipant(id);
        GamePlayerUtil.resetPlayer(p);
        nl.kmc.core.Ghosts.clear(p);
        if (bossBar != null) bossBar.addPlayer(p);
        if (!live) {                                            // still the presentation: he waits with the others
            GamePlayerUtil.safeTeleport(p, startPlace(id));
            GamePlayerUtil.freezePlayer(p, 20 * 60 * 10);
            GamePlayerUtil.freezeJump(p, 20 * 60 * 10);
            p.sendMessage(tr(id, "game.rejoin-start"));
            return;
        }
        ItemStack[] bag = bags.remove(id);
        if (bag != null) p.getInventory().setContents(bag);
        boolean waits = deadUntil.getOrDefault(id, 0L) > ticks, plays = waits;
        if (!waits) {
            deadUntil.remove(id);
            try { plays = onPlayerReturn(p); }
            catch (Throwable t) { log.severe("onPlayerReturn failed: " + t); t.printStackTrace(); }
        }
        if (waits || !plays) {
            GamePlayerUtil.safeTeleport(p, respawnLocation(p));
            nl.kmc.core.Ghosts.finished(p);                     // no death screen: he only watches
        }
        p.sendMessage(tr(id, plays ? "game.rejoin-back" : "game.rejoin-ghost"));
        if (plays) for (Player v : present()) if (v != p) v.sendMessage(tr(v.getUniqueId(), "game.rejoin-other", p.getName()));
        log.info(p.getName() + " is back" + (plays ? "." : " and watches."));
    }

    // ── Base-class plumbing ───────────────────────────────────────────────────

    @Override protected final String getScoreboardTitle() { return titleColored(); }

    @Override
    protected final List<String> getScoreboardLines(Player viewer) {
        if (!getState().isRunning() || players.isEmpty()) return defaultScoreboardLines(viewer);
        // The game's own lines; the lobby-style "Jouw Team" / "Jouw Punten" footer is added for every game by the base class.
        return new ArrayList<>(sidebar(viewer));
    }

    @Override protected PlayerGameState capturePlayerState(Player player) { return null; }
    @Override protected void restorePlayerState(Player player, PlayerGameState snapshot) { }

    @Override
    protected final ArenaValidator getArenaValidator() {
        return new ArenaValidator() {
            @Override public String getGameName() { return registration.getDisplayName(); }
            @Override public ValidationResult validate() {
                ValidationResult r = new ValidationResult();
                for (String p : arenaProblems()) r.addError(registration.getDisplayName() + ": " + p);
                return r;
            }
        };
    }

    protected static String mmss(long seconds) {
        seconds = Math.max(0, seconds);
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }
}
