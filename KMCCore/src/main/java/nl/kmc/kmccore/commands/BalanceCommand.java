package nl.kmc.kmccore.commands;

import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.scoring.BalanceReport;
import nl.kmc.kmccore.scoring.BalanceReport.GameStats;
import nl.kmc.kmccore.scoring.PointsLedger;
import nl.kmc.kmccore.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * {@code /kmcbalance}: is every game worth about the same? {@code budget [spelers]} is what a game can pay at most (from points.yml and
 * game-scale), {@code report [nr]} is what a played game really paid, {@code all} is every game side by side and {@code chart} is the
 * standings after each game. After every game the admins also get a short balance line (config {@code balance-report.*}).
 */
public final class BalanceCommand implements CommandExecutor, TabCompleter {

    private final KMCCore plugin;

    public BalanceCommand(KMCCore plugin) { this.plugin = plugin; }

    private static void msg(CommandSender s, String text) { s.sendMessage(MessageUtil.color(text)); }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("kmc.admin") && !sender.hasPermission("kmc.points.admin")) { msg(sender, "&cGeen toestemming."); return true; }
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "budget" -> budget(sender, args.length > 1 ? parse(args[1], 32) : 32);
            case "report" -> report(sender, args.length > 1 ? parse(args[1], -1) : -1);
            case "all" -> all(sender);
            case "chart" -> chart(sender);
            default -> {
                msg(sender, "&6=== /kmcbalance ===");
                msg(sender, "&e/kmcbalance budget [spelers] &7— wat elke game maximaal kan uitkeren");
                msg(sender, "&e/kmcbalance report [nr] &7— wat een gespeelde game echt uitkeerde (standaard de laatste)");
                msg(sender, "&e/kmcbalance all &7— alle gespeelde games naast elkaar");
                msg(sender, "&e/kmcbalance chart &7— de stand van elk team na elke game");
            }
        }
        return true;
    }

    private static int parse(String s, int fallback) {
        try { return Math.max(1, Integer.parseInt(s)); } catch (NumberFormatException e) { return fallback; }
    }

    // ── budget ───────────────────────────────────────────────────────────────

    private void budget(CommandSender sender, int players) {
        var pm = plugin.getPointsManager();
        long pool = BalanceReport.placementPool(players, pm::getBasePointsForPlacement);
        msg(sender, "&6=== Puntenbudget bij " + players + " spelers ===");
        msg(sender, "&7Plaatsing zonder schaal: 1e plek &f" + pm.getBasePointsForPlacement(1) + "&7, laatste &f" + pm.getBasePointsForPlacement(players)
                + "&7, alles samen &f" + pool + "&7, teambonus 1e team &f" + pm.getTeamPlacementBase(1) + "&7.");
        List<String[]> rows = new ArrayList<>();
        for (var g : plugin.getGameManager().getEnabledGames()) {
            double f = pm.getGameScale(g.getId());
            rows.add(new String[]{g.getId(), String.format(Locale.ROOT, "%.1f", f), String.valueOf(Math.round(pm.getBasePointsForPlacement(1) * f)),
                    String.valueOf(Math.round(pool * f)), String.valueOf(Math.round(pm.getTeamPlacementBase(1) * f))});
        }
        rows.sort((a, b) -> Long.compare(Long.parseLong(b[3]), Long.parseLong(a[3])));
        for (String[] r : rows)
            msg(sender, " &e" + r[0] + " &7×" + r[1] + " — 1e plek &f" + r[2] + " &7· plaatsing totaal &f" + r[3] + " &7· teambonus &f" + r[4]);
        msg(sender, "&8Dit is alleen de plaatsing; kills, objectives en bonussen komen erbovenop. Echte cijfers: /kmcbalance all.");
    }

    // ── what games really paid ───────────────────────────────────────────────

    private void report(CommandSender sender, int nr) {
        var ledger = plugin.getPointsLedger();
        List<GameStats> all = BalanceReport.allStats(ledger.games(), ledger.all());
        if (all.isEmpty()) { msg(sender, "&7Er is nog geen game gespeeld in dit toernooi."); return; }
        GameStats g = nr < 1 ? all.get(all.size() - 1) : all.stream().filter(s -> s.seq() == nr).findFirst().orElse(null);
        if (g == null) { msg(sender, "&cGeen game met nummer " + nr + " (1-" + all.get(all.size() - 1).seq() + ")."); return; }
        for (String line : lines(g, all, ledger)) msg(sender, line);
    }

    private List<String> lines(GameStats g, List<GameStats> all, PointsLedger ledger) {
        double warn = plugin.getConfig().getDouble("balance-report.ratio-warn", 1.8);
        double ratio = BalanceReport.ratioToOthers(g, all);
        String verdict = BalanceReport.verdict(ratio, warn);
        List<String> out = new ArrayList<>();
        out.add("&6=== Balans: game " + g.seq() + " (" + g.gameId() + ") ===");
        out.add("&7Spelers met punten: &f" + g.players() + " &7· gemiddeld &f" + Math.round(g.average()) + " &7· middelste &f" + g.median()
                + " &7· hoogste &f" + g.maxPoints() + " &7(" + g.maxPlayer() + ")");
        out.add("&7Totaal uitgekeerd: &f" + g.total() + (ratio > 0 ? String.format(Locale.ROOT, " &7(%.1f× het gemiddelde van de andere games", ratio) + ")" : "")
                + (verdict.isEmpty() ? "" : " &c⚠ " + verdict));
        Map<String, Integer> teams = PointsLedger.sortedDesc(PointsLedger.byTeam(ledger.forGame(g.seq())));
        StringBuilder sb = new StringBuilder("&7Teams: ");
        int n = 0;
        for (var t : teams.entrySet()) {
            if (n++ > 0) sb.append("&8, ");
            sb.append("&f").append(teamName(t.getKey())).append(" &e").append(t.getValue());
        }
        out.add(sb.toString());
        return out;
    }

    private String teamName(String id) {
        KMCTeam t = plugin.getTeamManager().getTeam(id);
        return t != null ? t.getDisplayName() : id;
    }

    private void all(CommandSender sender) {
        var ledger = plugin.getPointsLedger();
        List<GameStats> all = BalanceReport.allStats(ledger.games(), ledger.all());
        if (all.isEmpty()) { msg(sender, "&7Er is nog geen game gespeeld in dit toernooi."); return; }
        double warn = plugin.getConfig().getDouble("balance-report.ratio-warn", 1.8);
        msg(sender, "&6=== Alle games ===");
        for (GameStats g : all) {
            double ratio = BalanceReport.ratioToOthers(g, all);
            String v = BalanceReport.verdict(ratio, warn);
            msg(sender, " &7" + g.seq() + ". &e" + g.gameId() + " &7— totaal &f" + g.total() + " &7· gem. &f" + Math.round(g.average()) + " &7· max &f" + g.maxPoints()
                    + (v.isEmpty() ? "" : " &c⚠ " + v));
        }
    }

    private void chart(CommandSender sender) {
        var ledger = plugin.getPointsLedger();
        Map<String, List<Integer>> cum = BalanceReport.cumulativeByTeam(ledger.games(), ledger.all());
        if (ledger.games().isEmpty() || cum.isEmpty()) { msg(sender, "&7Er is nog geen game gespeeld in dit toernooi."); return; }
        int hi = 0;
        for (var l : cum.values()) for (int v : l) hi = Math.max(hi, v);
        msg(sender, "&6=== Stand na elke game (" + ledger.games().size() + " games) ===");
        List<Map.Entry<String, List<Integer>>> rows = new ArrayList<>(cum.entrySet());
        rows.sort((a, b) -> Integer.compare(last(b.getValue()), last(a.getValue())));
        for (var r : rows) {
            KMCTeam t = plugin.getTeamManager().getTeam(r.getKey());
            String color = t != null ? "§" + t.getColor().getChar() : "§f";
            msg(sender, " " + color + String.format("%-12s", teamName(r.getKey())) + " &8" + BalanceReport.spark(r.getValue(), 0, hi) + " &f" + last(r.getValue()));
        }
    }

    private static int last(List<Integer> l) { return l.isEmpty() ? 0 : l.get(l.size() - 1); }

    // ── after every game ─────────────────────────────────────────────────────

    /** One balance line for the admins who are online (and the console) after a game; does nothing when switched off. */
    public static void announceLastGame(KMCCore plugin) {
        if (!plugin.getConfig().getBoolean("balance-report.enabled", true)) return;
        var ledger = plugin.getPointsLedger();
        List<GameStats> all = BalanceReport.allStats(ledger.games(), ledger.all());
        if (all.isEmpty()) return;
        GameStats g = all.get(all.size() - 1);
        if (g.total() <= 0) return;
        double ratio = BalanceReport.ratioToOthers(g, all);
        String verdict = BalanceReport.verdict(ratio, plugin.getConfig().getDouble("balance-report.ratio-warn", 1.8));
        String line = MessageUtil.color("&8[Balans] &7" + g.gameId() + ": totaal &f" + g.total() + " &7· gem. &f" + Math.round(g.average()) + " &7· max &f" + g.maxPoints()
                + " &7(" + g.maxPlayer() + ")" + (ratio > 0 ? String.format(Locale.ROOT, " &7· %.1f× de rest", ratio) : "")
                + (verdict.isEmpty() ? "" : " &c⚠ " + verdict) + " &8(/kmcbalance report)");
        Bukkit.getConsoleSender().sendMessage(line);
        for (var p : Bukkit.getOnlinePlayers()) if (p.hasPermission("kmc.admin")) p.sendMessage(line);
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] args) {
        if (args.length == 1) return List.of("budget", "report", "all", "chart").stream().filter(o -> o.startsWith(args[0].toLowerCase())).toList();
        return List.of();
    }
}
