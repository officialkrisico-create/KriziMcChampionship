package nl.kmc.kmccore.commands;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.lobby.ParkourRun;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

/** {@code /kmcparkour}: the practice parkour in the lobby. Everybody: {@code top}, {@code best}. Admins: {@code setstart}, {@code addcheckpoint}, {@code setfinish}, {@code clear}, {@code resettimes}, {@code info}. */
public final class LobbyParkourCommand implements CommandExecutor, TabCompleter {

    private final KMCCore plugin;

    public LobbyParkourCommand(KMCCore plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        var pk = plugin.getLobbyParkour();
        String sub = args.length == 0 ? "top" : args[0].toLowerCase(Locale.ROOT);
        boolean admin = sender.hasPermission("kmc.admin");
        switch (sub) {
            case "top" -> {
                sender.sendMessage("§6=== Lobby-parkour: de snelste tijden ===");
                List<String> lines = pk.topLines(10);
                if (lines.isEmpty()) sender.sendMessage("§7Nog niemand heeft de finish gehaald.");
                lines.forEach(sender::sendMessage);
            }
            case "best" -> {
                if (!(sender instanceof Player p)) return true;
                Long b = pk.bestOf(p.getUniqueId());
                sender.sendMessage(b == null ? "§7Je hebt de parkour nog niet uitgelopen." : "§7Jouw beste tijd: §a" + ParkourRun.clock(b));
            }
            case "setstart", "addcheckpoint", "setfinish", "clear", "resettimes", "info" -> {
                if (!admin) { sender.sendMessage("§cGeen toestemming."); return true; }
                if (sub.equals("info")) {
                    sender.sendMessage("§6Lobby-parkour: §f" + pk.info());
                    var problems = pk.problems();
                    sender.sendMessage(problems.isEmpty() ? "§aKlaar voor gebruik." : "§cNog nodig: " + String.join(", ", problems));
                    return true;
                }
                if (plugin.getIsland().refuses(sender)) return true;
                if (sub.equals("clear")) { pk.clearCourse(); sender.sendMessage("§aParkour gewist (de tijden blijven)."); return true; }
                if (sub.equals("resettimes")) { pk.resetTimes(); sender.sendMessage("§aAlle tijden gewist."); return true; }
                if (!(sender instanceof Player p)) { sender.sendMessage("Alleen spelers."); return true; }
                var at = p.getLocation().getBlock().getLocation().add(0.5, 0, 0.5);
                switch (sub) {
                    case "setstart" -> { pk.setStart(at); sender.sendMessage("§aStart gezet. Wie hier op staat begint de klok."); }
                    case "setfinish" -> { pk.setFinish(at); sender.sendMessage("§aFinish gezet."); }
                    default -> sender.sendMessage("§aCheckpoint " + pk.addCheckpoint(at) + " gezet (in de volgorde waarin je ze zet).");
                }
            }
            default -> sender.sendMessage("§e/kmcparkour top | best" + (admin ? " | setstart | addcheckpoint | setfinish | clear | resettimes | info" : ""));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] args) {
        if (args.length != 1) return List.of();
        List<String> all = s.hasPermission("kmc.admin")
                ? List.of("top", "best", "setstart", "addcheckpoint", "setfinish", "clear", "resettimes", "info") : List.of("top", "best");
        return all.stream().filter(o -> o.startsWith(args[0].toLowerCase())).toList();
    }
}
