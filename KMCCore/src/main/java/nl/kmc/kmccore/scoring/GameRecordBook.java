package nl.kmc.kmccore.scoring;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What every player scored in every game, over ALL tournaments: the total and the best single game per (game, player). From that come the
 * ranking per game (total points over all tournaments), the record per game (best single result) and everybody's personal records. Pure
 * data (no Bukkit) with a map form for yaml, so it is unit-testable.
 */
public final class GameRecordBook {

    /** One player's history in one game. */
    public record Entry(UUID uuid, String name, int plays, int total, int best, long bestAt) {}

    /** What recording a result changed: {@code firstPlay} = the first time this player is in this game, {@code previousRecord} = the old record (0 = none). */
    public record Outcome(boolean firstPlay, boolean personalBest, boolean gameRecord, int previousBest,
                          int previousRecord, String previousHolder) {}

    private final Map<String, Map<UUID, Entry>> games = new LinkedHashMap<>();

    /** Records one finished game of a player. Results of 0 or less are ignored (null is returned). */
    public Outcome record(String gameId, UUID id, String name, int points, long now) {
        if (gameId == null || id == null || points <= 0) return null;
        Map<UUID, Entry> g = games.computeIfAbsent(gameId, k -> new LinkedHashMap<>());
        Entry old = g.get(id);
        Entry top = record(gameId);
        int recordBefore = top == null ? 0 : top.best();
        String holderBefore = top == null ? null : top.name();
        boolean first = old == null;
        int prevBest = first ? 0 : old.best();
        boolean pb = !first && points > prevBest;
        boolean gr = points > recordBefore;
        if (first) g.put(id, new Entry(id, name, 1, points, points, now));
        else g.put(id, new Entry(id, name, old.plays() + 1, old.total() + points, Math.max(old.best(), points),
                points > old.best() ? now : old.bestAt()));
        return new Outcome(first, pb, gr, prevBest, recordBefore, holderBefore);
    }

    /** Everybody who played the game, best total first (ties: the better single game, then the name). */
    public List<Entry> ranking(String gameId) {
        List<Entry> l = new ArrayList<>(games.getOrDefault(gameId, Map.of()).values());
        l.sort(Comparator.comparingInt(Entry::total).reversed().thenComparing(Comparator.comparingInt(Entry::best).reversed())
                .thenComparing(Entry::name, String.CASE_INSENSITIVE_ORDER));
        return l;
    }

    /** The record of a game: the best single result (the one who got it first on a tie); null when nobody has played it. */
    public Entry record(String gameId) {
        Entry best = null;
        for (Entry e : games.getOrDefault(gameId, Map.of()).values())
            if (best == null || e.best() > best.best() || (e.best() == best.best() && e.bestAt() < best.bestAt())) best = e;
        return best;
    }

    /** One player's entry in every game he/she played, best result first. */
    public List<Map.Entry<String, Entry>> personal(UUID id) {
        List<Map.Entry<String, Entry>> out = new ArrayList<>();
        for (var g : games.entrySet()) {
            Entry e = g.getValue().get(id);
            if (e != null) out.add(Map.entry(g.getKey(), e));
        }
        out.sort((a, b) -> Integer.compare(b.getValue().best(), a.getValue().best()));
        return out;
    }

    /** The entry of one player in one game (null when none). */
    public Entry entry(String gameId, UUID id) {
        return games.getOrDefault(gameId, Map.of()).get(id);
    }

    public List<String> gameIds() { return new ArrayList<>(games.keySet()); }

    // ── yaml form ─────────────────────────────────────────────────────────────

    /** {gameId: {uuid: {name, plays, total, best, best-at}}} — plain maps, ready for a yaml section. */
    public Map<String, Object> toMap() {
        Map<String, Object> out = new LinkedHashMap<>();
        for (var g : games.entrySet()) {
            Map<String, Object> players = new LinkedHashMap<>();
            for (Entry e : g.getValue().values()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("name", e.name());
                m.put("plays", e.plays());
                m.put("total", e.total());
                m.put("best", e.best());
                m.put("best-at", e.bestAt());
                players.put(e.uuid().toString(), m);
            }
            out.put(g.getKey(), players);
        }
        return out;
    }

    public static GameRecordBook fromMap(Map<String, ?> in) {
        GameRecordBook b = new GameRecordBook();
        if (in == null) return b;
        for (var g : in.entrySet()) {
            if (!(g.getValue() instanceof Map<?, ?> players)) continue;
            Map<UUID, Entry> map = new LinkedHashMap<>();
            for (var p : players.entrySet()) {
                if (!(p.getValue() instanceof Map<?, ?> m)) continue;
                try {
                    UUID id = UUID.fromString(String.valueOf(p.getKey()));
                    map.put(id, new Entry(id, String.valueOf(m.get("name")), num(m.get("plays")), num(m.get("total")),
                            num(m.get("best")), m.get("best-at") instanceof Number n ? n.longValue() : 0L));
                } catch (IllegalArgumentException ignored) { }
            }
            b.games.put(g.getKey(), map);
        }
        return b;
    }

    private static int num(Object o) { return o instanceof Number n ? n.intValue() : 0; }
}
