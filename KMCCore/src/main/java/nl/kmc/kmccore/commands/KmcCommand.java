package nl.kmc.kmccore.commands;

import nl.kmc.kmccore.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * {@code /kmc}: the short way to the commands an event needs most. It has no behaviour of its own: {@code host ...} is
 * {@code /kmchost}, {@code end} is {@code /kmctournament end} and the rest is {@code /kmcauto}, with the permissions of those commands.
 */
public final class KmcCommand implements TabExecutor {

    static final List<String> AUTOMATION = List.of("start", "stop", "pause", "resume", "skip", "status");

    private final TabExecutor host;
    private final org.bukkit.command.CommandExecutor automation;
    private final org.bukkit.command.CommandExecutor tournament;

    public KmcCommand(TabExecutor host, org.bukkit.command.CommandExecutor automation, org.bukkit.command.CommandExecutor tournament) {
        this.host = host;
        this.automation = automation;
        this.tournament = tournament;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("host")) return host.onCommand(sender, cmd, label, args);
        if (sub.equals("end")) {
            if (allowed(sender, "kmc.tournament.admin")) tournament.onCommand(sender, cmd, label, args);
            return true;
        }
        if (AUTOMATION.contains(sub)) return automation.onCommand(sender, cmd, label, args);   // checks its own permission
        sender.sendMessage(MessageUtil.get("invalid-usage").replace("{usage}", "/kmc <" + String.join("|", AUTOMATION) + "|end|host>"));
        return true;
    }

    /** {@code /kmctournament} leaves its permission to plugin.yml, so reached from here it has to be checked. */
    private static boolean allowed(CommandSender sender, String permission) {
        if (sender.hasPermission(permission)) return true;
        sender.sendMessage(MessageUtil.get("no-permission"));
        return false;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length > 1) return args[0].equalsIgnoreCase("host") ? host.onTabComplete(sender, cmd, label, args) : List.of();
        List<String> options = new ArrayList<>();
        if (sender.hasPermission("kmc.automation.admin")) options.addAll(AUTOMATION);
        if (sender.hasPermission("kmc.tournament.admin")) options.add("end");
        if (sender.hasPermission("kmc.host.admin")) options.add("host");
        String prefix = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        options.removeIf(o -> !o.startsWith(prefix));
        return options;
    }
}
