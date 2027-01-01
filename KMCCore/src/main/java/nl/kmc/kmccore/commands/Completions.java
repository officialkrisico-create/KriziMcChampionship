package nl.kmc.kmccore.commands;

import nl.kmc.kmccore.KMCCore;
import org.bukkit.Bukkit;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Tab completion for the commands that only need a fixed list per argument, in one table: a command without its own {@link TabCompleter} gets
 * the one from here, so no command falls back to suggesting player names where they make no sense.
 */
public final class Completions {

    /** Command -> what each argument can be. {@code <player>}, {@code <team>} and {@code <game>} are filled in live; empty = nothing to type. */
    static final Map<String, List<List<String>>> TABLE = Map.ofEntries(
            Map.entry("kmcstats", List.of(List.of("<player>"))),
            Map.entry("kmcprofile", List.of(List.of("<player>"))),
            Map.entry("kmclb", List.of(List.of("teams", "players"), List.of("1", "2", "3"))),
            Map.entry("kmcround", List.of(List.of("info", "next", "set"))),
            Map.entry("kmctournament", List.of(List.of("start", "status", "stop", "end", "reset", "hardreset"))),
            Map.entry("kmclobby", List.of(List.of("tp", "tpall", "set", "camp", "monument", "clock", "poster", "spots", "clear"), List.of("camp", "monument", "clock", "poster", "all"))),
            Map.entry("kmcstyle", List.of()), Map.entry("kmctune", List.of(List.of("1", "2", "3"), List.of("set"))),
            Map.entry("kmcrandomteams", List.of(List.of("new", "registered", "all"), List.of("confirm"))),
            Map.entry("kmcnpc", List.of(List.of("list", "create", "remove", "rank"),
                    List.of("top_teams", "top_players", "current_game", "multiplier", "set", "own", "team", "refresh"))),
            Map.entry("kmcvalidate", List.of(List.of("test", "config", "export"))),
            Map.entry("kmcseason", List.of(List.of("season", "all"))),
            Map.entry("kmcwinner", List.of(List.of("test", "skip"))),
            Map.entry("tc", List.of()), Map.entry("gg", List.of()), Map.entry("kmctrack", List.of()), Map.entry("kmcsetup", List.of()),
            Map.entry("kmcstandings", List.of()), Map.entry("kmchelp", List.of()), Map.entry("kmcsettings", List.of()),
            Map.entry("kmclanguage", List.of()), Map.entry("kmcmedals", List.of()), Map.entry("kmcmvp", List.of()),
            Map.entry("kmcmomentum", List.of()), Map.entry("tutorial", List.of()), Map.entry("kmcdirector", List.of()),
            Map.entry("resume", List.of()));

    private Completions() { }

    /** The options that start with what was typed, whatever the case. */
    public static List<String> match(String typed, Collection<String> options) {
        String t = typed.toLowerCase();
        List<String> out = new ArrayList<>();
        for (String o : options) if (o.toLowerCase().startsWith(t)) out.add(o);
        return out;
    }

    public static List<String> players(String typed) { return match(typed, Bukkit.getOnlinePlayers().stream().map(Player::getName).toList()); }

    /** The completer of the table; also for a command that is not in it (then nothing is suggested). */
    static TabCompleter fromTable(KMCCore plugin, String command) {
        List<List<String>> perArg = TABLE.getOrDefault(command, List.of());
        return (sender, cmd, label, args) -> {
            if (args.length == 0 || args.length > perArg.size() || !cmd.testPermissionSilent(sender)) return List.of();
            List<String> options = new ArrayList<>();
            for (String o : perArg.get(args.length - 1)) switch (o) {
                case "<player>" -> options.addAll(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList());
                case "<team>" -> plugin.getTeamManager().getAllTeams().forEach(t -> options.add(t.getId()));
                case "<game>" -> plugin.getGameManager().getAllGames().forEach(g -> options.add(g.getId()));
                default -> options.add(o);
            }
            return match(args[args.length - 1], options);
        };
    }

    /** The completer of an executor: its own, else the one of the table. */
    public static TabCompleter of(KMCCore plugin, String command, Object executor) {
        return executor instanceof TabCompleter tc ? tc : fromTable(plugin, command);
    }
}
