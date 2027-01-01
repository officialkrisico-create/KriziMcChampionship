package nl.kmc.kmccore.scoring;

import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.util.PlayerNames;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * The player-facing statistics that outlive one tournament: the records and rankings per game over all tournaments ({@link GameRecordBook}),
 * the friend lists ({@link FriendBook}) and the personal goals of the running tournament ({@link PersonalGoals}). Loads and saves their yaml files
 * and is told by the automation when a game is over, to book the results and announce records and reached goals.
 */
public final class StatsHub {

    private final KMCCore plugin;
    private final File recordsFile, friendsFile, goalsFile;
    public final GameRecordBook records;
    public final FriendBook friends;
    public final PersonalGoals goals;
    /** One row per player per game, over all tournaments. */
    public final PlayerStatsLog log;
    private final File statsDir;
    private boolean dirty;

    public StatsHub(KMCCore plugin) {
        this.plugin = plugin;
        File dir = plugin.getDataFolder();
        recordsFile = new File(dir, "game-records.yml");
        friendsFile = new File(dir, "friends.yml");
        goalsFile = new File(dir, "goals.yml");
        records = GameRecordBook.fromMap(section(recordsFile, "results"));
        friends = FriendBook.fromMap(section(friendsFile, "friends"));
        goals = PersonalGoals.fromMap(section(goalsFile, "goals"));
        statsDir = new File(dir, "statistics");
        log = readLog(new File(statsDir, "per-game.csv"));
    }

    private static Map<String, Object> section(File f, String key) {
        if (!f.isFile()) return null;
        var sec = YamlConfiguration.loadConfiguration(f).getConfigurationSection(key);
        return sec == null ? null : sec.getValues(true) == null ? null : toPlain(sec);
    }

    /** A yaml section as nested plain maps (what the books' fromMap methods read). */
    private static Map<String, Object> toPlain(org.bukkit.configuration.ConfigurationSection sec) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (String k : sec.getKeys(false)) {
            Object v = sec.get(k);
            out.put(k, v instanceof org.bukkit.configuration.ConfigurationSection s ? toPlain(s) : v);
        }
        return out;
    }

    public void markDirty() { dirty = true; }

    /** Writes the files that changed. */
    public synchronized void flush() {
        if (!dirty) return;
        dirty = false;
        keepOldRecords();
        save(recordsFile, "results", records.toMap());
        write("per-game.csv", log.toCsv());
        write("players.csv", log.totalsCsv());
        save(friendsFile, "friends", friends.toMap());
        save(goalsFile, "goals", goals.toMap());
    }

    private PlayerStatsLog readLog(File f) {
        try { if (f.isFile()) return PlayerStatsLog.fromCsv(java.nio.file.Files.readAllLines(f.toPath())); }
        catch (IOException e) {
            File kept = new File(f.getPath() + ".unreadable");       // never write an empty table over one that could not be read
            plugin.getLogger().warning("Could not read " + f.getName() + " (" + e.getMessage() + "); it is kept as " + kept.getName());
            if (!f.renameTo(kept)) plugin.getLogger().warning("Could not rename " + f.getName());
        }
        return new PlayerStatsLog();
    }

    private void write(String name, List<String> lines) {
        try {
            java.nio.file.Files.createDirectories(statsDir.toPath());
            var tmp = statsDir.toPath().resolve(name + ".tmp");
            java.nio.file.Files.write(tmp, lines);
            java.nio.file.Files.move(tmp, statsDir.toPath().resolve(name), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not write statistics/" + name + " (is it open in Excel?): " + e.getMessage());
            dirty = true;                                             // the next flush tries again
        }
    }

    /** Records used to be kept with the multiplier of the round in them, so they can not be compared with the new ones: that file is kept under another name. */
    private void keepOldRecords() {
        File old = new File(recordsFile.getParentFile(), "game-records-old.yml");
        if (recordsFile.isFile() && !old.exists() && section(recordsFile, "games") != null && !recordsFile.renameTo(old))
            plugin.getLogger().warning("Could not keep the old game records as " + old.getName());
    }

    private void save(File f, String key, Map<String, Object> data) {
        YamlConfiguration y = new YamlConfiguration();
        y.set(key, data);
        try { y.save(f); }
        catch (IOException e) { plugin.getLogger().warning("Could not save " + f.getName() + ": " + e.getMessage()); }
    }

    /** A new tournament: personal goals and the counted stats start over (records and friends stay). */
    public void onTournamentStart() {
        goals.resetAll();
        markDirty();
    }

    // ── A game is over ────────────────────────────────────────────────────────

    /**
     * Books the finished game (ledger sequence {@code seq}): every scorer's result goes into the record book and the goals; personal bests, game records
     * and reached goals are announced a few seconds after the score report.
     */
    public void onGameFinished(int seq, String gameName) {
        var info = plugin.getPointsLedger().game(seq);
        if (info == null) return;
        var entries = plugin.getPointsLedger().forGame(seq);
        var byPlayer = PointsLedger.byPlayer(entries);
        Map<UUID, Integer> base = new HashMap<>();
        for (var e : entries) if (e.player() != null) base.merge(e.player(), e.base(), Integer::sum);
        bookLog(info, byPlayer, base);
        long now = System.currentTimeMillis();
        int place = 0;
        for (var e : byPlayer.entrySet()) {
            place++;
            UUID id = e.getKey();
            int pts = e.getValue();
            String name = PlayerNames.orShort(id);
            var outcome = records.record(info.gameId(), id, name, base.getOrDefault(id, 0), now);
            var pd = plugin.getPlayerDataManager().get(id);
            var reached = goals.onGame(id, pd != null ? pd.getPoints() : pts, pts, place);
            if (outcome == null && reached.isEmpty()) continue;
            markDirty();
            final var out = outcome;
            final int fp = base.getOrDefault(id, 0);
            Bukkit.getScheduler().runTaskLater(plugin, () -> announce(id, name, gameName, fp, out, reached),
                    ScoreReport.PERSONAL_AT + 60L);
        }
    }

    /** One row for everybody who played: the scorers in order, then the team members who are here and got nothing. */
    private void bookLog(PointsLedger.GameInfo info, Map<UUID, Integer> points, Map<UUID, Integer> base) {
        Map<UUID, Integer> kills = count(info.seq(), "kill"), deaths = count(info.seq(), "death");
        Set<UUID> everybody = new LinkedHashSet<>(points.keySet());
        for (Player p : Bukkit.getOnlinePlayers()) if (plugin.getTeamManager().getTeamByPlayer(p.getUniqueId()) != null) everybody.add(p.getUniqueId());
        long tournament = plugin.getPointsLedger().games().get(0).startedMs(), now = System.currentTimeMillis();
        int edition = plugin.getTournamentManager().getEventNumber();
        List<PlayerStatsLog.Row> rows = new ArrayList<>();
        int i = 0, place = 0, last = -1;
        for (UUID id : everybody) {
            int pts = points.getOrDefault(id, 0);
            i++;
            if (pts != last) { place = pts == 0 ? everybody.size() : i; last = pts; }      // the same points = the same place
            KMCTeam t = plugin.getTeamManager().getTeamByPlayer(id);
            rows.add(new PlayerStatsLog.Row(tournament, edition, info.seq(), now, info.gameId(), id, PlayerNames.orShort(id), t == null ? "" : t.getDisplayName(),
                    place, everybody.size(), pts, base.getOrDefault(id, 0), kills.getOrDefault(id, 0), deaths.getOrDefault(id, 0)));
        }
        log.book(tournament, info.seq(), rows);
        markDirty();
    }

    /** How often each player has this highlight in one game. */
    public Map<UUID, Integer> count(int seq, String category) {
        Map<UUID, Integer> out = new HashMap<>();
        for (var h : plugin.getPointsLedger().highlights())
            if (h.gameSeq() == seq && h.player() != null && category.equals(h.category())) out.merge(h.player(), h.value(), Integer::sum);
        return out;
    }

    private void announce(UUID id, String name, String gameName, int pts, GameRecordBook.Outcome o, List<PersonalGoals.Goal> reached) {
        var lm = plugin.getLanguageManager();
        Player p = Bukkit.getPlayer(id);
        if (o != null && o.gameRecord() && o.previousRecord() > 0) {
            if (plugin.getLivingLobby() != null) plugin.getLivingLobby().onRecord();
            for (Player v : Bukkit.getOnlinePlayers())
                v.sendMessage(lm.tr(v, "sx.new-record", gameName, name, pts, o.previousRecord(),
                        o.previousHolder() == null ? "" : " " + lm.tr(v, "sx.by", o.previousHolder())));
        } else if (o != null && o.personalBest() && p != null) {
            p.sendMessage(lm.tr(p, "sx.new-pb", gameName, pts, o.previousBest()));
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.4f);
        }
        if (p != null) {
            for (var g : reached) {
                p.sendMessage(lm.tr(p, "sx.goal-reached", lm.tr(p, "sx.goal.kind." + g.kind().id), g.target()));
                p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.2f);
            }
        }
    }

    /** The heatmap of this tournament as chat lines for one viewer (also used in the end-of-tournament report). */
    public void sendHeat(org.bukkit.command.CommandSender s) {
        var lm = plugin.getLanguageManager();
        var h = heat();
        if (h.colNames().isEmpty()) { s.sendMessage(lm.tr(s, "sx.heat-empty")); return; }
        s.sendMessage(lm.tr(s, "sx.heat-header"));
        for (String line : HeatMap.chat(h.rowLabels(), h.values())) s.sendMessage("  " + line);
        StringBuilder legend = new StringBuilder();
        for (int i = 0; i < h.colNames().size(); i++) legend.append("§8").append((i + 1) % 10).append(" §7").append(h.colNames().get(i)).append("  ");
        s.sendMessage("  " + legend.toString().trim());
        s.sendMessage(lm.tr(s, "sx.heat-legend"));
    }

    /** A player's goals of this tournament with progress; false when there are none. */
    public boolean sendGoals(Player p) {
        var lm = plugin.getLanguageManager();
        var list = goals.goalsOf(p.getUniqueId());
        if (list.isEmpty()) return false;
        var pd = plugin.getPlayerDataManager().getOrCreate(p.getUniqueId(), p.getName());
        var st = goals.stats(p.getUniqueId()).withPoints(pd.getPoints());
        p.sendMessage(lm.tr(p, "sx.goal-header"));
        for (var g : list) {
            int prog = g.progress(st);
            int n = g.target() <= 0 ? 0 : (int) Math.round(10.0 * Math.min(prog, g.target()) / g.target());
            p.sendMessage(lm.tr(p, "sx.goal-line", g.reached(st) ? "§a✔" : "§7•", lm.tr(p, "sx.goal.kind." + g.kind().id), prog, g.target(),
                    "§a" + "█".repeat(n) + "§8" + "█".repeat(10 - n)));
        }
        return true;
    }

    // ── Heatmap data ──────────────────────────────────────────────────────────

    /** Rows = teams (best first), columns = the games of this tournament in order: the points every team earned in every game. */
    public record Heat(List<String> rowNames, List<String> rowLabels, List<String> colNames, int[][] values) {}

    public Heat heat() {
        var ledger = plugin.getPointsLedger();
        var games = ledger.games();
        List<KMCTeam> teams = new ArrayList<>(plugin.getTeamManager().getAllTeams());
        teams.sort((a, b) -> Integer.compare(b.getPoints(), a.getPoints()));
        int[][] v = new int[teams.size()][games.size()];
        List<String> cols = new ArrayList<>();
        for (int c = 0; c < games.size(); c++) {
            var g = games.get(c);
            var gm = plugin.getGameManager().getGame(g.gameId());
            cols.add(gm != null ? gm.getDisplayName() : g.gameId());
            var byTeam = PointsLedger.byTeam(ledger.forGame(g.seq()));
            for (int r = 0; r < teams.size(); r++) v[r][c] = byTeam.getOrDefault(teams.get(r).getId(), 0);
        }
        List<String> plain = new ArrayList<>(), coloured = new ArrayList<>();
        for (KMCTeam t : teams) { plain.add(t.getDisplayName()); coloured.add(t.getColor() + t.getDisplayName()); }
        return new Heat(plain, coloured, cols, v);
    }
}
