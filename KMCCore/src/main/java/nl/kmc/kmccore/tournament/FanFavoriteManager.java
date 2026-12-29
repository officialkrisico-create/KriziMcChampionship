package nl.kmc.kmccore.tournament;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.gui.FanFavoriteVoteGui;
import nl.kmc.kmccore.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Post-tournament "Fan Favorite" vote: players pick who they most enjoyed
 * watching/playing with this event. The winner is announced and unlocks the
 * {@code fan_favorite} achievement — a Hall-of-Fame-style honour that sits
 * next to the stat-based records, decided by the crowd instead of the numbers.
 */
public final class FanFavoriteManager {

    private final KMCCore plugin;

    private boolean active;
    private final Map<UUID, UUID> votes = new HashMap<>(); // voter -> candidate
    private BukkitTask closeTask;

    public FanFavoriteManager(KMCCore plugin) {
        this.plugin = plugin;
    }

    public boolean isActive() { return active; }

    /** Opens the vote for every online player; tallies automatically after {@code seconds}. */
    public void startVote(int seconds) {
        if (active) return;
        if (Bukkit.getOnlinePlayers().isEmpty()) return;

        active = true;
        votes.clear();

        everyone("fanfavorite.start", seconds);
        for (Player p : Bukkit.getOnlinePlayers()) {
            nl.kmc.kmccore.lang.Texts.as(p, () -> new FanFavoriteVoteGui(plugin, this, p).open(p));
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1f, 1.2f);
        }

        closeTask = Bukkit.getScheduler().runTaskLater(plugin, this::endVote, seconds * 20L);
    }

    /** Casts (or changes) one player's vote. Ignored once voting has closed. */
    public void castVote(Player voter, UUID candidate) {
        if (!active) return;
        if (voter.getUniqueId().equals(candidate)) {
            plugin.getLanguageManager().send(voter, "fanfavorite.self");
            return;
        }
        var mine   = plugin.getTeamManager().getTeamByPlayer(voter.getUniqueId());
        var theirs = plugin.getTeamManager().getTeamByPlayer(candidate);
        if (mine != null && theirs != null && mine.getId().equals(theirs.getId())) {
            plugin.getLanguageManager().send(voter, "fanfavorite.own-team");
            return;
        }
        votes.put(voter.getUniqueId(), candidate);
        plugin.getLanguageManager().send(voter, "fanfavorite.voted");
    }

    private void endVote() {
        active = false;
        closeTask = null;

        if (votes.isEmpty()) {
            everyone("fanfavorite.none");
            return;
        }

        Map<UUID, Integer> tally = new HashMap<>();
        for (UUID candidate : votes.values()) tally.merge(candidate, 1, Integer::sum);

        UUID winner = tally.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);
        if (winner == null) return;

        int count = tally.get(winner);
        String name = nameOf(winner);

        Bukkit.broadcastMessage(MessageUtil.color("&8&m                                        "));
        Bukkit.broadcastMessage(MessageUtil.color("        &6&l🌟 FAN FAVORITE 🌟"));
        everyone("fanfavorite.winner", name, count);
        Bukkit.broadcastMessage(MessageUtil.color("&8&m                                        "));

        Player winnerOnline = Bukkit.getPlayer(winner);
        if (winnerOnline != null) {
            winnerOnline.sendTitle(MessageUtil.color("&6&l🌟 FAN FAVORITE"),
                    plugin.getLanguageManager().tr(winnerOnline, "fanfavorite.chosen"), 10, 70, 15);
        }
        for (Player p : Bukkit.getOnlinePlayers())
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);

        if (plugin.getAchievementManager() != null) {
            plugin.getAchievementManager().unlock(winner, "fan_favorite");
        }
    }

    private void everyone(String key, Object... args) {
        plugin.getLanguageManager().send(Bukkit.getConsoleSender(), key, args);
        for (Player p : Bukkit.getOnlinePlayers()) plugin.getLanguageManager().send(p, key, args);
    }

    private String nameOf(UUID uuid) {
        return nl.kmc.kmccore.util.PlayerNames.orShort(uuid);
    }
}
