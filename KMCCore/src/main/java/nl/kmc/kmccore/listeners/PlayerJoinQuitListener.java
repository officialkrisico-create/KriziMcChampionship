package nl.kmc.kmccore.listeners;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.models.PlayerData;
import org.bukkit.GameMode;
import org.bukkit.event.*;
import org.bukkit.event.player.*;

/**
 * Handles join and quit events.
 *
 * <p>FIX (tablist 2-player glitch): previously we called
 * {@code refreshAll()} once 5 ticks after join. With few players
 * online the refresh sometimes fires before Paper has finished
 * sending the join packet, so the new player's prefix briefly
 * flashes correct then resets.
 *
 * <p>The fix is to schedule THREE refreshes at 5, 20, and 40 ticks
 * after join — belt-and-braces approach that always wins the race
 * against Paper's packet flush.
 */
public class PlayerJoinQuitListener implements Listener {

    private final KMCCore plugin;

    public PlayerJoinQuitListener(KMCCore plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onJoin(PlayerJoinEvent event) {
        var player = event.getPlayer();

        PlayerData pd = plugin.getPlayerDataManager()
                .getOrCreate(player.getUniqueId(), player.getName());

        plugin.getScoreboardManager().onPlayerJoin(player);
        plugin.getAutomationManager().addPlayerToBossBar(player);
        try { plugin.getMusicManager().onJoin(player); } catch (Throwable ignored) { }       // the resource pack with the music
        String interrupted = plugin.getAutomationManager().recoverableGameId();
        if (interrupted != null && player.hasPermission("kmc.admin")) {
            player.sendMessage("§6[KMC] §eDe server is gestopt tijdens §f" + interrupted + "§e. Herstellen: §f/kmcauto recover §7(punten van die game terugdraaien en opnieuw spelen) §eof §f/kmcauto discard §7(vergeten, punten blijven).");
        }
        plugin.getTabListManager().updateTabList(player);
        // friends who have this player on their list are told that he/she is online
        if (plugin.getStatsHub() != null) {
            for (java.util.UUID w : plugin.getStatsHub().friends.watchers(player.getUniqueId())) {
                var watcher = plugin.getServer().getPlayer(w);
                if (watcher != null) watcher.sendMessage(plugin.getLanguageManager().tr(watcher, "sx.friend-online", player.getName()));
            }
        }

        // MULTIPLE delayed refreshes to beat Paper's packet timing
        // with low player counts — ensures all prefixes propagate
        schedule(5L);
        schedule(20L);
        schedule(40L);

        // Pre-load V2 achievement progress asynchronously
        if (plugin.getAchievementServiceV2() != null)
            plugin.getAchievementServiceV2().loadPlayer(player.getUniqueId());
        // V1: show the advancement tab and what this player has earned
        if (plugin.getAchievementManager() != null)
            plugin.getServer().getScheduler().runTaskLater(plugin,
                    () -> plugin.getAchievementManager().syncAdvancements(player), 40L);

        // An old tournament book does not belong in a running tournament.
        if (plugin.getTournamentManager().isActive()) nl.kmc.kmccore.scoring.StatsBook.removeFrom(player);

        // First join: ask for a language (the game messages follow it). Never during a running game.
        if (plugin.getConfig().getBoolean("language.ask-on-first-join", true)
                && !plugin.getLanguageManager().hasChosen(player.getUniqueId())) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline() || plugin.getLanguageManager().hasChosen(player.getUniqueId())) return;
                if (plugin.getGameManager().isGameActive() || nl.kmc.core.RunningGames.anyRunning()) return;
                player.sendMessage(plugin.getLanguageManager().tr("nl", "platform.first-join")
                        + "\n" + plugin.getLanguageManager().tr("en", "platform.first-join"));
                new nl.kmc.kmccore.gui.LanguageGui(plugin, player).open(player);
            }, 60L);
        }

        // Lobby teleport in adventure mode
        if (plugin.getArenaManager().getLobby() != null
                && !plugin.getGameManager().isGameActive()) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline() || nl.kmc.core.RunningGames.isParticipant(player.getUniqueId())) return;     // back in a game that was started by hand
                player.teleport(plugin.getArenaManager().getLobby());
                player.setGameMode(GameMode.ADVENTURE);
            }, 10L);
        }
    }

    /** Schedules a full nametag/tablist refresh after {@code ticks}. */
    private void schedule(long ticks) {
        plugin.getServer().getScheduler().runTaskLater(plugin,
                () -> plugin.getTabListManager().refreshAll(), ticks);
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onQuit(PlayerQuitEvent event) {
        var player = event.getPlayer();
        try { plugin.getCinematicManager().onPlayerQuit(player.getUniqueId()); } catch (Throwable ignored) { }    // else he is still "in the film" when he is back
        plugin.getPlayerDataManager().unload(player.getUniqueId());
        plugin.getScoreboardManager().onPlayerQuit(player);
        if (plugin.getAchievementServiceV2() != null)
            plugin.getAchievementServiceV2().unloadPlayer(player.getUniqueId());
    }
}
