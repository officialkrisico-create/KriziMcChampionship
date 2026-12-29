package nl.kmc.kmccore.scoring;

import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Text;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.core.domain.KMCTeam;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Before a game everybody may click on the team that will win it ({@code /kmcpredict <team>}). A good guess pays {@code prizes.prediction}. */
public final class PredictionManager implements CommandExecutor, TabCompleter {

    private final KMCCore plugin;
    private final Map<UUID, String> guesses = new HashMap<>();
    private boolean open;

    public PredictionManager(KMCCore plugin) { this.plugin = plugin; }

    /** Asks everybody with a team; the answers count until {@link #close}. */
    public void open() {
        guesses.clear();
        var teams = plugin.getTeamManager().getAllTeams().stream().filter(t -> t.getMembers().stream().anyMatch(u -> Bukkit.getPlayer(u) != null)).toList();
        open = teams.size() >= 2 && plugin.getPointsManager().prize("prediction") > 0;
        if (!open) return;
        var lm = plugin.getLanguageManager();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (plugin.getTeamManager().getTeamByPlayer(p.getUniqueId()) == null) continue;
            p.sendMessage(lm.tr(p, "predict.ask", plugin.getPointsManager().prize("prediction")));
            TextComponent line = new TextComponent(" ");
            for (KMCTeam t : teams) {
                TextComponent c = new TextComponent(TextComponent.fromLegacyText(t.getColor() + "[" + t.getDisplayName() + "] "));
                c.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/kmcpredict " + t.getId()));
                c.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text(lm.tr(p, "predict.hover"))));
                line.addExtra(c);
            }
            p.spigot().sendMessage(line);
        }
    }

    public void close() { open = false; }

    /** Everybody who had it right; the guesses are used up. */
    public List<UUID> winners(String team) {
        List<UUID> out = guesses.entrySet().stream().filter(e -> e.getValue().equals(team)).map(Map.Entry::getKey).toList();
        guesses.clear();
        open = false;
        return out;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Players only."); return true; }
        var lm = plugin.getLanguageManager();
        if (!open) { p.sendMessage(lm.tr(p, "predict.closed")); return true; }
        KMCTeam t = args.length == 0 ? null : plugin.getTeamManager().getTeam(args[0].toLowerCase());
        if (t == null) { p.sendMessage(lm.tr(p, "predict.which")); return true; }
        guesses.put(p.getUniqueId(), t.getId());
        p.sendMessage(lm.tr(p, "predict.done", t.getColor() + t.getDisplayName()));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 1) return List.of();
        return plugin.getTeamManager().getAllTeams().stream().map(KMCTeam::getId).filter(s -> s.startsWith(args[0].toLowerCase())).toList();
    }
}
