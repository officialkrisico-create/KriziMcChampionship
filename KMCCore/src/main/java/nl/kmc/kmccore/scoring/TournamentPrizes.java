package nl.kmc.kmccore.scoring;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The small prizes outside the games, worked out from the places in the games so far (highlights of the category "place"), so a restart or a rerun
 * changes nothing. Pure: no server.
 */
public final class TournamentPrizes {

    public static final String PLACE = "place", ALLROUNDER = "PRIZE_ALLROUNDER", CLIMBER = "PRIZE_CLIMBER", TOGETHER = "PRIZE_TOGETHER",
            GIANTKILLER = "PRIZE_GIANTKILLER", PREDICTION = "PRIZE_PREDICTION";

    /** Who gets which prize; exactly one of player and team is set. */
    public record Prize(String id, UUID player, String team) {}

    private TournamentPrizes() { }

    /**
     * @param before  per game (its number), everybody's place, without the game that just ended
     * @param gameOf  the id of every game number
     * @param places  the places in the game that just ended (empty in a team game)
     * @param teams   its teams, best first
     * @param lastTeam the team that was last in the standings before this game, or null
     */
    public static List<Prize> after(Map<Integer, Map<UUID, Integer>> before, Map<Integer, String> gameOf, String gameId, Map<UUID, Integer> places,
                                    List<String> teams, Map<String, ? extends Collection<UUID>> members, String lastTeam) {
        List<Prize> out = new ArrayList<>();
        int n = places.size();
        int good = Math.min(10, (n + 2) / 3), climb = Math.max(3, Math.min(10, (int) Math.ceil(n * 0.3)));       // with fewer than 32 players in proportion

        for (var e : places.entrySet()) {
            Set<String> had = new HashSet<>();
            before.forEach((seq, m) -> { if (m.containsKey(e.getKey()) && m.get(e.getKey()) <= Math.min(10, (m.size() + 2) / 3)) had.add(gameOf.get(seq)); });
            if (e.getValue() <= good && had.size() == 4 && !had.contains(gameId)) out.add(new Prize(ALLROUNDER, e.getKey(), null));
        }

        Integer previous = before.keySet().stream().max(Integer::compare).orElse(null);
        if (previous != null) {
            UUID best = null; int most = climb - 1;
            for (var e : places.entrySet()) {
                Integer then = before.get(previous).get(e.getKey());
                if (then != null && then - e.getValue() > most) { most = then - e.getValue(); best = e.getKey(); }
            }
            if (best != null) out.add(new Prize(CLIMBER, best, null));
        }

        if (n >= 4) for (var t : members.entrySet())
            if (t.getValue().size() >= 2 && t.getValue().stream().allMatch(u -> places.getOrDefault(u, n) <= n / 2)) out.add(new Prize(TOGETHER, null, t.getKey()));

        if (lastTeam != null && teams.size() >= 3 && lastTeam.equals(teams.get(0))) out.add(new Prize(GIANTKILLER, null, lastTeam));
        return out;
    }

    /** The places per game out of the highlights. */
    public static Map<Integer, Map<UUID, Integer>> places(List<PointsLedger.Highlight> highlights) {
        Map<Integer, Map<UUID, Integer>> out = new HashMap<>();
        for (var h : highlights) if (PLACE.equals(h.category()) && h.player() != null) out.computeIfAbsent(h.gameSeq(), k -> new HashMap<>()).put(h.player(), h.value());
        return out;
    }
}
