package nl.kmc.kmccore.commands;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.models.PlayerData;
import nl.kmc.kmccore.scoring.EditionArchive;
import nl.kmc.kmccore.scoring.PersonalGoals;
import nl.kmc.kmccore.util.PlayerNames;
import nl.kmc.kmccore.util.SimplePdf;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The player statistics commands, one executor for all of them: {@code /kmcgamerank} (ranking and record per game over all tournaments),
 * {@code /kmcmyrecords} (personal records), {@code /kmccompare}, {@code /kmcfriend}, {@code /kmcgoal}, {@code /kmcheatmap} and {@code /kmcexport}.
 * All texts are per-viewer language ({@code sx.*} keys).
 */
public final class StatsCommands implements CommandExecutor, TabCompleter {

    private final KMCCore plugin;

    public StatsCommands(KMCCore plugin) { this.plugin = plugin; }

    private String tr(CommandSender s, String key, Object... args) { return plugin.getLanguageManager().tr(s, key, args); }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        switch (cmd.getName().toLowerCase(Locale.ROOT)) {
            case "kmcgamerank" -> gameRank(s, a);
            case "kmcmyrecords" -> myRecords(s, a);
            case "kmccompare" -> compare(s, a);
            case "kmcfriend" -> friend(s, a);
            case "kmcgoal" -> goal(s, a);
            case "kmcheatmap" -> heat(s);
            case "kmcexport" -> export(s, a);
            default -> { return false; }
        }
        return true;
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private UUID resolve(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) return online.getUniqueId();
        for (PlayerData pd : plugin.getPlayerDataManager().getLeaderboard())
            if (pd.getName() != null && pd.getName().equalsIgnoreCase(name)) return pd.getUuid();
        return null;
    }

    /** The game id for what the player typed: the id or the display name, ignoring case; null when unknown. */
    private String gameId(String typed) {
        for (var g : plugin.getGameManager().getAllGames())
            if (g.getId().equalsIgnoreCase(typed) || g.getDisplayName().replaceAll("§.", "").equalsIgnoreCase(typed)) return g.getId();
        return null;
    }

    private String gameName(String id) {
        var g = plugin.getGameManager().getGame(id);
        return g != null ? g.getDisplayName() : id;
    }

    // ── 56 + 64: ranking and record per game ──────────────────────────────────

    private void gameRank(CommandSender s, String[] a) {
        var book = plugin.getStatsHub().records;
        if (a.length == 0) {
            s.sendMessage(tr(s, "sx.rank-overview"));
            for (String id : book.gameIds()) {
                var rec = book.record(id);
                if (rec != null) s.sendMessage(tr(s, "sx.rank-overview-line", gameName(id), rec.name(), rec.best()));
            }
            s.sendMessage(tr(s, "sx.rank-usage"));
            return;
        }
        String id = gameId(String.join(" ", a));
        if (id == null) { s.sendMessage(tr(s, "sx.rank-unknown", String.join(" ", a))); return; }
        var ranking = book.ranking(id);
        if (ranking.isEmpty()) { s.sendMessage(tr(s, "sx.rank-empty", gameName(id))); return; }
        s.sendMessage(tr(s, "sx.rank-header", gameName(id)));
        var rec = book.record(id);
        if (rec != null) s.sendMessage(tr(s, "sx.rank-record", rec.name(), rec.best()));
        UUID me = s instanceof Player p ? p.getUniqueId() : null;
        int shown = 0;
        for (int i = 0; i < ranking.size(); i++) {
            var e = ranking.get(i);
            boolean mine = e.uuid().equals(me);
            if (i < 10 || mine) {
                s.sendMessage(tr(s, "sx.rank-line", i + 1, (mine ? "§a" : "§f") + e.name(), e.total(), e.plays(), e.best()));
                shown++;
            }
        }
    }

    // ── 190: personal records ─────────────────────────────────────────────────

    private void myRecords(CommandSender s, String[] a) {
        UUID id;
        if (a.length > 0) { id = resolve(a[0]); if (id == null) { s.sendMessage(tr(s, "sx.unknown-player", a[0])); return; } }
        else if (s instanceof Player p) id = p.getUniqueId();
        else { s.sendMessage(tr(s, "sx.players-only")); return; }
        var list = plugin.getStatsHub().records.personal(id);
        String name = PlayerNames.orShort(id);
        if (list.isEmpty()) { s.sendMessage(tr(s, "sx.my-empty", name)); return; }
        s.sendMessage(tr(s, "sx.my-header", name));
        for (var e : list) {
            var rec = plugin.getStatsHub().records.record(e.getKey());
            boolean holder = rec != null && rec.uuid().equals(id);
            s.sendMessage(tr(s, "sx.my-line", gameName(e.getKey()), e.getValue().best(), e.getValue().total(), e.getValue().plays(),
                    holder ? " §6★" : ""));
        }
    }

    // ── 63: compare ───────────────────────────────────────────────────────────

    private void compare(CommandSender s, String[] a) {
        UUID one, two;
        if (a.length == 0) { s.sendMessage(tr(s, "sx.compare-usage")); return; }
        if (a.length >= 2) { one = resolve(a[0]); two = resolve(a[1]); }
        else if (s instanceof Player p) { one = p.getUniqueId(); two = resolve(a[0]); }
        else { s.sendMessage(tr(s, "sx.compare-usage")); return; }
        if (one == null || two == null) { s.sendMessage(tr(s, "sx.unknown-player", one == null ? a[0] : a[a.length - 1])); return; }
        String n1 = PlayerNames.orShort(one), n2 = PlayerNames.orShort(two);
        PlayerData p1 = plugin.getPlayerDataManager().getOrCreate(one, n1), p2 = plugin.getPlayerDataManager().getOrCreate(two, n2);
        int[] m1 = plugin.getTournamentDataStore().getMedals(one), m2 = plugin.getTournamentDataStore().getMedals(two);
        s.sendMessage(tr(s, "sx.compare-header", n1, n2));
        row(s, "points", p1.getPoints(), p2.getPoints());
        row(s, "wins", p1.getWins(), p2.getWins());
        row(s, "kills", p1.getKills(), p2.getKills());
        row(s, "games", p1.getGamesPlayed(), p2.getGamesPlayed());
        row(s, "gold", m1[0], m2[0]);
        row(s, "medals", m1[0] + m1[1] + m1[2], m2[0] + m2[1] + m2[2]);
        row(s, "titles", titles(one), titles(two));
        // the games both have played: the three with the biggest difference in best result
        var book = plugin.getStatsHub().records;
        List<String> shared = new ArrayList<>();
        for (String g : book.gameIds()) if (book.entry(g, one) != null && book.entry(g, two) != null) shared.add(g);
        shared.sort((x, y) -> Integer.compare(
                Math.abs(book.entry(y, one).best() - book.entry(y, two).best()), Math.abs(book.entry(x, one).best() - book.entry(x, two).best())));
        if (!shared.isEmpty()) s.sendMessage(tr(s, "sx.compare-games"));
        for (int i = 0; i < Math.min(3, shared.size()); i++) {
            String g = shared.get(i);
            s.sendMessage(tr(s, "sx.compare-game-line", gameName(g), book.entry(g, one).best(), book.entry(g, two).best()));
        }
    }

    private void row(CommandSender s, String key, int x, int y) {
        s.sendMessage(tr(s, "sx.compare-row", tr(s, "sx.compare." + key), (x > y ? "§a" : "§f") + x, (y > x ? "§a" : "§f") + y));
    }

    private int titles(UUID id) {
        int n = 0;
        for (var ed : EditionArchive.readAll(plugin))
            for (var pr : ed.players())
                if (pr.uuid().equals(id) && ed.championTeamId() != null && ed.championTeamId().equals(pr.teamId())) n++;
        return n;
    }

    // ── 154: friends ──────────────────────────────────────────────────────────

    private void friend(CommandSender s, String[] a) {
        if (!(s instanceof Player p)) { s.sendMessage(tr(s, "sx.players-only")); return; }
        var fb = plugin.getStatsHub().friends;
        String sub = a.length == 0 ? "list" : a[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "add", "remove" -> {
                if (a.length < 2) { s.sendMessage(tr(s, "sx.friend-usage")); return; }
                UUID other = resolve(a[1]);
                if (other == null) { s.sendMessage(tr(s, "sx.unknown-player", a[1])); return; }
                String name = PlayerNames.orShort(other);
                if (sub.equals("add")) {
                    String err = fb.add(p.getUniqueId(), other);
                    s.sendMessage(err == null ? tr(s, "sx.friend-added", name) : tr(s, "sx.friend-" + err, name));
                } else {
                    s.sendMessage(fb.remove(p.getUniqueId(), other) ? tr(s, "sx.friend-removed", name) : tr(s, "sx.friend-not", name));
                }
                plugin.getStatsHub().markDirty();
            }
            case "list" -> {
                var list = fb.of(p.getUniqueId());
                if (list.isEmpty()) { s.sendMessage(tr(s, "sx.friend-none")); return; }
                s.sendMessage(tr(s, "sx.friend-header", list.size()));
                for (UUID f : list) {
                    boolean on = Bukkit.getPlayer(f) != null;
                    var team = plugin.getTeamManager().getTeamByPlayer(f);
                    var pd = plugin.getPlayerDataManager().getOrCreate(f, PlayerNames.orShort(f));
                    s.sendMessage(tr(s, "sx.friend-line", (on ? "§a● " : "§8● ") + "§f" + PlayerNames.orShort(f),
                            team != null ? team.getColor() + team.getDisplayName() : "§8-", pd.getPoints()));
                }
            }
            default -> s.sendMessage(tr(s, "sx.friend-usage"));
        }
    }

    // ── 81: goals ─────────────────────────────────────────────────────────────

    private void goal(CommandSender s, String[] a) {
        if (!(s instanceof Player p)) { s.sendMessage(tr(s, "sx.players-only")); return; }
        var goals = plugin.getStatsHub().goals;
        String sub = a.length == 0 ? "list" : a[0].toLowerCase(Locale.ROOT);
        UUID id = p.getUniqueId();
        switch (sub) {
            case "set" -> {
                PersonalGoals.Kind k = a.length > 1 ? PersonalGoals.Kind.parse(a[1]) : null;
                int target;
                try { target = a.length > 2 ? Integer.parseInt(a[2]) : 0; } catch (NumberFormatException e) { target = 0; }
                String err = goals.set(id, k, target);
                if (err != null) { s.sendMessage(tr(s, "sx.goal-" + err)); return; }
                var pd = plugin.getPlayerDataManager().getOrCreate(id, p.getName());
                goals.onPoints(id, pd.getPoints());                 // a goal that is reached already is reported straight away
                s.sendMessage(tr(s, "sx.goal-set", tr(s, "sx.goal.kind." + k.id), target));
                plugin.getStatsHub().markDirty();
            }
            case "remove" -> {
                PersonalGoals.Kind k = a.length > 1 ? PersonalGoals.Kind.parse(a[1]) : null;
                if (k == null) { s.sendMessage(tr(s, "sx.goal-usage")); return; }
                goals.remove(id, k);
                s.sendMessage(tr(s, "sx.goal-removed", tr(s, "sx.goal.kind." + k.id)));
                plugin.getStatsHub().markDirty();
            }
            case "clear" -> {
                goals.clear(id);
                s.sendMessage(tr(s, "sx.goal-cleared"));
                plugin.getStatsHub().markDirty();
            }
            case "list" -> {
                var list = goals.goalsOf(id);
                if (list.isEmpty()) { s.sendMessage(tr(s, "sx.goal-none")); s.sendMessage(tr(s, "sx.goal-usage")); return; }
                var st = goals.stats(id);
                var pd = plugin.getPlayerDataManager().getOrCreate(id, p.getName());
                st = st.withPoints(pd.getPoints());
                s.sendMessage(tr(s, "sx.goal-header"));
                for (var g : list) {
                    int prog = g.progress(st);
                    s.sendMessage(tr(s, "sx.goal-line", g.reached(st) ? "§a✔" : "§7•", tr(s, "sx.goal.kind." + g.kind().id), prog, g.target(),
                            bar(prog, g.target())));
                }
            }
            default -> s.sendMessage(tr(s, "sx.goal-usage"));
        }
    }

    private static String bar(int v, int max) {
        int n = max <= 0 ? 0 : (int) Math.round(10.0 * Math.min(v, max) / max);
        return "§a" + "█".repeat(n) + "§8" + "█".repeat(10 - n);
    }

    // ── 75 + 450: heatmap ─────────────────────────────────────────────────────

    private void heat(CommandSender s) { plugin.getStatsHub().sendHeat(s); }

    // ── 211: export ───────────────────────────────────────────────────────────

    private void export(CommandSender s, String[] a) {
        UUID id;
        if (a.length > 0 && s.hasPermission("kmc.admin")) { id = resolve(a[0]); if (id == null) { s.sendMessage(tr(s, "sx.unknown-player", a[0])); return; } }
        else if (s instanceof Player p) id = p.getUniqueId();
        else { s.sendMessage(tr(s, "sx.players-only")); return; }
        String name = PlayerNames.orShort(id);
        PlayerData pd = plugin.getPlayerDataManager().getOrCreate(id, name);
        List<String> lines = new ArrayList<>();
        var team = plugin.getTeamManager().getTeamByPlayer(id);
        lines.add(new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date()));
        lines.add("");
        lines.add("Team: " + (team != null ? team.getDisplayName() : "-"));
        lines.add("Points: " + pd.getPoints() + "    Wins: " + pd.getWins() + "    Kills: " + pd.getKills() + "    Deaths: " + pd.getDeaths());
        lines.add("Games played: " + pd.getGamesPlayed() + "    Best win streak: " + pd.getBestWinStreak());
        int[] m = plugin.getTournamentDataStore().getMedals(id);
        lines.add("Medals: gold " + m[0] + ", silver " + m[1] + ", bronze " + m[2] + "    Titles: " + titles(id));
        lines.add("");
        lines.add("Personal records per game");
        var list = plugin.getStatsHub().records.personal(id);
        if (list.isEmpty()) lines.add("  (none yet)");
        for (var e : list) {
            var rec = plugin.getStatsHub().records.record(e.getKey());
            lines.add("  " + gameName(e.getKey()) + ": best " + e.getValue().best() + ", total " + e.getValue().total() + " in "
                    + e.getValue().plays() + " games" + (rec != null && rec.uuid().equals(id) ? "  (game record!)" : ""));
        }
        var goals = plugin.getStatsHub().goals.goalsOf(id);
        if (!goals.isEmpty()) {
            lines.add("");
            lines.add("Goals this tournament");
            var st = plugin.getStatsHub().goals.stats(id).withPoints(pd.getPoints());
            for (var g : goals) lines.add("  " + g.kind().id + " " + g.target() + ": " + g.progress(st) + "/" + g.target() + (g.reached(st) ? "  reached" : ""));
        }
        File dir = new File(plugin.getDataFolder(), "exports");
        dir.mkdirs();
        String safe = name.replaceAll("[^A-Za-z0-9_]", "_");
        File f = new File(dir, safe + "-" + new SimpleDateFormat("yyyyMMdd-HHmm").format(new Date()) + ".pdf");
        try {
            Files.write(f.toPath(), SimplePdf.build("KMC profile: " + name, lines));
            // the newest export is also what the live web server hands out as /export/<name>.pdf
            Files.write(new File(dir, safe + ".pdf").toPath(), SimplePdf.build("KMC profile: " + name, lines));
            s.sendMessage(tr(s, "sx.export-done", "plugins/KMCCore/exports/" + f.getName()));
            int port = plugin.getConfig().getInt("live-api.port", 8765);
            if (plugin.getConfig().getBoolean("live-api.enabled", false)) s.sendMessage(tr(s, "sx.export-link", port, safe));
        } catch (IOException e) {
            s.sendMessage(tr(s, "sx.export-failed", e.getMessage()));
        }
    }

    // ── tab completion ────────────────────────────────────────────────────────

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] a) {
        String name = c.getName().toLowerCase(Locale.ROOT);
        String last = a.length == 0 ? "" : a[a.length - 1].toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        switch (name) {
            case "kmcgamerank" -> plugin.getGameManager().getAllGames().forEach(g -> out.add(g.getId()));
            case "kmcfriend" -> {
                if (a.length == 1) out.addAll(List.of("add", "remove", "list"));
                else Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
            }
            case "kmcgoal" -> {
                if (a.length == 1) out.addAll(List.of("list", "set", "remove", "clear"));
                else if (a.length == 2) for (var k : PersonalGoals.Kind.values()) out.add(k.id);
            }
            case "kmccompare", "kmcmyrecords", "kmcexport" -> Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
            default -> { }
        }
        return out.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(last)).collect(Collectors.toList());
    }
}
