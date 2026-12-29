package nl.kmc.kmccore.scoring;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The amounts of points.yml and the arithmetic that goes with them. Pure: no server, no database. See docs/PUNTEN.md. */
public record PointPlan(double start, double end, double last, double goldenExtra,
                        List<Integer> top, int fourth, int lastPlace, List<Integer> teamBonus, List<Integer> teamGame,
                        double potPerPlayer, int maxPlayer, int maxTeam) {

    public static PointPlan of(ConfigurationSection c) {
        return new PointPlan(c.getDouble("multiplier.start", 1), c.getDouble("multiplier.end", 2.5), c.getDouble("multiplier.last", 3),
                c.getDouble("multiplier.golden-extra", 0.5),
                list(c, "placement.top", List.of(350, 310, 280)), c.getInt("placement.fourth", 244), c.getInt("placement.last", 20),
                list(c, "team-bonus", List.of(270, 230, 190, 160, 130, 100, 70, 50)), list(c, "team-game", List.of(1140, 960, 840, 760, 680, 620, 540, 420)),
                c.getDouble("action-pot.per-player", 62.5), c.getInt("action-pot.max-player", 200), c.getInt("action-pot.max-team", 500));
    }

    private static List<Integer> list(ConfigurationSection c, String key, List<Integer> fallback) {
        List<Integer> l = c.getIntegerList(key);
        return l.isEmpty() ? fallback : List.copyOf(l);
    }

    // ── The build-up of the tournament ────────────────────────────────────────

    /** Even steps from {@code start} to {@code end}, and {@code last} for the last round. A tournament of one round pays the plain points. */
    public double multiplier(int round, int rounds) {
        if (rounds <= 1) return start;
        if (round >= rounds) return last;
        if (rounds == 2 || round <= 1) return start;
        return Math.round((start + (end - start) * (round - 1) / (rounds - 2)) * 20) / 20.0;       // steps of 0.05: a number people can read
    }

    public double golden(double multiplier) { return Math.max(multiplier, Math.min(last, multiplier + goldenExtra)); }

    // ── Places ────────────────────────────────────────────────────────────────

    /** What place {@code place} of {@code players} pays. With fewer players the steps are bigger; the last place always pays the least. */
    public double placement(int place, int players) {
        if (place < 1 || players < 1) return 0;
        if (place > players) return lastPlace;
        if (players > top.size() + 4) {
            if (place <= top.size()) return top.get(place - 1);
            int from = top.size() + 1;
            return fourth + (lastPlace - fourth) * (double) (place - from) / (players - from);
        }
        int first = top.isEmpty() ? fourth : top.get(0);
        return players == 1 ? first : first + (lastPlace - first) * (double) (place - 1) / (players - 1);
    }

    public int teamBonus(int place) { return at(teamBonus, place); }

    public int teamGame(int place) { return at(teamGame, place); }

    private static int at(List<Integer> l, int place) { return place < 1 || l.isEmpty() ? 0 : l.get(Math.min(place, l.size()) - 1); }

    // ── Sharing a pot ─────────────────────────────────────────────────────────

    /**
     * Shares {@code pot} in proportion to what everybody earned, with at most {@code cap} for one. What is left because of the cap goes to the
     * others. The parts are whole numbers and together exactly the pot, unless everybody is at the cap.
     */
    public static <K> Map<K, Integer> share(Map<K, Double> earned, double pot, double cap) {
        Map<K, Double> exact = new LinkedHashMap<>();
        Map<K, Double> open = new LinkedHashMap<>();
        for (var e : earned.entrySet()) { exact.put(e.getKey(), 0.0); if (e.getValue() > 0) open.put(e.getKey(), e.getValue()); }
        double left = pot;
        while (!open.isEmpty() && left > 1e-9) {
            double sum = open.values().stream().mapToDouble(Double::doubleValue).sum(), rate = left / sum;
            List<K> full = new ArrayList<>();
            for (var e : open.entrySet()) if (e.getValue() * rate >= cap) full.add(e.getKey());
            if (full.isEmpty()) { for (var e : open.entrySet()) exact.put(e.getKey(), e.getValue() * rate); break; }
            for (K k : full) { exact.put(k, cap); left -= cap; open.remove(k); }
        }
        return whole(exact);
    }

    /** Rounds the parts so that they still add up: the biggest remainders get the points that are left. */
    public static <K> Map<K, Integer> whole(Map<K, Double> exact) {
        Map<K, Integer> out = new LinkedHashMap<>();
        double sum = 0; int given = 0;
        for (var e : exact.entrySet()) { int n = (int) Math.floor(e.getValue() + 1e-9); out.put(e.getKey(), n); given += n; sum += e.getValue(); }
        List<Map.Entry<K, Double>> rest = new ArrayList<>(exact.entrySet());
        rest.sort(Comparator.comparingDouble((Map.Entry<K, Double> e) -> e.getValue() - Math.floor(e.getValue() + 1e-9)).reversed());
        int left = (int) Math.round(sum) - given;
        for (int i = 0; i < left && i < rest.size(); i++) out.merge(rest.get(i).getKey(), 1, Integer::sum);
        return out;
    }
}
