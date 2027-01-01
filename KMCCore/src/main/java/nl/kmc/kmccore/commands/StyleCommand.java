package nl.kmc.kmccore.commands;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.music.KmcTune;
import nl.kmc.kmccore.style.StyleGui;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

/** {@code /kmcstyle}: your victory dance and title. {@code /kmctune}: listen to the tune of KMC, and (admin) choose it. */
public final class StyleCommand implements CommandExecutor {

    private final KMCCore plugin;

    public StyleCommand(KMCCore plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        var lm = plugin.getLanguageManager();
        if (!(s instanceof Player p)) { s.sendMessage(lm.tr(s, "teams.cmd.players-only")); return true; }
        if (cmd.getName().equalsIgnoreCase("kmcstyle")) { new StyleGui(plugin, p).open(p); return true; }
        int n = KmcTune.chosen(plugin);
        if (args.length > 0) {
            try { n = Integer.parseInt(args[0]); } catch (NumberFormatException e) { n = 0; }
            if (n < 1 || n > KmcTune.ALL.size()) { p.sendMessage(lm.tr(p, "show.tune.usage")); return true; }
        }
        var tune = KmcTune.ALL.get(n - 1);
        if (args.length > 1 && args[1].equalsIgnoreCase("set")) {
            if (!p.hasPermission("kmc.admin")) { p.sendMessage(lm.tr(p, "teams.cmd.no-permission")); return true; }
            plugin.getConfig().set("kmc-tune.choice", n);
            plugin.saveConfig();
            p.sendMessage(lm.tr(p, "show.tune.set", n, tune.name()));
        } else p.sendMessage(lm.tr(p, "show.tune.play", n, tune.name(), KmcTune.chosen(plugin)));
        KmcTune.play(plugin, tune, KmcTune.Way.FULL, List.of(p));
        return true;
    }
}
