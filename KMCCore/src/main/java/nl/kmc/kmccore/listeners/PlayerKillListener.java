package nl.kmc.kmccore.listeners;

import nl.kmc.kmccore.KMCCore;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.PlayerDeathEvent;

/**
 * Listens for player deaths to award kill points to the killer.
 */
public class PlayerKillListener implements Listener {

    private final KMCCore plugin;

    public PlayerKillListener(KMCCore plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDeath(PlayerDeathEvent event) {
        // Only count kills during an active tournament game
        if (!plugin.getTournamentManager().isActive()) return;
        if (!plugin.getGameManager().isGameActive())   return;

        Player killer = event.getEntity().getKiller();
        if (killer == null) return;
        if (killer.equals(event.getEntity())) return; // self-kill

        // Per-game handlers (e.g. SkyWars, Spleef) credit
        // kills themselves (api.games()): those are not counted here a second time.
        var active = plugin.getGameManager().getActiveGame();
        if (active != null) {
            switch (active.getId()) {
                case "skywars":
                case "spleef_teams":
                case "spleef":
                case "quake_craft":
                case "quakecraft":
                case "tnt_tag":
                case "tnttag":
                    return;  // per-game listener handles this
                default:
                    // Fall through to global award
            }
        }

        plugin.getPointsManager().recordKill(killer.getUniqueId(), event.getEntity().getUniqueId(), active != null ? active.getId() : null);
    }
}
