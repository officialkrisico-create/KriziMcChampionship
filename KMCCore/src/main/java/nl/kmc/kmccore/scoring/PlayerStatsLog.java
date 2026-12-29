package nl.kmc.kmccore.scoring;

import java.util.*;

/**
 * What every player did in every game of every tournament: one row per player per game, kept for good. From these rows come the totals per
 * player. Pure data (no Bukkit); {@link StatsHub} fills it and writes both tables as csv files that open in Excel.
 */
public final class PlayerStatsLog {

    /** {@code points} is what counted for the tournament, {@code base} the same without multiplier and comeback bonus: use that to compare games. */
    public record Row(long tournament, int edition, int game, long time, String gameId, UUID player, String name, String team,
                      int place, int players, int points, int base, int kills, int deaths) { }

    /** Everything of one player together. */
    public record Total(UUID player, String name, int tournaments, int games, int wins, int podiums, int points, int base, int bestGame,
                        double averagePlace, int kills, int deaths, String bestGameId) {
        public double perGame() { return games == 0 ? 0 : (double) base / games; }
        public double killsPerDeath() { return deaths == 0 ? kills : (double) kills / deaths; }
    }

    private static final String HEAD = "toernooi;editie;gamenummer;tijd;game;uuid;speler;team;plek;spelers;punten;punten_zonder_multiplier;kills;keer_uitgeschakeld";
    private static final String TOTAL_HEAD = "speler;toernooien;games;gewonnen;podiumplekken;punten;punten_zonder_multiplier;gemiddeld_per_game;"
            + "beste_game;beste_game_punten;gemiddelde_plek;kills;keer_uitgeschakeld;kills_per_keer_uit;uuid";

    private final List<Row> rows = new ArrayList<>();

    public synchronized List<Row> rows() { return List.copyOf(rows); }

    /** Books one finished game. A game that is played again replaces the earlier result, and everything booked after it. */
    public synchronized void book(long tournament, int game, List<Row> results) {
        int edition = results.isEmpty() ? -1 : results.get(0).edition();
        long now = results.isEmpty() ? 0 : results.get(0).time();
        // a rerun of the very first game gives the tournament another start time: the edition of the same evening is the same tournament
        rows.removeIf(r -> r.game() >= game && (r.tournament() == tournament || (r.edition() == edition && now - r.time() < 12 * 3600_000L)));
        rows.addAll(results);
    }

    public synchronized List<Row> of(UUID player) { return rows.stream().filter(r -> r.player().equals(player)).toList(); }

    /** All players, best first (points without multiplier). */
    public synchronized List<Total> totals() {
        Map<UUID, List<Row>> by = new LinkedHashMap<>();
        for (Row r : rows) by.computeIfAbsent(r.player(), k -> new ArrayList<>()).add(r);
        List<Total> out = new ArrayList<>();
        by.forEach((id, l) -> out.add(total(id, l)));
        out.sort(Comparator.comparingInt(Total::base).reversed().thenComparing(Total::name, String.CASE_INSENSITIVE_ORDER));
        return out;
    }

    /** The totals of one player, or null when nothing was ever booked. */
    public Total total(UUID player) {
        List<Row> l = of(player);
        return l.isEmpty() ? null : total(player, l);
    }

    private static Total total(UUID id, List<Row> l) {
        int wins = 0, podiums = 0, points = 0, base = 0, kills = 0, deaths = 0, places = 0;
        Set<Long> tournaments = new HashSet<>();
        Row best = l.get(0);
        for (Row r : l) {
            tournaments.add(r.tournament());
            if (r.place() == 1) wins++;
            if (r.place() <= 3) podiums++;
            points += r.points(); base += r.base(); kills += r.kills(); deaths += r.deaths(); places += r.place();
            if (r.base() > best.base()) best = r;
        }
        return new Total(id, l.get(l.size() - 1).name(), tournaments.size(), l.size(), wins, podiums, points, base, best.base(),
                (double) places / l.size(), kills, deaths, best.gameId());
    }

    // ── csv ───────────────────────────────────────────────────────────────────

    public synchronized List<String> toCsv() {
        List<String> out = new ArrayList<>(List.of(HEAD));
        for (Row r : rows)
            out.add(r.tournament() + ";" + r.edition() + ";" + r.game() + ";" + r.time() + ";" + esc(r.gameId()) + ";" + r.player() + ";" + esc(r.name())
                    + ";" + esc(r.team()) + ";" + r.place() + ";" + r.players() + ";" + r.points() + ";" + r.base() + ";" + r.kills() + ";" + r.deaths());
        return out;
    }

    public List<String> totalsCsv() {
        List<String> out = new ArrayList<>(List.of(TOTAL_HEAD));
        for (Total t : totals())
            out.add(esc(t.name()) + ";" + t.tournaments() + ";" + t.games() + ";" + t.wins() + ";" + t.podiums() + ";" + t.points() + ";" + t.base() + ";"
                    + dec(t.perGame()) + ";" + esc(t.bestGameId()) + ";" + t.bestGame() + ";" + dec(t.averagePlace()) + ";" + t.kills() + ";" + t.deaths()
                    + ";" + dec(t.killsPerDeath()) + ";" + t.player());
        return out;
    }

    /** Reads what {@link #toCsv} wrote; a line that can not be read is skipped. */
    public static PlayerStatsLog fromCsv(List<String> lines) {
        PlayerStatsLog log = new PlayerStatsLog();
        for (String line : lines) {
            String[] p = line.split(";", -1);
            if (p.length < 14) continue;
            try {
                log.rows.add(new Row(Long.parseLong(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]), Long.parseLong(p[3]), p[4], UUID.fromString(p[5]),
                        p[6], p[7], Integer.parseInt(p[8]), Integer.parseInt(p[9]), Integer.parseInt(p[10]), Integer.parseInt(p[11]),
                        Integer.parseInt(p[12]), Integer.parseInt(p[13])));
            } catch (IllegalArgumentException ignored) { }       // the header, or a damaged line
        }
        return log;
    }

    private static String dec(double d) { return String.format(Locale.ROOT, "%.1f", d).replace('.', ','); }     // Dutch Excel reads a comma

    private static String esc(String s) { return s == null ? "" : s.replace(';', ',').replace('\n', ' '); }
}
