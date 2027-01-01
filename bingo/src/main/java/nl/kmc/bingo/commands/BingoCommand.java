package nl.kmc.bingo.commands;

import nl.kmc.bingo.BingoPlugin;
import nl.kmc.bingo.util.CardGUI;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.Collectors;

/**
 * /bingo — admin + player commands.
 *
 * <p>Setup workflow:
 * <ol>
 *   <li>Build a fresh template world (e.g. /mv create bingo_template normal)</li>
 *   <li>/bingo settemplate bingo_template</li>
 *   <li>/bingo setspawn — while standing where players should spawn IN that template world</li>
 *   <li>/bingo start — manual test, OR /kmcauto start</li>
 * </ol>
 */
public class BingoCommand implements CommandExecutor, TabCompleter {

    private final BingoPlugin plugin;

    public BingoCommand(BingoPlugin plugin) { this.plugin = plugin; }

    /** @return true if a V2 game is currently running */
    private boolean isV2Active() {
        return plugin.getBingoManagerV2() != null && plugin.getBingoManagerV2().isRunning();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 0) {
            // Default: open card if player is in a game
            if (sender instanceof Player p && isV2Active()) {
                CardGUI.open(plugin, p);
                return true;
            }
            usage(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {

            case "card", "view" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Alleen spelers."); return true; }
                if (!isV2Active()) {
                    sender.sendMessage(ChatColor.RED + "Geen Bingo game actief.");
                    return true;
                }
                CardGUI.open(plugin, p);
            }

            case "start" -> {
                if (!sender.hasPermission("bingo.admin")) {
                    sender.sendMessage(ChatColor.RED + "Geen toestemming."); return true;
                }
                if (plugin.getBingoManagerV2() != null) {
                    boolean ok = plugin.getBingoManagerV2().start();
                    if (!ok) plugin.getBingoManagerV2().reportArenaIssues(sender);
                    else sender.sendMessage(ChatColor.GREEN + "Bingo wordt gestart!");
                } else {
                    sender.sendMessage(ChatColor.RED + "V2 manager niet beschikbaar.");
                }
            }

            case "stop" -> {
                if (!sender.hasPermission("bingo.admin")) {
                    sender.sendMessage(ChatColor.RED + "Geen toestemming."); return true;
                }
                if (plugin.getBingoManagerV2() != null) plugin.getBingoManagerV2().end();
                sender.sendMessage(ChatColor.RED + "Bingo gestopt.");
            }

            case "settemplate" -> {
                if (!sender.hasPermission("bingo.admin")) {
                    sender.sendMessage(ChatColor.RED + "Geen toestemming."); return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(ChatColor.RED + "Gebruik: /bingo settemplate <worldName>");
                    return true;
                }
                if (!nl.kmc.core.WorldFiles.exists(args[1])) {
                    sender.sendMessage(ChatColor.RED + "World '" + args[1] + "' niet gevonden.");
                    return true;
                }
                plugin.getWorldManager().setTemplateWorld(args[1]);
                sender.sendMessage(ChatColor.GREEN + "Template world ingesteld op " + args[1]);
            }

            case "setspawn" -> {
                if (!sender.hasPermission("bingo.admin")) {
                    sender.sendMessage(ChatColor.RED + "Geen toestemming."); return true;
                }
                if (!(sender instanceof Player p)) { sender.sendMessage("Alleen spelers."); return true; }
                var loc = p.getLocation();
                plugin.getConfig().set("world.default-spawn.x", loc.getX());
                plugin.getConfig().set("world.default-spawn.y", loc.getY());
                plugin.getConfig().set("world.default-spawn.z", loc.getZ());
                plugin.getConfig().set("world.default-spawn.yaw", loc.getYaw());
                plugin.getConfig().set("world.default-spawn.pitch", loc.getPitch());
                plugin.saveConfig();
                sender.sendMessage(ChatColor.GREEN + "Spawn locatie opgeslagen ("
                        + (int)loc.getX() + ", " + (int)loc.getY() + ", " + (int)loc.getZ() + ")");
                sender.sendMessage(ChatColor.GRAY + "Tip: zorg dat je in de template world stond.");
            }

            case "mode" -> {
                if (!sender.hasPermission("bingo.admin")) { sender.sendMessage(ChatColor.RED + "Geen toestemming."); return true; }
                String m = args.length > 1 ? args[1].toUpperCase(Locale.ROOT) : "";
                if (!m.equals("LANDS") && !m.equals("TEMPLATE")) { sender.sendMessage(ChatColor.RED + "Gebruik: /bingo mode <lands|template>"); return true; }
                plugin.getConfig().set("world.mode", m);
                plugin.saveConfig();
                sender.sendMessage(ChatColor.GREEN + (m.equals("LANDS") ? "Bingo speelt in de wereld met 25 landen." : "Bingo speelt in een kopie van de template-wereld."));
            }

            case "meteor", "season" -> {
                if (!sender.hasPermission("bingo.admin")) { sender.sendMessage(ChatColor.RED + "Geen toestemming."); return true; }
                var lands = plugin.getBingoManagerV2() == null ? null : plugin.getBingoManagerV2().lands();
                if (lands == null || lands.season() == null) { sender.sendMessage(ChatColor.RED + "Dit kan alleen tijdens een game in de wereld met 25 landen."); return true; }
                if (args[0].equalsIgnoreCase("meteor")) { lands.meteor(); sender.sendMessage(ChatColor.GREEN + "Er valt een meteoor."); return true; }
                try {
                    lands.force(nl.kmc.bingo.lands.LandsPlay.Season.valueOf(args.length > 1 ? args[1].toUpperCase(Locale.ROOT) : ""));
                    sender.sendMessage(ChatColor.GREEN + "Seizoen gewisseld.");
                } catch (IllegalArgumentException e) { sender.sendMessage(ChatColor.RED + "Gebruik: /bingo season <spring|summer|autumn|winter>"); }
            }

            case "status" -> {
                sender.sendMessage(ChatColor.GRAY + "Wereld: " + (plugin.getWorldManager().lands() ? "25 landen" : "template"));
                sender.sendMessage(ChatColor.GOLD + "=== Bingo Status ===");
                String stateStr = plugin.getBingoManagerV2() != null
                        ? plugin.getBingoManagerV2().getState().toString() : "IDLE";
                sender.sendMessage(ChatColor.YELLOW + "State: " + stateStr);
                sender.sendMessage(ChatColor.GRAY + "Template world: "
                        + plugin.getWorldManager().getTemplateWorldName()
                        + (plugin.getWorldManager().templateExists() ? " &a✔" : " &c✘ (bestaat niet)"));
                if (plugin.getWorldManager().hasGameWorld()) {
                    sender.sendMessage(ChatColor.GRAY + "Game world: "
                            + plugin.getWorldManager().getGameWorld().getName());
                }
                sender.sendMessage(ChatColor.GRAY + "Pool size: "
                        + plugin.getConfig().getStringList("card.collect-pool").size() + " items");
            }

            case "reload" -> {
                if (!sender.hasPermission("bingo.admin")) {
                    sender.sendMessage(ChatColor.RED + "Geen toestemming."); return true;
                }
                plugin.reloadConfig();
                sender.sendMessage(ChatColor.GREEN + "Config herladen.");
            }

            default -> usage(sender);
        }
        return true;
    }

    private void usage(CommandSender s) {
        s.sendMessage(ChatColor.GOLD + "=== Bingo ===");
        s.sendMessage(ChatColor.YELLOW + "/bingo card " + ChatColor.GRAY + "— bekijk je team's bingo card");
        if (s.hasPermission("bingo.admin")) {
            s.sendMessage(ChatColor.YELLOW + "/bingo start " + ChatColor.GRAY + "— start een game");
            s.sendMessage(ChatColor.YELLOW + "/bingo stop " + ChatColor.GRAY + "— stop de game");
            s.sendMessage(ChatColor.YELLOW + "/bingo settemplate <world> " + ChatColor.GRAY + "— stel template world in");
            s.sendMessage(ChatColor.YELLOW + "/bingo setspawn " + ChatColor.GRAY + "— stel spawn in (op huidige plek)");
            s.sendMessage(ChatColor.YELLOW + "/bingo mode <lands|template> " + ChatColor.GRAY + "— 25 landen of je eigen wereld");
            s.sendMessage(ChatColor.YELLOW + "/bingo meteor " + ChatColor.GRAY + "— laat nu een meteoor vallen");
            s.sendMessage(ChatColor.YELLOW + "/bingo season <seizoen> " + ChatColor.GRAY + "— wissel nu van seizoen");
            s.sendMessage(ChatColor.YELLOW + "/bingo status " + ChatColor.GRAY + "— verifieer setup");
            s.sendMessage(ChatColor.YELLOW + "/bingo reload " + ChatColor.GRAY + "— config herladen");
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] args) {
        if (args.length == 1) {
            List<String> opts = new ArrayList<>(List.of("card"));
            if (s.hasPermission("bingo.admin"))
                opts.addAll(List.of("start", "stop", "settemplate", "setspawn", "status", "reload", "mode", "meteor", "season"));
            return opts.stream().filter(o -> o.startsWith(args[0].toLowerCase()))
                    .collect(Collectors.toList());
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("mode")) return List.of("lands", "template");
        if (args.length == 2 && args[0].equalsIgnoreCase("season")) return List.of("spring", "summer", "autumn", "winter");
        if (args.length == 2 && args[0].equalsIgnoreCase("settemplate")) {
            return Bukkit.getWorlds().stream().map(org.bukkit.World::getName)
                    .filter(n -> n.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        }
        return List.of();
    }
}
