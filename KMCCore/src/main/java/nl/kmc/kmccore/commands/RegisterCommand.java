package nl.kmc.kmccore.commands;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.teams.Registrations;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;

/** {@code /kmcregister}: sign up for the next tournament. Players: (nothing), {@code leave}, {@code list}; admins: {@code open, close, clear}. */
public final class RegisterCommand implements CommandExecutor, TabCompleter {

    private final KMCCore plugin;

    public RegisterCommand(KMCCore plugin) { this.plugin = plugin; }

    private void say(CommandSender to, String key, Object... args) { plugin.getLanguageManager().send(to, "register." + key, args); }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] args) {
        Registrations reg = plugin.getRegistrations();
        String sub = args.length == 0 ? "join" : args[0].toLowerCase();
        switch (sub) {
            case "join" -> {
                if (!(s instanceof Player p)) { say(s, "players-only"); return true; }
                int max = plugin.getConfig().getInt("teams.max-registrations", 0);
                switch (reg.add(p.getUniqueId(), p.getName(), max)) {
                    case OK -> say(p, "done", reg.size());
                    case ALREADY -> say(p, "already");
                    case FULL -> say(p, "full", max);
                    default -> say(p, "closed");
                }
            }
            case "leave" -> {
                if (!(s instanceof Player p)) { say(s, "players-only"); return true; }
                say(p, reg.remove(p.getUniqueId()) == Registrations.Result.OK ? "left" : "not-registered");
            }
            case "list" -> {
                say(s, "list", reg.size(), plugin.getLanguageManager().tr(s, reg.isOpen() ? "register.state-open" : "register.state-closed"));
                if (reg.size() > 0) s.sendMessage("§7" + String.join(", ", reg.all().values()));
            }
            case "open", "close" -> {
                if (!admin(s)) return true;
                reg.setOpen(sub.equals("open"));
                if (sub.equals("open")) for (Player p : Bukkit.getOnlinePlayers()) say(p, "opened");
                say(s, sub.equals("open") ? "now-open" : "now-closed", reg.size());
            }
            case "clear" -> {
                if (!admin(s)) return true;
                if (args.length < 2 || !args[1].equalsIgnoreCase("confirm")) { say(s, "clear-confirm", reg.size()); return true; }
                reg.clear();
                say(s, "cleared");
            }
            default -> say(s, "usage", s.hasPermission("kmc.team.admin") ? "/kmcregister [leave|list|open|close|clear]" : "/kmcregister [leave|list]");
        }
        return true;
    }

    private boolean admin(CommandSender s) {
        if (s.hasPermission("kmc.team.admin")) return true;
        say(s, "no-permission");
        return false;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] args) {
        if (args.length == 2 && args[0].equalsIgnoreCase("clear")) return Completions.match(args[1], List.of("confirm"));
        if (args.length != 1) return List.of();
        return Completions.match(args[0], s.hasPermission("kmc.team.admin") ? List.of("join", "leave", "list", "open", "close", "clear") : List.of("join", "leave", "list"));
    }
}
