package nl.kmc.kmccore.scoring;

import nl.kmc.kmccore.scoring.PointsLedger.Entry;
import nl.kmc.kmccore.scoring.PointsLedger.GameInfo;
import nl.kmc.kmccore.scoring.PointsLedger.Highlight;

import java.util.*;

/**
 * Works out the end-of-tournament awards from the points ledger and the highlights the games reported.
 * Pure logic (no Bukkit) so it can be unit-tested.
 *
 * <p>Personal: {@code mvp}, {@code killer}, {@code winner} (most game wins), {@code consistent},
 * {@code clutch}, {@code racer}, {@code parkour}, {@code teammate}, {@code allrounder}, {@code survivor}, {@code best_game}, {@code game_mvp},
 * {@code gravity} (knocked out most often, a joke).<br>
 * Team: {@code team_wins}, {@code team_consistent}, {@code team_comeback}.
 */
public final class AwardsEngine {

    private AwardsEngine() {}

    public record Award(String id, boolean teamAward, UUID player, String name, String teamId,
                        double value, List<Standing> runnersUp) {}

    /** A runner-up (player uuid or team id) with its value. */
    public record Standing(UUID player, String name, String teamId, double value) {}

    /** At least this many games with points before "consistent" can be awarded. */
    public static final int MIN_GAMES_CONSISTENT = 3;
    /** At least this many games with points before "improved" can be awarded. */
    public static final int MIN_GAMES_IMPROVED = 4;

    public static List<Award> compute(List<Entry> entries, List<Highlight> highlights, List<GameInfo> games) {
        List<Award> out = new ArrayList<>();
        Map<UUID, String> names = new HashMap<>();
        Map<UUID, String> teamOf = new HashMap<>();
        for (Entry e : entries) {
            if (e.player() == null) continue;
            if (e.playerName() != null) names.put(e.player(), e.playerName());
            if (e.teamId() != null) teamOf.put(e.player(), e.teamId());
        }
        for (Highlight h : highlights) {
            if (h.player() == null) continue;
            if (h.playerName() != null) names.putIfAbsent(h.player(), h.playerName());
            if (h.teamId() != null) teamOf.putIfAbsent(h.player(), h.teamId());
        }

        // ── Personal ───────────────────────────────────────────────────────────
        add(out, personal("mvp", sumPoints(entries, null), names, teamOf));

        Map<UUID, Double> kills = new HashMap<>();
        for (Highlight h : highlights)                                                   // every counted kill, also in games that do not pay for it
            if (h.player() != null && "kill".equals(h.category())) kills.merge(h.player(), (double) h.value(), Double::sum);
        if (kills.isEmpty()) for (Entry e : entries)
            if (e.player() != null && "KILL".equals(nl.kmc.core.points.PointActions.kind(e.reason()))) kills.merge(e.player(), 1.0, Double::sum);
        add(out, personal("killer", kills, names, teamOf));

        Map<UUID, Double> gameWins = new HashMap<>();
        for (GameInfo g : games) {
            UUID best = null; int bestPts = 0;
            Map<UUID, Integer> perPlayer = new HashMap<>();
            for (Entry e : entries) {
                if (e.gameSeq() == g.seq() && e.player() != null) perPlayer.merge(e.player(), e.points(), Integer::sum);
            }
            for (var p : perPlayer.entrySet()) {
                if (p.getValue() > bestPts) { bestPts = p.getValue(); best = p.getKey(); }
            }
            if (best != null) gameWins.merge(best, 1.0, Double::sum);
        }
        add(out, personal("winner", gameWins, names, teamOf));

        // Most consistent: the smallest spread for the size of the scores. Only the better half counts: always last is not a prize.
        // Without the multiplier (base): otherwise everybody "improves" just because later games pay more.
        Map<UUID, List<Integer>> perGame = new HashMap<>();
        Map<UUID, Double> share = new HashMap<>(), places = new HashMap<>();
        Map<UUID, Integer> placed = new HashMap<>();
        for (GameInfo g : games) {
            Map<UUID, Integer> m = new HashMap<>();
            for (Entry e : entries) {
                if (e.gameSeq() == g.seq() && e.player() != null) m.merge(e.player(), e.base(), Integer::sum);
            }
            int all = m.values().stream().mapToInt(Integer::intValue).sum();
            for (var p : m.entrySet()) {
                long better = m.values().stream().filter(v -> v > p.getValue()).count();
                places.merge(p.getKey(), better + 1.0, Double::sum);
                placed.merge(p.getKey(), 1, Integer::sum);
                if (all > 0 && m.size() >= 4) share.merge(p.getKey(), Math.round(1000.0 * p.getValue() / all) / 10.0, Math::max);
            }
            for (var p : m.entrySet()) perGame.computeIfAbsent(p.getKey(), k -> new ArrayList<>()).add(p.getValue());
        }
        double middle = median(perGame.values().stream().filter(v -> v.size() >= MIN_GAMES_CONSISTENT).map(AwardsEngine::average).toList());
        Map<UUID, Double> spread = new HashMap<>();
        for (var p : perGame.entrySet()) {
            if (p.getValue().size() >= MIN_GAMES_CONSISTENT && average(p.getValue()) > 0 && average(p.getValue()) >= middle)
                spread.put(p.getKey(), relativeSpread(p.getValue()));
        }
        add(out, personalLowest("consistent", spread, names, teamOf));

        // Most improved: the biggest rise of the average per game from the first half of the games to the second half.
        add(out, personal("improved", improvement(perGame), names, teamOf));

        // All-rounder: the best average place over at least half of the games.
        int enough = Math.max(MIN_GAMES_CONSISTENT, (games.size() + 1) / 2);
        Map<UUID, Double> average = new HashMap<>();
        for (var p : places.entrySet())
            if (placed.get(p.getKey()) >= enough) average.put(p.getKey(), Math.round(10.0 * p.getValue() / placed.get(p.getKey())) / 10.0);
        add(out, personalLowest("allrounder", average, names, teamOf));
        add(out, personal("best_game", share, names, teamOf));

        Map<UUID, Double> survived = new HashMap<>();
        for (Entry e : entries)
            if (e.player() != null && "SURVIVAL_BONUS".equals(nl.kmc.core.points.PointActions.kind(e.reason()))) survived.merge(e.player(), (double) e.base(), Double::sum);
        add(out, personal("survivor", survived, names, teamOf));

        Map<UUID, Double> gone = new HashMap<>();
        for (Highlight h : highlights)
            if ("death".equals(h.category()) && h.player() != null) gone.merge(h.player(), (double) h.value(), Double::sum);
        add(out, personal("gravity", gone, names, teamOf));

        for (String cat : List.of("clutch", "racer", "parkour", "game_mvp")) {
            Map<UUID, Double> m = new HashMap<>();
            for (Highlight h : highlights)
                if (cat.equals(h.category()) && h.player() != null) m.merge(h.player(), (double) h.value(), Double::sum);
            add(out, personal(cat, m, names, teamOf));
        }
        Map<UUID, Double> mates = new HashMap<>();
        for (Highlight h : highlights)
            if ("teammate".equals(h.category()) && h.player() != null) mates.merge(h.player(), (double) h.value(), Double::sum);
        for (Entry e : entries)
            if (e.player() != null && "ASSIST".equals(nl.kmc.core.points.PointActions.kind(e.reason()))) mates.merge(e.player(), 1.0, Double::sum);
        add(out, personal("teammate", mates, names, teamOf));

        // ── Team ───────────────────────────────────────────────────────────────
        List<Map<String, Integer>> teamPerGame = new ArrayList<>(), teamBase = new ArrayList<>();
        for (GameInfo g : games) {
            Map<String, Integer> m = new HashMap<>(), b = new HashMap<>();
            for (Entry e : entries) {
                if (e.gameSeq() == g.seq() && e.teamId() != null) m.merge(e.teamId(), e.points(), Integer::sum);
                if (e.gameSeq() == g.seq() && e.teamId() != null) b.merge(e.teamId(), e.base(), Integer::sum);
            }
            teamPerGame.add(m);
            teamBase.add(b);
        }
        Map<String, Double> teamWins = new HashMap<>();
        for (Map<String, Integer> m : teamPerGame) {
            String best = null; int bestPts = 0;
            for (var t : m.entrySet()) if (t.getValue() > bestPts) { bestPts = t.getValue(); best = t.getKey(); }
            if (best != null) teamWins.merge(best, 1.0, Double::sum);
        }
        add(out, team("team_wins", teamWins, false));

        Map<String, List<Integer>> teamSeries = new HashMap<>();
        for (Map<String, Integer> m : teamBase)
            for (var t : m.entrySet()) teamSeries.computeIfAbsent(t.getKey(), k -> new ArrayList<>()).add(t.getValue());
        double teamMiddle = median(teamSeries.values().stream().filter(v -> v.size() >= MIN_GAMES_CONSISTENT).map(AwardsEngine::average).toList());
        Map<String, Double> teamSpread = new HashMap<>();
        for (var t : teamSeries.entrySet())
            if (t.getValue().size() >= MIN_GAMES_CONSISTENT && average(t.getValue()) > 0 && average(t.getValue()) >= teamMiddle)
                teamSpread.put(t.getKey(), relativeSpread(t.getValue()));
        add(out, team("team_consistent", teamSpread, true));

        add(out, team("team_comeback", comebackClimb(teamPerGame), false));
        return out;
    }

    /** Per player: the average of the last half of the games minus that of the first half; only players with a real rise are included. */
    static Map<UUID, Double> improvement(Map<UUID, List<Integer>> perGame) {
        Map<UUID, Double> out = new HashMap<>();
        for (var p : perGame.entrySet()) {
            List<Integer> v = p.getValue();
            if (v.size() < MIN_GAMES_IMPROVED) continue;
            int half = v.size() / 2;
            double rise = average(v.subList(v.size() - half, v.size())) - average(v.subList(0, half));
            if (rise > 0) out.put(p.getKey(), Math.round(rise * 10) / 10.0);
        }
        return out;
    }

    /**
     * For each team: the biggest number of places it climbed from its worst moment to the final table
     * (cumulative points after each game). Teams that never climbed are left out.
     */
    static Map<String, Double> comebackClimb(List<Map<String, Integer>> teamPerGame) {
        Map<String, Integer> cumulative = new HashMap<>();
        Map<String, Integer> worstRank = new HashMap<>();
        for (Map<String, Integer> m : teamPerGame) {
            for (var t : m.entrySet()) cumulative.merge(t.getKey(), t.getValue(), Integer::sum);
            List<String> order = new ArrayList<>(cumulative.keySet());
            order.sort((a, b) -> Integer.compare(cumulative.get(b), cumulative.get(a)));
            for (int i = 0; i < order.size(); i++) worstRank.merge(order.get(i), i + 1, Math::max);
        }
        List<String> fin = new ArrayList<>(cumulative.keySet());
        fin.sort((a, b) -> Integer.compare(cumulative.get(b), cumulative.get(a)));
        Map<String, Double> out = new HashMap<>();
        for (int i = 0; i < fin.size(); i++) {
            int climb = worstRank.getOrDefault(fin.get(i), i + 1) - (i + 1);
            if (climb >= 2) out.put(fin.get(i), (double) climb);
        }
        return out;
    }

    /** Prizes that are always part of the show. */
    private static final Set<String> ALWAYS = Set.of("mvp", "winner", "killer", "team_wins");

    /**
     * The prizes for the ceremony, at most {@code max}: the big ones, then prizes for players and teams that have none yet, so the evening is not one
     * player walking to the stage ten times. The others are still in the book.
     */
    public static List<Award> forShow(List<Award> awards, int max) {
        List<Award> show = new ArrayList<>();
        Set<Object> honoured = new HashSet<>();
        for (Award a : awards) if (ALWAYS.contains(a.id())) { show.add(a); honoured.add(winner(a)); }
        for (boolean fresh : new boolean[]{true, false})
            for (Award a : awards) {
                if (show.size() >= max) break;
                if (show.contains(a) || (fresh && honoured.contains(winner(a)))) continue;
                show.add(a);
                honoured.add(winner(a));
            }
        return show;
    }

    private static Object winner(Award a) { return a.teamAward() ? String.valueOf(a.teamId()) : a.player(); }

    private static double median(List<Double> v) {
        if (v.isEmpty()) return 0;
        List<Double> s = v.stream().sorted().toList();
        return s.get(s.size() / 2);
    }

    /** The spread as a percentage of the average, so 20 points up and down weighs more for somebody who scores 40 than for somebody who scores 400. */
    static double relativeSpread(List<Integer> v) { return Math.round(1000 * stdDev(v) / average(v)) / 10.0; }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static void add(List<Award> out, Award a) { if (a != null) out.add(a); }

    private static Map<UUID, Double> sumPoints(List<Entry> entries, String reason) {
        Map<UUID, Double> m = new HashMap<>();
        for (Entry e : entries) {
            if (e.player() == null) continue;
            if (reason != null && !reason.equals(e.reason())) continue;
            m.merge(e.player(), (double) e.points(), Double::sum);
        }
        return m;
    }

    private static Award personal(String id, Map<UUID, Double> values, Map<UUID, String> names, Map<UUID, String> teamOf) {
        return pick(id, values, names, teamOf, true);
    }

    private static Award personalLowest(String id, Map<UUID, Double> values, Map<UUID, String> names, Map<UUID, String> teamOf) {
        return pick(id, values, names, teamOf, false);
    }

    private static Award pick(String id, Map<UUID, Double> values, Map<UUID, String> names,
                              Map<UUID, String> teamOf, boolean highest) {
        List<Map.Entry<UUID, Double>> l = new ArrayList<>();
        for (var e : values.entrySet()) if (highest ? e.getValue() > 0 : true) l.add(e);
        if (l.isEmpty()) return null;
        l.sort((a, b) -> highest ? Double.compare(b.getValue(), a.getValue()) : Double.compare(a.getValue(), b.getValue()));
        var w = l.get(0);
        List<Standing> runners = new ArrayList<>();
        for (int i = 1; i < Math.min(3, l.size()); i++) {
            var r = l.get(i);
            runners.add(new Standing(r.getKey(), names.get(r.getKey()), teamOf.get(r.getKey()), r.getValue()));
        }
        return new Award(id, false, w.getKey(), names.get(w.getKey()), teamOf.get(w.getKey()), w.getValue(), runners);
    }

    private static Award team(String id, Map<String, Double> values, boolean lowest) {
        List<Map.Entry<String, Double>> l = new ArrayList<>(values.entrySet());
        if (!lowest) l.removeIf(e -> e.getValue() <= 0);
        if (l.isEmpty()) return null;
        l.sort((a, b) -> lowest ? Double.compare(a.getValue(), b.getValue()) : Double.compare(b.getValue(), a.getValue()));
        var w = l.get(0);
        List<Standing> runners = new ArrayList<>();
        for (int i = 1; i < Math.min(3, l.size()); i++)
            runners.add(new Standing(null, null, l.get(i).getKey(), l.get(i).getValue()));
        return new Award(id, true, null, null, w.getKey(), w.getValue(), runners);
    }

    static double average(List<Integer> v) {
        return v.stream().mapToInt(Integer::intValue).average().orElse(0);
    }

    static double stdDev(List<Integer> v) {
        double avg = average(v), s = 0;
        for (int x : v) s += (x - avg) * (x - avg);
        return Math.sqrt(s / Math.max(1, v.size()));
    }
}
