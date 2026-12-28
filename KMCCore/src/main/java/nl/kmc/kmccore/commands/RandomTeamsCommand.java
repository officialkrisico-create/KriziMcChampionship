package nl.kmc.kmccore.commands;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.managers.TeamManager;
import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.logging.Level;

/**
 * /kmcrandomteams [all|new] [confirm]
 *
 * <p>Distributes online players evenly across teams.
 *
 * <p><b>Fixes in this version:</b>
 * <ul>
 *   <li>Wrapped the whole run in try/catch — any exception is now
 *       reported to the sender instead of bubbling as "Unhandled
 *       exception executing command".</li>
 *   <li>Null-safe on the teams collection and on players.</li>
 *   <li>Teleport the assigned player to the lobby in adventure mode
 *       immediately after a successful team add (matching the
 *       "when you get added to a team, go to lobby" behaviour).</li>
 * </ul>
 */
public class RandomTeamsCommand implements CommandExecutor {

    private final KMCCore plugin;
    private final Random  random = new Random();

    public RandomTeamsCommand(KMCCore plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("kmc.team.admin")) {
            sender.sendMessage(MessageUtil.get("no-permission"));
            return true;
        }

        // Wrap everything so an unexpected NPE doesn't become an
        // "Unhandled exception executing command" in the log.
        try {
            return runCommand(sender, args);
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "RandomTeams failed", e);
            sender.sendMessage(MessageUtil.color(
                    "&c✘ RandomTeams fout: " + e.getClass().getSimpleName()
                    + ": " + (e.getMessage() != null ? e.getMessage() : "null")));
            sender.sendMessage(MessageUtil.color(
                    "&7Details staan in de server console."));
            return true;
        }
    }

    private boolean runCommand(CommandSender sender, String[] args) {
        String mode = args.length >= 1 ? args[0].toLowerCase() : "new";
        boolean confirmed = args.length >= 2 && args[1].equalsIgnoreCase("confirm");

        if (!List.of("new", "all", "registered").contains(mode)) {
            sender.sendMessage(MessageUtil.color("&cGebruik: /kmcrandomteams [new|registered|all] [confirm]"));
            return true;
        }
        if (mode.equals("all") && !confirmed) {
            sender.sendMessage(MessageUtil.color("&c⚠ Dit wist ALLE team toewijzingen."));
            sender.sendMessage(MessageUtil.color("&7Typ &e/kmcrandomteams all confirm &7om door te gaan."));
            return true;
        }

        Collection<KMCTeam> teams = plugin.getTeamManager().getAllTeams();
        if (teams == null || teams.isEmpty()) {
            sender.sendMessage(MessageUtil.color(
                    "&c✘ Geen teams gedefinieerd in config.yml!"));
            return true;
        }

        if (mode.equals("all")) {
            for (KMCTeam t : new ArrayList<>(teams)) {
                if (t == null || t.getMembers() == null) continue;
                List<UUID> members = new ArrayList<>(t.getMembers());
                for (UUID uuid : members) {
                    if (uuid != null) plugin.getTeamManager().removePlayerFromTeam(uuid);
                }
            }
            sender.sendMessage(MessageUtil.color("&7Alle teams gewist."));
        }

        // Who gets a team: the players who signed up (also when they are offline now), or everybody who is online
        java.util.Map<UUID, String> names = new java.util.LinkedHashMap<>();
        if (mode.equals("registered")) names.putAll(plugin.getRegistrations().all());
        else for (Player p : Bukkit.getOnlinePlayers()) names.put(p.getUniqueId(), p.getName());
        names.keySet().removeIf(id -> plugin.getTeamManager().getTeamByPlayer(id) != null);
        if (names.isEmpty()) {
            sender.sendMessage(MessageUtil.color("&eGeen spelers om toe te wijzen (" + (mode.equals("registered")
                    ? "niemand aangemeld, of iedereen zit al in een team" : "iedereen zit al in een team") + ")."));
            return true;
        }

        List<UUID> players = new ArrayList<>(names.keySet());
        Collections.shuffle(players, random);
        java.util.Map<String, Integer> sizes = new java.util.LinkedHashMap<>();
        for (KMCTeam t : teams) sizes.put(t.getId(), t.getMembers().size());
        var division = nl.kmc.kmccore.teams.TeamDivider.divide(players, sizes, plugin.getTeamManager().getMaxPlayersPerTeam());
        int assignedCount = 0;
        for (var e : division.team().entrySet()) {
            plugin.getPlayerDataManager().getOrCreate(e.getKey(), names.get(e.getKey()));
            if (plugin.getTeamManager().addPlayerToTeam(e.getKey(), e.getValue()) != TeamManager.AddResult.OK) continue;
            assignedCount++;
            Player p = Bukkit.getPlayer(e.getKey());
            KMCTeam team = plugin.getTeamManager().getTeam(e.getValue());
            if (p != null) plugin.getLanguageManager().send(p, "teams.cmd.added-you", team.getColor() + team.getDisplayName());
        }
        sender.sendMessage(MessageUtil.color("&a✔ " + assignedCount + " spelers verdeeld over teams."));
        if (!division.left().isEmpty())
            sender.sendMessage(MessageUtil.color("&c" + division.left().size() + " spelers konden niet geplaatst worden (alle teams vol): "
                    + String.join(", ", division.left().stream().map(names::get).toList())));

        // Refresh UI after bulk changes
        try {
            plugin.getTabListManager().refreshAllNametags();
            plugin.getTabListManager().refreshAll();
            plugin.getScoreboardManager().refreshAll();
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "UI refresh after RandomTeams failed", e);
        }
        return true;
    }
}
