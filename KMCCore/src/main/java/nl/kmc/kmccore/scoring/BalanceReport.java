package nl.kmc.kmccore.scoring;

import nl.kmc.kmccore.scoring.PointsLedger.Entry;
import nl.kmc.kmccore.scoring.PointsLedger.GameInfo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntUnaryOperator;

/**
 * Numbers behind {@code /kmcbalance}: how much a game really paid (from the points ledger), whether it paid far more or less than the
 * other games, the standings after each game as a chart, and what a game can pay at most for a number of players. No Bukkit, so it is
 * unit-testable.
 */
public final class BalanceReport {

    private BalanceReport() { }

    /** What one game paid. {@code maxPlayer} is the best earner, {@code total} counts everything including team-only bonuses. */
    public record GameStats(int seq, String gameId, int players, int total, double average, int median, int maxPoints, String maxPlayer) {}

    public static GameStats statsOf(GameInfo game, List<Entry> allEntries) {
        Map<UUID, Integer> perPlayer = new HashMap<>();
        Map<UUID, String> names = new HashMap<>();
        int total = 0;
        for (Entry e : allEntries) {
            if (e.gameSeq() != game.seq()) continue;
            total += e.points();
            if (e.player() != null) {
                perPlayer.merge(e.player(), e.points(), Integer::sum);
                if (e.playerName() != null) names.put(e.player(), e.playerName());
            }
        }
        List<Integer> values = new ArrayList<>(perPlayer.values());
        values.sort(Comparator.naturalOrder());
        int median = values.isEmpty() ? 0 : values.get(values.size() / 2);
        int max = 0;
        String maxName = "";
        for (var p : perPlayer.entrySet()) if (p.getValue() > max) { max = p.getValue(); maxName = names.getOrDefault(p.getKey(), "?"); }
        double avg = values.isEmpty() ? 0 : values.stream().mapToInt(Integer::intValue).average().orElse(0);
        return new GameStats(game.seq(), game.gameId(), perPlayer.size(), total, avg, median, max, maxName);
    }

    public static List<GameStats> allStats(List<GameInfo> games, List<Entry> entries) {
        List<GameStats> out = new ArrayList<>();
        for (GameInfo g : games) out.add(statsOf(g, entries));
        return out;
    }

    /** How many times the average of the OTHER games this game paid in total; 0 when there is nothing to compare with. */
    public static double ratioToOthers(GameStats game, List<GameStats> all) {
        double sum = 0;
        int n = 0;
        for (GameStats g : all) if (g.seq() != game.seq() && g.total() > 0) { sum += g.total(); n++; }
        return n == 0 || sum <= 0 ? 0 : game.total() / (sum / n);
    }

    /** "paid 1.9x as much as the rest" / "only 0.4x": the words for a ratio, or empty when it is in the normal range. */
    public static String verdict(double ratio, double warnHigh) {
        if (ratio <= 0) return "";
        if (ratio >= warnHigh) return "veel meer dan de rest";
        if (ratio <= 1.0 / warnHigh) return "veel minder dan de rest";
        return "";
    }

    // ── Standings after each game ─────────────────────────────────────────────

    /** Per team the cumulative points after each game, in the order the games were played. */
    public static Map<String, List<Integer>> cumulativeByTeam(List<GameInfo> games, List<Entry> entries) {
        Map<String, List<Integer>> out = new LinkedHashMap<>();
        Map<String, Integer> running = new LinkedHashMap<>();
        for (Entry e : entries) if (e.teamId() != null) running.putIfAbsent(e.teamId(), 0);
        for (String t : running.keySet()) out.put(t, new ArrayList<>());
        for (GameInfo g : games) {
            for (Entry e : entries) if (e.gameSeq() == g.seq() && e.teamId() != null) running.merge(e.teamId(), e.points(), Integer::sum);
            for (var t : running.entrySet()) out.get(t.getKey()).add(t.getValue());
        }
        return out;
    }

    /** A team that climbed {@code places} places in the standings by one game. */
    public record Climb(String teamId, int places) {}

    /**
     * The team that climbed the most places in the standings through game number {@code gameIndex} (0-based, in play order), compared with
     * the standings just before it; null when nobody climbed or there is no earlier game to compare with.
     */
    public static Climb biggestClimber(Map<String, List<Integer>> cumulative, int gameIndex) {
        if (gameIndex < 1) return null;
        Map<String, Integer> before = ranks(cumulative, gameIndex - 1), after = ranks(cumulative, gameIndex);
        Climb best = null;
        for (var t : after.entrySet()) {
            Integer b = before.get(t.getKey());
            if (b == null) continue;
            int places = b - t.getValue();
            if (places > 0 && (best == null || places > best.places())) best = new Climb(t.getKey(), places);
        }
        return best;
    }

    private static Map<String, Integer> ranks(Map<String, List<Integer>> cumulative, int index) {
        List<String> order = new ArrayList<>();
        for (var t : cumulative.entrySet()) if (index < t.getValue().size()) order.add(t.getKey());
        order.sort((a, b) -> Integer.compare(cumulative.get(b).get(index), cumulative.get(a).get(index)));
        Map<String, Integer> out = new HashMap<>();
        for (int i = 0; i < order.size(); i++) out.put(order.get(i), i + 1);
        return out;
    }

    private static final char[] BARS = {'▁', '▂', '▃', '▄', '▅', '▆', '▇', '█'};

    /** A line of bars: every value as one block, scaled between {@code lo} and {@code hi}. */
    public static String spark(List<Integer> values, int lo, int hi) {
        StringBuilder sb = new StringBuilder();
        for (int v : values) {
            double f = hi <= lo ? 1 : (double) (v - lo) / (hi - lo);
            sb.append(BARS[(int) Math.round(Math.max(0, Math.min(1, f)) * (BARS.length - 1))]);
        }
        return sb.toString();
    }

    // ── Budget ───────────────────────────────────────────────────────────────

    /** The most a game can pay in placement points to {@code players} players: the sum of the points for places 1..players. */
    public static long placementPool(int players, IntUnaryOperator pointsForPlace) {
        long sum = 0;
        for (int p = 1; p <= players; p++) sum += pointsForPlace.applyAsInt(p);
        return sum;
    }
}
