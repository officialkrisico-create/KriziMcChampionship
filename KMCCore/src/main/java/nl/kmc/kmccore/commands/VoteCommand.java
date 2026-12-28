package nl.kmc.kmccore.commands;

import nl.kmc.kmccore.KMCCore;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.stream.IntStream;

/** {@code /kmcvote}: opens the voting menu; {@code /kmcvote <number>} votes right away (handy without a menu). Starting a vote is {@code /kmcgame vote}. */
public class VoteCommand implements CommandExecutor, TabCompleter {

    private final KMCCore plugin;

    public VoteCommand(KMCCore plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        var lm = plugin.getLanguageManager();
        if (!(sender instanceof Player player)) { lm.send(sender, "register.players-only"); return true; }
        var games = plugin.getGameManager();
        if (!games.isVotingActive()) { lm.send(player, "vote.not-active"); return true; }
        if (args.length == 0 || args[0].equalsIgnoreCase("open")) { games.openVoteGui(player); return true; }
        try { games.castVote(player, Integer.parseInt(args[0])); }
        catch (NumberFormatException e) { lm.send(player, "vote.invalid", games.getVote().options().size()); }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] args) {
        if (args.length != 1 || !plugin.getGameManager().isVotingActive()) return List.of();
        return Completions.match(args[0], IntStream.rangeClosed(1, plugin.getGameManager().getVote().options().size()).mapToObj(String::valueOf).toList());
    }
}
