package nl.kmc.kmccore.show;

import nl.kmc.kmccore.scoring.PlayerStatsLog.Row;

import java.util.*;

/** What is worth telling about a game: from everything that was ever booked. Pure data; the texts are {@code show.fact.<key>} in the language files. */
public final class GameFacts {

    /** A fact: which sentence, and what is filled in. */
    public record Fact(String key, Object... args) { }

    private GameFacts() { }

    /** The results of one game that was played, the first place first. */
    private static List<List<Row>> played(List<Row> rows, String game) {
        Map<String, List<Row>> by = new LinkedHashMap<>();
        for (Row r : rows) if (r.gameId().equals(game)) by.computeIfAbsent(r.tournament() + ":" + r.game(), k -> new ArrayList<>()).add(r);
        List<List<Row>> out = new ArrayList<>(by.values());
        out.forEach(l -> l.sort(Comparator.comparingInt(Row::place)));
        out.sort(Comparator.comparingLong(l -> l.get(0).time()));
        return out;
    }

    private static boolean won(Row r) { return r.place() == 1 && r.points() > 0; }

    private static List<Row> winners(List<Row> game) { return game.stream().filter(GameFacts::won).toList(); }

    /** All facts that are true now, before the game starts, the most special first. */
    public static List<Fact> before(List<Row> rows, String game, Map<UUID, String> here) {
        List<List<Row>> all = played(rows, game);
        List<Fact> out = new ArrayList<>();
        if (all.isEmpty()) { out.add(new Fact("new")); return out; }
        Map<UUID, Integer> plays = new HashMap<>(), wins = new HashMap<>();
        for (List<Row> g : all) for (Row r : g) { plays.merge(r.player(), 1, Integer::sum); if (won(r)) wins.merge(r.player(), 1, Integer::sum); }
        List<Row> last = winners(all.get(all.size() - 1));
        for (Row r : last) if (here.containsKey(r.player())) {
            int row = 0;
            for (int i = all.size() - 1; i >= 0 && winners(all.get(i)).stream().anyMatch(w -> w.player().equals(r.player())); i--) row++;
            out.add(row > 1 ? new Fact("streak", here.get(r.player()), row) : new Fact("holder", here.get(r.player())));
            break;
        }
        UUID unlucky = null;
        for (UUID id : here.keySet())
            if (plays.getOrDefault(id, 0) >= 2 && !wins.containsKey(id) && (unlucky == null || plays.get(id) > plays.get(unlucky))) unlucky = id;
        if (unlucky != null) out.add(new Fact("never", here.get(unlucky), plays.get(unlucky)));
        if (all.size() >= 3 && wins.values().stream().allMatch(n -> n == 1)) out.add(new Fact("nobody-twice", all.size()));
        List<Row> g = all.get(all.size() - 1);
        if (g.size() > 1 && g.get(0).points() > 0) {
            int gap = g.get(0).points() - g.get(1).points();
            if (gap > 0 && gap <= 5) out.add(new Fact("close", g.get(0).name(), g.get(1).name(), gap));
        }
        int fresh = 0;
        for (UUID id : here.keySet()) if (!plays.containsKey(id)) fresh++;
        if (fresh >= 2) out.add(new Fact("first-time", fresh));
        return out;
    }

    /** What the game that was just booked (the last one of this kind) changed, or null when it was an ordinary one. */
    public static Fact after(List<Row> rows, String game) {
        List<List<Row>> all = played(rows, game);
        if (all.size() < 2) return null;
        List<Row> now = all.get(all.size() - 1), winners = winners(now);
        if (winners.size() != 1) return null;
        Row w = winners.get(0);
        int before = 0, wins = 0, row = 1;
        boolean unbroken = true;
        for (int i = all.size() - 2; i >= 0; i--) {
            Row r = all.get(i).stream().filter(x -> x.player().equals(w.player())).findFirst().orElse(null);
            if (r != null) before++;
            if (r != null && won(r)) { wins++; if (unbroken) row++; } else unbroken = false;
        }
        if (row > 1) return new Fact("after-streak", w.name(), row);
        if (wins == 0 && before >= 1) return new Fact("after-first", w.name(), before + 1);
        return null;
    }

    /** How far somebody is from the next place. {@code place} is the one above (0 = nobody is above), {@code behind} the lead on the one below. */
    public record Gap(int place, int points, int behind) { }

    /** @param all the points of everybody, in any order; null when nobody has points */
    public static Gap gap(Collection<Integer> all, int mine) {
        int above = Integer.MAX_VALUE, higher = 0, below = -1;
        for (int p : all) {
            if (p > mine) { higher++; above = Math.min(above, p); }
            else if (p < mine) below = Math.max(below, p);
        }
        if (higher == 0 && mine <= 0) return null;
        int place = 0;
        if (higher > 0) { place = 1; for (int p : all) if (p > above) place++; }
        return new Gap(place, higher > 0 ? above - mine : 0, below < 0 ? 0 : mine - below);
    }
}
