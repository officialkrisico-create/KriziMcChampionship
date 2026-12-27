package nl.kmc.kmccore.presentation;

import nl.kmc.kmccore.KMCCore;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * One kill feed and one killstreak counter for every game that reports its eliminations ({@code announceElimination}): a short line in
 * chat for everybody ("victim ← killer"), and an announcement in the action bar when somebody reaches a streak milestone (3, 5, 7, 10 ...).
 * Games that already have their own feed are listed in {@code killfeed.skip-games}. See {@code killfeed.*} in config.yml.
 */
public final class KillFeed {

    /** Kills in a row per player: a kill adds one for the killer and ends the streak of the victim. No Bukkit. */
    public static final class Streaks {
        private final Map<UUID, Integer> streak = new HashMap<>();

        /** Records a kill; returns the killer's streak now (a null killer just ends the victim's streak and returns 0). */
        public int onKill(UUID killer, UUID victim) {
            if (victim != null) streak.remove(victim);
            if (killer == null || killer.equals(victim)) return 0;
            return streak.merge(killer, 1, Integer::sum);
        }

        public int of(UUID player) { return streak.getOrDefault(player, 0); }

        public void clear() { streak.clear(); }
    }

    /** True when {@code streak} is one of the milestones (3, 5, 7, 10 by default; every 5 after the last one). */
    public static boolean isMilestone(int streak, List<Integer> milestones) {
        if (streak < 2) return false;
        if (milestones.contains(streak)) return true;
        int last = milestones.isEmpty() ? Integer.MAX_VALUE : milestones.get(milestones.size() - 1);
        return streak > last && (streak - last) % 5 == 0;
    }

    private final KMCCore plugin;
    private final Streaks streaks = new Streaks();
    private String gameOfStreaks;

    public KillFeed(KMCCore plugin) { this.plugin = plugin; }

    public Streaks streaks() { return streaks; }

    public void clear() { streaks.clear(); gameOfStreaks = null; }

    /** An elimination in game {@code gameId}; {@code killer} may be null (fell, lava ...). */
    public void onElimination(UUID victim, UUID killer, String gameId) {
        var cfg = plugin.getConfig();
        if (!cfg.getBoolean("killfeed.enabled", true) || victim == null) return;
        if (gameId != null && !gameId.equals(gameOfStreaks)) { streaks.clear(); gameOfStreaks = gameId; }   // streaks do not carry over to the next game
        int streak = streaks.onKill(killer, victim);
        // the host calls out the first kill of every game (also in games with their own feed)
        if (killer != null && !killer.equals(victim)) {
            Player first = Bukkit.getPlayer(killer);
            if (first != null && plugin.getHost() != null) plugin.getHost().onFirstBlood(first, gameId);
        }
        if (gameId != null && cfg.getStringList("killfeed.skip-games").contains(gameId)) return;

        Player v = Bukkit.getPlayer(victim), k = killer == null ? null : Bukkit.getPlayer(killer);
        String vName = v != null ? v.getName() : String.valueOf(victim), kName = k != null ? k.getName() : null;
        var lang = plugin.getLanguageManager();
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            viewer.sendMessage(kName == null ? lang.tr(viewer, "killfeed.env", vName)
                    : lang.tr(viewer, "killfeed.line", vName, kName) + (streak >= 3 ? lang.tr(viewer, "killfeed.streak-tag", streak) : ""));
        }
        if (k != null) k.playSound(k.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.0f + Math.min(streak, 10) * 0.08f);

        List<Integer> milestones = cfg.getIntegerList("killfeed.streak-milestones");
        if (milestones.isEmpty()) milestones = List.of(3, 5, 7, 10);
        if (k != null && isMilestone(streak, milestones)) {
            for (Player viewer : Bukkit.getOnlinePlayers())
                viewer.sendActionBar(net.kyori.adventure.text.Component.text(lang.tr(viewer, "killfeed.streak", kName, streak)));
            k.playSound(k.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, 1.3f);
        }
    }
}
