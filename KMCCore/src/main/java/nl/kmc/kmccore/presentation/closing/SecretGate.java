package nl.kmc.kmccore.presentation.closing;

import nl.kmc.kmccore.KMCCore;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

import java.util.Locale;
import java.util.Set;

/** While the result is secret, no command and no menu tells the points or the places either. */
public final class SecretGate implements Listener {

    /** Commands (by their real name) that show points or places of this tournament. */
    private static final Set<String> TELLS = Set.of("kmclb", "kmcstandings", "kmcstats", "kmcprofile", "teamprofile", "kmcteam", "kmcmvp", "kmcmomentum",
            "kmcheatmap", "kmcgoal", "kmccompare", "kmcfriend");

    private final KMCCore plugin;

    public SecretGate(KMCCore plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        String label = e.getMessage().trim().split(" +")[0].toLowerCase(Locale.ROOT);
        if (label.length() < 2) return;
        var cmd = Bukkit.getPluginCommand(label.substring(1));
        if (cmd != null && cmd.getPlugin() == plugin && TELLS.contains(cmd.getName()) && denied(plugin, e.getPlayer())) e.setCancelled(true);
    }

    /** Tells the player that it is secret. @return false when it is not */
    public static boolean denied(KMCCore plugin, Player p) {
        if (!plugin.getTournamentManager().resultsSecret()) return false;
        p.sendMessage(plugin.getLanguageManager().tr(p, "scoreboard.secret-command"));
        return true;
    }
}
