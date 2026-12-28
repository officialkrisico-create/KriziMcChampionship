package nl.kmc.kmccore.scoring;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Personal goals for one tournament: every player may set a few ("500 points", "win 2 games", ...). Pure bookkeeping (no Bukkit): the goals,
 * the running stats they are measured against and the progress. The stats other than the points are counted per finished game.
 */
public final class PersonalGoals {

    public enum Kind {
        POINTS("points"), WINS("wins"), PODIUMS("podiums"), BEST("best");

        public final String id;

        Kind(String id) { this.id = id; }

        public static Kind parse(String s) {
            if (s == null) return null;
            for (Kind k : values()) if (k.id.equalsIgnoreCase(s.trim())) return k;
            return null;
        }
    }

    /** What a player has done so far this tournament. {@code best} = the most points in one game. */
    public record Stats(int points, int wins, int podiums, int best) {
        public static final Stats NONE = new Stats(0, 0, 0, 0);

        public Stats afterGame(int gamePoints, int placement) {
            return new Stats(points, wins + (placement == 1 ? 1 : 0), podiums + (placement >= 1 && placement <= 3 ? 1 : 0), Math.max(best, gamePoints));
        }

        public Stats withPoints(int p) { return new Stats(p, wins, podiums, best); }

        int valueOf(Kind k) {
            return switch (k) { case POINTS -> points; case WINS -> wins; case PODIUMS -> podiums; case BEST -> best; };
        }
    }

    public record Goal(Kind kind, int target) {
        public int progress(Stats s) { return Math.min(target, s.valueOf(kind)); }
        public boolean reached(Stats s) { return s.valueOf(kind) >= target; }
    }

    /** At most this many goals per player. */
    public static final int MAX_GOALS = 4;

    private final Map<UUID, Map<Kind, Integer>> goals = new LinkedHashMap<>();
    private final Map<UUID, Stats> stats = new LinkedHashMap<>();
    private final Map<UUID, List<Kind>> announced = new LinkedHashMap<>();

    /** Sets (or replaces) a goal. Returns an error text, or null when it worked. */
    public String set(UUID id, Kind kind, int target) {
        if (kind == null) return "unknown-kind";
        if (target <= 0 || target > 100000) return "bad-target";
        Map<Kind, Integer> mine = goals.computeIfAbsent(id, k -> new LinkedHashMap<>());
        if (!mine.containsKey(kind) && mine.size() >= MAX_GOALS) return "too-many";
        mine.put(kind, target);
        announced.getOrDefault(id, new ArrayList<>()).remove(kind);
        return null;
    }

    public void remove(UUID id, Kind kind) {
        Map<Kind, Integer> mine = goals.get(id);
        if (mine != null) mine.remove(kind);
    }

    public void clear(UUID id) {
        goals.remove(id);
        announced.remove(id);
    }

    public List<Goal> goalsOf(UUID id) {
        List<Goal> out = new ArrayList<>();
        for (var e : goals.getOrDefault(id, Map.of()).entrySet()) out.add(new Goal(e.getKey(), e.getValue()));
        return out;
    }

    public Stats stats(UUID id) { return stats.getOrDefault(id, Stats.NONE); }

    /** Books a finished game (points in that game and the place among the scorers, 0 = unknown); returns the goals that are reached for the first time now. */
    public List<Goal> onGame(UUID id, int totalPoints, int gamePoints, int placement) {
        stats.put(id, stats(id).afterGame(gamePoints, placement).withPoints(totalPoints));
        return newlyReached(id);
    }

    /** Updates the tournament points of a player; returns the goals that are reached for the first time now. */
    public List<Goal> onPoints(UUID id, int totalPoints) {
        stats.put(id, stats(id).withPoints(totalPoints));
        return newlyReached(id);
    }

    private List<Goal> newlyReached(UUID id) {
        List<Goal> out = new ArrayList<>();
        List<Kind> done = announced.computeIfAbsent(id, k -> new ArrayList<>());
        Stats s = stats(id);
        for (Goal g : goalsOf(id)) {
            if (g.reached(s) && !done.contains(g.kind())) { done.add(g.kind()); out.add(g); }
        }
        return out;
    }

    /** A new tournament starts: goals and counted stats go. */
    public void resetAll() {
        goals.clear();
        stats.clear();
        announced.clear();
    }

    // ── yaml form ─────────────────────────────────────────────────────────────

    public Map<String, Object> toMap() {
        Map<String, Object> out = new LinkedHashMap<>();
        for (UUID id : new ArrayList<>(goals.keySet())) {
            Map<String, Object> m = new LinkedHashMap<>();
            Map<String, Object> g = new LinkedHashMap<>();
            for (var e : goals.get(id).entrySet()) g.put(e.getKey().id, e.getValue());
            Stats s = stats(id);
            m.put("goals", g);
            m.put("stats", List.of(s.points(), s.wins(), s.podiums(), s.best()));
            List<String> done = new ArrayList<>();
            for (Kind k : announced.getOrDefault(id, List.of())) done.add(k.id);
            m.put("done", done);
            out.put(id.toString(), m);
        }
        return out;
    }

    public static PersonalGoals fromMap(Map<String, ?> in) {
        PersonalGoals pg = new PersonalGoals();
        if (in == null) return pg;
        for (var e : in.entrySet()) {
            if (!(e.getValue() instanceof Map<?, ?> m)) continue;
            UUID id;
            try { id = UUID.fromString(e.getKey()); } catch (IllegalArgumentException ex) { continue; }
            if (m.get("goals") instanceof Map<?, ?> g) {
                for (var ge : g.entrySet()) {
                    Kind k = Kind.parse(String.valueOf(ge.getKey()));
                    if (k != null && ge.getValue() instanceof Number n) pg.set(id, k, n.intValue());
                }
            }
            if (m.get("stats") instanceof List<?> l && l.size() == 4 && l.stream().allMatch(x -> x instanceof Number)) {
                pg.stats.put(id, new Stats(((Number) l.get(0)).intValue(), ((Number) l.get(1)).intValue(),
                        ((Number) l.get(2)).intValue(), ((Number) l.get(3)).intValue()));
            }
            if (m.get("done") instanceof List<?> d) {
                List<Kind> done = pg.announced.computeIfAbsent(id, k -> new ArrayList<>());
                for (Object o : d) { Kind k = Kind.parse(String.valueOf(o)); if (k != null) done.add(k); }
            }
        }
        return pg;
    }

    /** "points" -> 500: a goal as text for chat, in lower case ids (the display name comes from the language files). */
    public static String describe(Goal g) { return g.kind().id.toLowerCase(Locale.ROOT) + " " + g.target(); }
}
