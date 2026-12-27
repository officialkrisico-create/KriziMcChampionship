package nl.kmc.kmccore.commands;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.music.MusicManager;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.List;
import java.util.Locale;

/**
 * {@code /kmcmusic}: own music from the resource pack. {@code play <naam>}, {@code stop}, {@code list} (the tracks in the pack folder),
 * {@code pack build} (makes plugins/KMCCore/pack/kmc-pack.zip from the .ogg files in pack/sounds) and {@code pack send} (sends the pack to everybody).
 */
public final class MusicCommand implements CommandExecutor, TabCompleter {

    private final KMCCore plugin;

    public MusicCommand(KMCCore plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("kmc.admin")) { sender.sendMessage("§cGeen toestemming."); return true; }
        var music = plugin.getMusicManager();
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "play" -> {
                if (args.length < 2) { sender.sendMessage("§cGebruik: /kmcmusic play <naam>"); return true; }
                music.play(MusicManager.keyOf(args[1]));
                sender.sendMessage("§aSpeelt " + MusicManager.keyOf(args[1]) + " voor iedereen (alleen wie de pack heeft hoort het).");
            }
            case "stop" -> { music.stop(); sender.sendMessage("§7Muziek gestopt."); }
            case "list" -> {
                File[] oggs = new File(music.packDir(), "sounds").listFiles((d, n) -> n.toLowerCase(Locale.ROOT).endsWith(".ogg"));
                sender.sendMessage("§6Tracks in plugins/KMCCore/pack/sounds: §f" + (oggs == null || oggs.length == 0 ? "geen"
                        : String.join("§7, §f", java.util.Arrays.stream(oggs).map(File::getName).sorted().toList())));
                sender.sendMessage("§7Aan: §f" + music.enabled() + " §7· lobby: §f" + music.lobbyTrack() + " §7· pack: §f" + (music.packZip().isFile() ? "gebouwd" : "nog niet gebouwd"));
            }
            case "pack" -> {
                String what = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "";
                if (what.equals("build")) music.buildPack().forEach(sender::sendMessage);
                else if (what.equals("send")) {
                    int n = 0;
                    for (Player p : plugin.getServer().getOnlinePlayers()) { music.onJoin(p); n++; }
                    sender.sendMessage("§aPack gestuurd naar " + n + " speler(s) (music.pack-url moet ingevuld zijn en music.enabled aan).");
                } else sender.sendMessage("§cGebruik: /kmcmusic pack <build|send>");
            }
            default -> {
                sender.sendMessage("§6=== /kmcmusic ===");
                sender.sendMessage("§e/kmcmusic play <naam> §7| §estop §7| §elist");
                sender.sendMessage("§e/kmcmusic pack build §7— maakt de resource pack van pack/sounds/*.ogg");
                sender.sendMessage("§e/kmcmusic pack send §7— stuurt de pack naar iedereen");
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] args) {
        if (args.length == 1) return List.of("play", "stop", "list", "pack").stream().filter(o -> o.startsWith(args[0].toLowerCase())).toList();
        if (args.length == 2 && args[0].equalsIgnoreCase("pack")) return List.of("build", "send");
        return List.of();
    }
}
