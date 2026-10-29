package nl.kmc.tnttag.commands;

import nl.kmc.tnttag.TNTTagPlugin;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.World;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.stream.Collectors;

/**
 * /tnttag command — admin setup + game control.
 *
 * <p>Setup workflow:
 * <pre>
 *   /tnttag setworld &lt;world&gt;
 *   /tnttag addspawn               (× number of player slots)
 *   /tnttag setvoidy &lt;y&gt;
 *   /tnttag status                 (verify)
 *   /tnttag start
 * </pre>
 */
public class TagCommand implements CommandExecutor, TabCompleter {

    private final TNTTagPlugin plugin;

    public TagCommand(TNTTagPlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 0) { usage(sender); return true; }
        if (!sender.hasPermission("tnttag.admin")) {
            sender.sendMessage(ChatColor.RED + "Geen toestemming.");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "start" -> {
                if (plugin.getTntManagerV2() != null) {
                    boolean ok = plugin.getTntManagerV2().start();
                    if (!ok) plugin.getTntManagerV2().reportArenaIssues(sender);
                    else sender.sendMessage(ChatColor.GREEN + "TNT Tag gestart!");
                } else {
                    sender.sendMessage(ChatColor.RED + "V2 manager niet beschikbaar.");
                }
            }
            case "stop" -> {
                if (plugin.getTntManagerV2() != null) { plugin.getTntManagerV2().abortSeries(); plugin.getTntManagerV2().end(); }
                sender.sendMessage(ChatColor.RED + "Game gestopt.");
            }
            case "setworld" -> {
                if (args.length < 2) { sender.sendMessage(ChatColor.RED + "Gebruik: /tnttag setworld <world>"); return true; }
                World w = Bukkit.getWorld(args[1]);
                if (w == null) { sender.sendMessage(ChatColor.RED + "World '" + args[1] + "' niet gevonden."); return true; }
                plugin.getArenaManager().setWorld(w);
                sender.sendMessage(ChatColor.GREEN + "World ingesteld op " + w.getName());
            }
            case "addspawn" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Alleen spelers."); return true; }
                plugin.getArenaManager().addSpawn(p.getLocation());
                sender.sendMessage(ChatColor.GREEN + "Spawn #"
                        + plugin.getArenaManager().getArena().getSpawns().size()
                        + " toegevoegd.");
            }
            case "clearspawns" -> {
                plugin.getArenaManager().clearSpawns();
                sender.sendMessage(ChatColor.GREEN + "Spawns gewist.");
            }
            case "setvoidy" -> {
                if (args.length < 2) { sender.sendMessage(ChatColor.RED + "Gebruik: /tnttag setvoidy <y>"); return true; }
                try {
                    int y = Integer.parseInt(args[1]);
                    plugin.getArenaManager().setVoidY(y);
                    sender.sendMessage(ChatColor.GREEN + "Void Y ingesteld op " + y);
                } catch (NumberFormatException e) {
                    sender.sendMessage(ChatColor.RED + "Ongeldig getal.");
                }
            }
            case "setcenter" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Alleen spelers."); return true; }
                plugin.getArenaManager().setCenter(p.getLocation());
                sender.sendMessage(ChatColor.GREEN + "Midden gezet (voor border & chaos events).");
            }
            case "setborder" -> {
                if (args.length < 2) { sender.sendMessage(ChatColor.RED + "Gebruik: /tnttag setborder <radius>"); return true; }
                try {
                    double r = Double.parseDouble(args[1]);
                    if (r < 8) { sender.sendMessage(ChatColor.RED + "Radius moet minstens 8 zijn."); return true; }
                    plugin.getArenaManager().setBorderRadius(r);
                    sender.sendMessage(ChatColor.GREEN + "Border-radius gezet op " + (int) r + " (rond het midden).");
                } catch (NumberFormatException e) { sender.sendMessage(ChatColor.RED + "Ongeldig getal."); }
            }
            case "setspectator" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Alleen spelers."); return true; }
                plugin.getArenaManager().setSpectatorSpawn(p.getLocation());
                sender.sendMessage(ChatColor.GREEN + "Spectator-spawn gezet.");
            }
            case "addpowerup" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Alleen spelers."); return true; }
                plugin.getArenaManager().addPowerupSpawn(p.getLocation());
                sender.sendMessage(ChatColor.GREEN + "Powerup-spot #"
                        + plugin.getArenaManager().getArena().getPowerupSpawns().size() + " toegevoegd.");
            }
            case "clearpowerups" -> {
                plugin.getArenaManager().clearPowerupSpawns();
                sender.sendMessage(ChatColor.GREEN + "Powerup-spots gewist.");
            }
            case "status" -> {
                sender.sendMessage(ChatColor.GOLD + "=== TNT Tag Status ===");
                String stateStr = plugin.getTntManagerV2() != null
                        ? plugin.getTntManagerV2().getState().toString() : "IDLE";
                sender.sendMessage(ChatColor.YELLOW + "State: " + stateStr);
                for (String line : plugin.getArenaManager().getArena().getReadinessReport().split("\n")) {
                    sender.sendMessage(ChatColor.translateAlternateColorCodes('&', "&7" + line));
                }
            }
            case "reload" -> {
                plugin.reloadConfig();
                plugin.getArenaManager().load();
                sender.sendMessage(ChatColor.GREEN + "Config herladen.");
            }
            case "chaos" -> {
                var tm = plugin.getTntManagerV2();
                sender.sendMessage(tm == null ? "§cNiet beschikbaar." : tm.forceChaos(args.length > 1 ? args[1] : ""));
            }
            default -> usage(sender);
        }
        return true;
    }

    private void usage(CommandSender s) {
        s.sendMessage(ChatColor.GOLD + "=== TNT Tag ===");
        s.sendMessage(ChatColor.YELLOW + "/tnttag start | stop | status | reload");
        s.sendMessage(ChatColor.YELLOW + "/tnttag setworld <world>");
        s.sendMessage(ChatColor.YELLOW + "/tnttag addspawn | clearspawns");
        s.sendMessage(ChatColor.YELLOW + "/tnttag setvoidy <y>");
        s.sendMessage(ChatColor.YELLOW + "/tnttag setcenter | setborder <radius> | setspectator");
        s.sendMessage(ChatColor.YELLOW + "/tnttag addpowerup | clearpowerups");
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] args) {
        if (args.length == 2 && args[0].equalsIgnoreCase("chaos"))
            return nl.kmc.tnttag.managers.TNTTagGameManagerV2.CHAOS_EVENTS.stream().map(String::toLowerCase)
                    .filter(n -> n.startsWith(args[1].toLowerCase())).collect(Collectors.toList());
        if (args.length == 1) {
            return List.of("start", "stop", "setworld", "addspawn", "clearspawns",
                    "setvoidy", "setcenter", "setborder", "setspectator",
                    "addpowerup", "clearpowerups", "status", "chaos", "reload").stream()
                    .filter(o -> o.startsWith(args[0].toLowerCase()))
                    .collect(Collectors.toList());
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("setworld")) {
            return Bukkit.getWorlds().stream().map(World::getName)
                    .filter(n -> n.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        }
        return List.of();
    }
}
