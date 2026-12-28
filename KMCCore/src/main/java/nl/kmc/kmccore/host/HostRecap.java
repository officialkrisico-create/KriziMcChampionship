package nl.kmc.kmccore.host;

import nl.kmc.kmccore.scoring.BalanceReport;
import nl.kmc.kmccore.scoring.PointsLedger.Entry;
import nl.kmc.kmccore.scoring.PointsLedger.GameInfo;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The three highlights the host looks back on just before the end of a tournament, worked out from the points ledger: the best single
 * performance of a player in one game, the team that won the most games and the biggest climb in the standings. No Bukkit, so it is unit-testable.
 */
public final class HostRecap {

    private HostRecap() { }

    /** A player's points in one game. */
    public record Performance(UUID player, String name, int gameSeq, String gameId, int points) {}

    /** A team's number of game wins (the team with the most points of a game wins it). */
    public record Dominant(String teamId, int wins) {}

    /** A climb of {@code places} places through the game with sequence {@code gameSeq}. */
    public record Climb(String teamId, int places, int gameSeq, String gameId) {}

    /** The most points one player earned in one game (team-only awards do not count); null when nobody scored. */
    public static Performance bestPerformance(List<Entry> entries) {
        Map<String, Integer> sum = new HashMap<>();
        Map<String, Entry> sample = new HashMap<>();
        for (Entry e : entries) {
            if (e.player() == null) continue;
            String key = e.gameSeq() + "|" + e.player();
            sum.merge(key, e.points(), Integer::sum);
            sample.putIfAbsent(key, e);
        }
        Performance best = null;
        for (var s : sum.entrySet()) {
            Entry e = sample.get(s.getKey());
            if (s.getValue() > 0 && (best == null || s.getValue() > best.points()))
                best = new Performance(e.player(), e.playerName(), e.gameSeq(), e.gameId(), s.getValue());
        }
        return best;
    }

    /** The team that won the most games; null when no game has a winner. A tie goes to the team that won first. */
    public static Dominant mostGameWins(List<GameInfo> games, List<Entry> entries) {
        Map<String, Integer> wins = new LinkedHashMap<>();
        for (GameInfo g : games) {
            Map<String, Integer> perTeam = new HashMap<>();
            for (Entry e : entries) if (e.gameSeq() == g.seq() && e.teamId() != null) perTeam.merge(e.teamId(), e.points(), Integer::sum);
            String top = null;
            int topPts = 0;
            for (var t : perTeam.entrySet()) if (t.getValue() > topPts) { topPts = t.getValue(); top = t.getKey(); }
            if (top != null) wins.merge(top, 1, Integer::sum);
        }
        Dominant best = null;
        for (var w : wins.entrySet()) if (best == null || w.getValue() > best.wins()) best = new Dominant(w.getKey(), w.getValue());
        return best;
    }

    /** The biggest climb in the standings over the whole tournament (the earliest on a tie); null when nobody ever climbed. */
    public static Climb biggestClimb(List<GameInfo> games, List<Entry> entries) {
        var cumulative = BalanceReport.cumulativeByTeam(games, entries);
        Climb best = null;
        for (int i = 1; i < games.size(); i++) {
            var c = BalanceReport.biggestClimber(cumulative, i);
            if (c != null && (best == null || c.places() > best.places()))
                best = new Climb(c.teamId(), c.places(), games.get(i).seq(), games.get(i).gameId());
        }
        return best;
    }
}
