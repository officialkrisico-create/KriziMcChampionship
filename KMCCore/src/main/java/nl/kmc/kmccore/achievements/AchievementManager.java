package nl.kmc.kmccore.achievements;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.lang.Texts;
import nl.kmc.kmccore.models.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.sql.*;
import java.util.*;
import java.util.logging.Level;

/**
 * Tracks which achievements each player has earned, evaluates conditions
 * when game events happen, and persists unlocks to the database.
 *
 * <p>Hooks into the game lifecycle:
 * <ul>
 *   <li>{@link #onKill(UUID, int)} — called when a player gets a kill</li>
 *   <li>{@link #onGameEnd(UUID, String, boolean)} — when any game ends for them, {@link #onGameWin(UUID, String)} when they won it</li>
 *   <li>{@link #onAction(UUID, String, String, int)} — everything that pays points in a game</li>
 *   <li>{@link #onTournamentEnd(UUID, int, boolean)} — when a tournament finishes</li>
 *   <li>{@link #onTeamChat(UUID)}, {@link #onReadyCommand(UUID)}, etc. — misc counters</li>
 * </ul>
 *
 * <p>Cumulative counters (regular, veteran, kills) are stored as columns
 * on the achievement_progress table, NOT on PlayerData (keeps the model
 * clean).
 */
public class AchievementManager implements org.bukkit.event.Listener {

    private final KMCCore plugin;

    /** The advancement tab ("KMC Achievements" in the L screen); may be null when it could not be set up. */
    private nl.kmc.stats.achievement.AdvancementToasts toasts;

    /** Registers every V1 achievement in the advancement screen and shows unlocks as advancement toasts. */
    public void enableAdvancements() {
        toasts = new nl.kmc.stats.achievement.AdvancementToasts();
        List<nl.kmc.stats.achievement.AdvancementToasts.Entry> entries = new ArrayList<>();
        for (Achievement a : AchievementRegistry.getAll()) {
            String frame = switch (a.getRarity()) { case COMMON -> "task"; case RARE -> "goal"; default -> "challenge"; };
            String color = switch (a.getRarity()) { case COMMON -> "gray"; case RARE -> "aqua"; default -> "gold"; };
            entries.add(new nl.kmc.stats.achievement.AdvancementToasts.Entry(a.getId(), a.getName(), a.getDescription(),
                    frame, color, a.getIcon(), false, GameAchievements.isGame(a) ? "GAMES" : "TOERNOOI", a.getRarity().name()));
        }
        toasts.registerEntries(entries);
        nl.kmc.stats.achievement.AdvancementToasts.silenceVanilla();
    }

    /** Makes the tab visible for a joining player and marks what he already earned. */
    public void syncAdvancements(Player p) {
        if (toasts != null && p != null) toasts.syncPlayer(p, getUnlocked(p.getUniqueId()));
    }

    /** Per-player set of unlocked achievement IDs. */
    private final Map<UUID, Set<String>>  unlocked = new HashMap<>();

    /** Per-player progress counters for incremental achievements. */
    private final Map<UUID, Map<String, Integer>> progress = new HashMap<>();

    /** Per-player win streak tracker (for hat_trick). */
    private final Map<UUID, Integer> currentWinStreak = new HashMap<>();

    /** Tournament-scoped counters (reset on tournament start). */
    private final Map<UUID, Integer> tournamentPoints = new HashMap<>();

    public AchievementManager(KMCCore plugin) {
        this.plugin = plugin;
        loadAll();
    }

    // ----------------------------------------------------------------
    // Persistence
    // ----------------------------------------------------------------

    private void loadAll() {
        plugin.getDatabaseManager().read("the achievements", c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT uuid, achievement_id FROM player_achievements")) {
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        UUID uuid = UUID.fromString(rs.getString("uuid"));
                        String aid = rs.getString("achievement_id");
                        unlocked.computeIfAbsent(uuid, k -> new HashSet<>()).add(aid);
                    }
                }
            }

            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT uuid, achievement_id, progress FROM achievement_progress")) {
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        UUID uuid = UUID.fromString(rs.getString("uuid"));
                        String aid = rs.getString("achievement_id");
                        int prog = rs.getInt("progress");
                        progress.computeIfAbsent(uuid, k -> new HashMap<>()).put(aid, prog);
                    }
                }
            }
            return null;
        }, null);
        plugin.getLogger().info("Loaded achievements for " + unlocked.size() + " player(s).");
    }

    private void persistUnlock(UUID uuid, String aid, long ts) {
        plugin.getDatabaseManager().write("achievement " + aid, c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT OR IGNORE INTO player_achievements (uuid, achievement_id, unlocked_at) VALUES (?, ?, ?)")) {
                ps.setString(1, uuid.toString());
                ps.setString(2, aid);
                ps.setLong(3, ts);
                ps.executeUpdate();
            }
        });
    }

    private void persistProgress(UUID uuid, String aid, int newValue) {
        plugin.getDatabaseManager().write("achievement progress " + aid, c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT OR REPLACE INTO achievement_progress (uuid, achievement_id, progress) VALUES (?, ?, ?)")) {
                ps.setString(1, uuid.toString());
                ps.setString(2, aid);
                ps.setInt(3, newValue);
                ps.executeUpdate();
            }
        });
    }

    // ----------------------------------------------------------------
    // Public state queries
    // ----------------------------------------------------------------

    public boolean hasUnlocked(UUID uuid, String aid) {
        Set<String> set = unlocked.get(uuid);
        return set != null && set.contains(aid);
    }

    public Set<String> getUnlocked(UUID uuid) {
        return unlocked.getOrDefault(uuid, Collections.emptySet());
    }

    public int getProgress(UUID uuid, String aid) {
        return progress.getOrDefault(uuid, Collections.emptyMap()).getOrDefault(aid, 0);
    }

    public int unlockedCount(UUID uuid) {
        return getUnlocked(uuid).size();
    }

    // ----------------------------------------------------------------
    // Unlock mechanism
    // ----------------------------------------------------------------

    /**
     * Forcibly unlock an achievement for a player (no-op if already unlocked).
     * Persists, broadcasts (per rarity), and plays the unlock sound.
     */
    public void unlock(UUID uuid, String aid) {
        if (nl.kmc.core.DryRun.active()) return;   // dry-run: nothing is earned
        Achievement a = AchievementRegistry.get(aid);
        if (a == null) return;
        if (hasUnlocked(uuid, aid)) return;

        unlocked.computeIfAbsent(uuid, k -> new HashSet<>()).add(aid);
        persistUnlock(uuid, aid, System.currentTimeMillis());

        Player p = Bukkit.getPlayer(uuid);
        notifyUnlock(p, a);
    }

    /** Increment progress on a counter achievement; auto-unlocks when threshold hit. */
    public void incrementProgress(UUID uuid, String aid) {
        incrementProgress(uuid, aid, 1);
    }

    public void incrementProgress(UUID uuid, String aid, int delta) {
        Achievement a = AchievementRegistry.get(aid);
        if (a == null || !a.isProgressBased() || nl.kmc.core.DryRun.active()) return;
        if (hasUnlocked(uuid, aid)) return;

        int current = getProgress(uuid, aid) + delta;
        progress.computeIfAbsent(uuid, k -> new HashMap<>()).put(aid, current);
        persistProgress(uuid, aid, current);

        if (current >= a.getProgressThreshold()) {
            unlock(uuid, aid);
        }
    }

    private void notifyUnlock(Player p, Achievement a) {
        // While the result is secret nobody hears how many points somebody has; he sees it himself.
        boolean tells = a.getId().equals("high_scorer") && plugin.getTournamentManager().resultsSecret();
        if (a.getRarity().broadcastOnUnlock() && !tells) {
            // Public broadcast — rare/legendary
            String prefix = a.getRarity() == Achievement.Rarity.LEGENDARY
                    ? ChatColor.GOLD + "" + ChatColor.BOLD + "★ LEGENDARY"
                    : ChatColor.AQUA + "" + ChatColor.BOLD + "✦ RARE";
            String name = (p != null ? p.getName() : "?");
            Texts.broadcast(Texts.both(() -> List.of(Texts.t("§e§lACHIEVEMENT! §7{0} heeft {1}§7 behaald — §f{2} {3}", name,
                    a.getRarity().getChatColor() + a.getName(), Texts.known(a.getDescription()), prefix))));

            // Big satisfying sound for everyone
            for (Player listener : Bukkit.getOnlinePlayers()) {
                listener.playSound(listener.getLocation(),
                        a.getRarity() == Achievement.Rarity.LEGENDARY
                                ? Sound.UI_TOAST_CHALLENGE_COMPLETE
                                : Sound.ENTITY_PLAYER_LEVELUP,
                        0.6f, 1.2f);
            }
        }

        // The earner sees it as an advancement toast; a title is the fallback (and extra for legendaries).
        boolean toast = p != null && toasts != null && toasts.showEntry(p, a.getId());
        if (p != null && (!toast || a.getRarity() == Achievement.Rarity.LEGENDARY)) {
            p.sendTitle(
                    a.getRarity().getChatColor() + "" + ChatColor.BOLD + "🏆 " + a.getName(),
                    ChatColor.GRAY + Texts.both(() -> Texts.known(a.getDescription())).of(p),
                    10, 80, 30);
            p.playSound(p.getLocation(),
                    a.getRarity() == Achievement.Rarity.LEGENDARY
                            ? Sound.UI_TOAST_CHALLENGE_COMPLETE
                            : Sound.ENTITY_PLAYER_LEVELUP,
                    1.0f, 1.5f);
        }

        plugin.getLogger().info("Achievement unlocked: " + a.getId()
                + " by " + (p != null ? p.getName() : "unknown"));
    }

    // ----------------------------------------------------------------
    // Event hooks (called by listeners / minigames)
    // ----------------------------------------------------------------

    /** Kills in the game of now, and who was knocked out in it. */
    private final Map<UUID, Integer> killsNow = new HashMap<>();
    private final Set<UUID> outNow = new HashSet<>();

    /** Games in which being knocked out does not end it, so winning without it means something. */
    private static final Set<String> FIGHTS = Set.of("team_skywars", "quake_craft", "knockout_kings");
    /** The action of each race that means: reached the end. */
    private static final Set<String> FINISHES = Set.of("skybound_sprint.finish", "adventure_escape.finish", "formula_mc.finish", "tgttos.across");

    @org.bukkit.event.EventHandler
    public void gameStarts(nl.kmc.core.event.GameStartEvent e) { killsNow.clear(); outNow.clear(); }

    /** Also after a game that was started on its own; a moment later, because the result is told around the same time. */
    @org.bukkit.event.EventHandler
    public void gameEnds(nl.kmc.core.event.GameEndEvent e) { Bukkit.getScheduler().runTaskLater(plugin, () -> { killsNow.clear(); outNow.clear(); }, 20L); }

    @org.bukkit.event.EventHandler
    public void tournamentStarts(nl.kmc.core.event.TournamentStartEvent e) { onTournamentStart(); }

    @org.bukkit.event.EventHandler(ignoreCancelled = true)
    public void kill(nl.kmc.core.event.KMCKillEvent e) {
        outNow.add(e.getVictim().getUuid());
        UUID k = e.getKiller().getUuid();
        onKill(k, killsNow.merge(k, 1, Integer::sum));
    }

    @org.bukkit.event.EventHandler
    public void out(nl.kmc.core.event.PlayerEliminatedEvent e) { outNow.add(e.getPlayer().getUniqueId()); }

    @org.bukkit.event.EventHandler(priority = org.bukkit.event.EventPriority.MONITOR, ignoreCancelled = true)
    public void points(nl.kmc.core.event.PointsAwardedEvent e) {
        if (e.getAward().getPlayerUuid() != null) onPointsGained(e.getAward().getPlayerUuid(), e.getAward().getAmount());
    }

    /** Somebody did something that pays points in a game. */
    public void onAction(UUID uuid, String gameId, String key, int times) {
        if (FINISHES.contains(gameId + "." + key)) unlock(uuid, "first_finish");
        String mine = GameAchievements.forAction(gameId, key);
        if (mine != null) incrementProgress(uuid, mine, times);
    }

    /** A lap on the clock. */
    public void onLap(UUID uuid, String gameId, long millis) {
        if ("adventure_escape".equals(gameId) && millis > 0 && millis < 60_000L) unlock(uuid, "speedrunner");
    }

    /** Called on every kill the player makes. */
    private void onKill(UUID uuid, int killsThisGame) {
        unlock(uuid, "first_blood");
        if (killsThisGame >= 3) unlock(uuid, "knockout");
        if (killsThisGame >= 5) unlock(uuid, "pentakill");
    }

    /**
     * Called when a player wins (finishes 1st in) a single game.
     * @param gameId      game ID
     */
    private void onGameWin(UUID uuid, String gameId) {
        unlock(uuid, "first_win");
        unlock(uuid, GameAchievements.winId(gameId));

        // Win streak tracker
        int streak = currentWinStreak.getOrDefault(uuid, 0) + 1;
        currentWinStreak.put(uuid, streak);
        if (streak >= 3) unlock(uuid, "hat_trick");

        // Untouchable — not knocked out in this game
        if (FIGHTS.contains(gameId) && !outNow.contains(uuid)) unlock(uuid, "untouchable");

        // Decathlete progress — track distinct game wins
        PlayerData pd = plugin.getPlayerDataManager().get(uuid);
        if (pd != null) {
            int distinctGames = pd.getWinsPerGame() != null ? pd.getWinsPerGame().size() : 0;
            if (distinctGames >= 12) unlock(uuid, "decathlete");
        }
    }

    /** Called when a game ends, for everybody who played; the numbers of {@link PlayerData} are up to date. */
    public void onGameEnd(UUID uuid, String gameId, boolean won) {
        if (won) onGameWin(uuid, gameId); else currentWinStreak.put(uuid, 0); // streak broken
        incrementProgress(uuid, "participant");
        incrementProgress(uuid, "regular");
        incrementProgress(uuid, "veteran");

        // Legend check
        PlayerData pd = plugin.getPlayerDataManager().get(uuid);
        if (pd != null && pd.getGamesPlayed() >= 500 && pd.getWins() >= 50) {
            unlock(uuid, "legend");
        }
    }

    /**
     * Called when the tournament ends.
     * @param finalRank  player's rank in the tournament (1 = MVP)
     * @param teamWon    true if their team finished #1
     */
    public void onTournamentEnd(UUID uuid, int finalRank, boolean teamWon) {
        if (finalRank == 1) unlock(uuid, "tournament_mvp");
        if (teamWon)        unlock(uuid, "team_champion");

        // Reset tournament-scoped state
        currentWinStreak.remove(uuid);
        tournamentPoints.remove(uuid);
    }

    public void onTournamentStart() {
        currentWinStreak.clear();
        tournamentPoints.clear();
    }

    /** Called whenever a player gains points — tracks tournament total. */
    private void onPointsGained(UUID uuid, int amount) {
        int total = tournamentPoints.getOrDefault(uuid, 0) + amount;
        tournamentPoints.put(uuid, total);
        if (total >= 100)  unlock(uuid, "century");
        if (total >= 2500) unlock(uuid, "high_scorer");
    }

    /** Hooks for misc unlocks. */
    public void onTeamJoin(UUID uuid)   { unlock(uuid, "team_player"); }
    public void onVote(UUID uuid)       { unlock(uuid, "voter"); }
    public void onPrefsEdit(UUID uuid)  { unlock(uuid, "stylist"); }
    public void onReadyCommand(UUID uuid)   { incrementProgress(uuid, "ready"); }
    public void onTeamChat(UUID uuid)       { incrementProgress(uuid, "social"); }
}
