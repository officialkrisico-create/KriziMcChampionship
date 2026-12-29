package nl.kmc.kmccore.scoring;

import nl.kmc.kmccore.scoring.AwardsEngine.Award;
import nl.kmc.kmccore.scoring.PlayerStatsLog.Row;
import nl.kmc.kmccore.scoring.PointsLedger.Entry;
import nl.kmc.kmccore.scoring.PointsLedger.GameInfo;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class StatsAndBookTest {

    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2);

    private static Row row(long t, int game, UUID id, int place, int base) {
        return new Row(t, 1, game, 1000, "g" + game, id, id == A ? "Anna" : "Bas;x", "Rood", place, 2, base * 2, base, 3, 1);
    }

    @Test
    void theLogAddsUpAndComesBackFromItsFile() {
        PlayerStatsLog log = new PlayerStatsLog();
        log.book(1, 1, List.of(row(1, 1, A, 1, 100), row(1, 1, B, 2, 50)));
        log.book(1, 2, List.of(row(1, 2, A, 2, 60), row(1, 2, B, 1, 90)));
        PlayerStatsLog back = PlayerStatsLog.fromCsv(log.toCsv());
        assertEquals(4, back.rows().size());
        var a = back.total(A);
        assertEquals(1, a.tournaments());
        assertEquals(2, a.games());
        assertEquals(1, a.wins());
        assertEquals(160, a.base());
        assertEquals(1.5, a.averagePlace(), 1e-9);
        assertEquals("g1", a.bestGameId());
        assertEquals("Anna", back.totals().get(0).name());
        assertTrue(back.totalsCsv().stream().skip(1).allMatch(l -> l.split(";", -1).length == back.totalsCsv().get(0).split(";").length));
    }

    @Test
    void aRerunReplacesTheResultAlsoWhenItIsTheFirstGame() {
        PlayerStatsLog log = new PlayerStatsLog();
        log.book(1, 1, List.of(row(1, 1, A, 1, 100)));
        log.book(1, 2, List.of(row(1, 2, A, 1, 100)));
        log.book(1, 2, List.of(row(1, 2, A, 2, 30)));
        assertEquals(130, log.total(A).base());
        log.book(77, 1, List.of(row(77, 1, A, 2, 10)));                   // game 1 again: the tournament has a new start time
        assertEquals(10, log.total(A).base());
    }

    @Test
    void nothingFallsOffAPage() {
        List<String> blocks = new ArrayList<>();
        for (int i = 0; i < 20; i++) blocks.add("§8• §0Meeste game-overwinningen " + i + "\n  §0EenHeelLangeNaam");
        var pages = BookPages.split(blocks, 4);
        assertEquals(blocks, pages.stream().flatMap(List::stream).toList());
        for (var p : pages) assertTrue(p.stream().mapToInt(BookPages::lines).sum() + 4 <= BookPages.LINES);
        assertEquals(1, BookPages.lines("§0Punten: §4§l1234"));
        assertEquals(2, BookPages.lines("Dit is een regel die te lang is"));
    }

    private static Entry e(int seq, UUID p, int base, double mul) {
        return new Entry(0, 1, seq, "g" + seq, "OBJECTIVE", p, p.toString().substring(35), "t" + p.getLeastSignificantBits(), base, mul, 0, (int) (base * mul), false);
    }

    @Test
    void theMultiplierDoesNotMakeSomebodyImproveAndALowScorerIsNotConsistent() {
        List<Entry> es = new ArrayList<>();
        List<GameInfo> games = new ArrayList<>();
        for (int g = 1; g <= 4; g++) {
            games.add(new GameInfo(g, "g" + g, g, 0));
            es.add(e(g, A, 300 + 10 * (g % 2), g));                       // good and steady
            es.add(e(g, B, 10, g));                                       // always almost nothing
        }
        Map<String, Award> by = new HashMap<>();
        for (Award a : AwardsEngine.compute(es, List.of(), games)) by.put(a.id(), a);
        assertNull(by.get("improved"), "the points only rose because of the multiplier");
        assertEquals(A, by.get("consistent").player());
        assertEquals(A, by.get("allrounder").player());
    }

    @Test
    void theShowSpreadsThePrizes() {
        List<Award> all = new ArrayList<>();
        for (String id : List.of("mvp", "killer", "winner", "improved", "clutch", "racer")) all.add(new Award(id, false, A, "Anna", "t1", 1, List.of()));
        all.add(new Award("survivor", false, B, "Bas", "t2", 1, List.of()));
        all.add(new Award("team_wins", true, null, null, "t1", 1, List.of()));
        var show = AwardsEngine.forShow(all, 5).stream().map(Award::id).toList();
        assertEquals(List.of("mvp", "killer", "winner", "team_wins", "survivor"), show);
        assertEquals(8, AwardsEngine.forShow(all, 99).size());
    }
}
