package nl.kmc.kmccore.scoring;

import nl.kmc.kmccore.scoring.BalanceReport.GameStats;
import nl.kmc.kmccore.scoring.PointsLedger.Entry;
import nl.kmc.kmccore.scoring.PointsLedger.GameInfo;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BalanceReportTest {

    private static final UUID A = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID B = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final UUID C = UUID.fromString("00000000-0000-0000-0000-00000000000c");

    private static Entry e(int game, UUID p, String name, String team, int pts) {
        return new Entry(0, 1, game, "g" + game, "X", p, name, team, pts, 1.0, 0, pts, p == null);
    }

    private static List<GameInfo> games(int n) {
        List<GameInfo> l = new ArrayList<>();
        for (int i = 1; i <= n; i++) l.add(new GameInfo(i, "g" + i, 1, 0));
        return l;
    }

    @Test
    void statsCountPlayersAverageMedianAndTheBestEarner() {
        List<Entry> es = List.of(e(1, A, "A", "red", 500), e(1, B, "B", "blue", 200), e(1, C, "C", "blue", 100), e(1, A, "A", "red", 100),
                e(1, null, null, "red", 1000), e(2, A, "A", "red", 7));
        GameStats g = BalanceReport.statsOf(new GameInfo(1, "g1", 1, 0), es);
        assertEquals(3, g.players());
        assertEquals(1900, g.total(), "the team bonus counts in the total");
        assertEquals(600, g.maxPoints());
        assertEquals("A", g.maxPlayer());
        assertEquals(300, g.average(), 1e-9);
        assertEquals(200, g.median());
    }

    @Test
    void aGameWithoutEntriesIsAllZero() {
        GameStats g = BalanceReport.statsOf(new GameInfo(5, "g5", 1, 0), List.of());
        assertEquals(0, g.total());
        assertEquals(0, g.players());
        assertEquals("", g.maxPlayer());
    }

    @Test
    void theRatioComparesWithTheOtherGamesOnly() {
        List<Entry> es = List.of(e(1, A, "A", "red", 1000), e(2, A, "A", "red", 1000), e(3, A, "A", "red", 3000));
        List<GameStats> all = BalanceReport.allStats(games(3), es);
        assertEquals(3.0, BalanceReport.ratioToOthers(all.get(2), all), 1e-9);
        assertEquals(1000.0 / 2000.0, BalanceReport.ratioToOthers(all.get(0), all), 1e-9);
        assertEquals(0, BalanceReport.ratioToOthers(all.get(0), List.of(all.get(0))), "nothing to compare with");
    }

    @Test
    void theVerdictOnlyWarnsOutsideTheNormalRange() {
        assertEquals("", BalanceReport.verdict(1.2, 1.8));
        assertEquals("", BalanceReport.verdict(0.7, 1.8));
        assertEquals("veel meer dan de rest", BalanceReport.verdict(1.8, 1.8));
        assertEquals("veel minder dan de rest", BalanceReport.verdict(0.5, 1.8));
        assertEquals("", BalanceReport.verdict(0, 1.8));
    }

    @Test
    void cumulativeStandingsGrowGameByGame() {
        List<Entry> es = List.of(e(1, A, "A", "red", 100), e(1, B, "B", "blue", 50), e(2, A, "A", "red", 10), e(2, B, "B", "blue", 200),
                e(2, null, null, "red", 5));
        Map<String, List<Integer>> cum = BalanceReport.cumulativeByTeam(games(2), es);
        assertEquals(List.of(100, 115), cum.get("red"));
        assertEquals(List.of(50, 250), cum.get("blue"));
    }

    @Test
    void aTeamThatScoresLaterStartsAtZero() {
        List<Entry> es = List.of(e(1, A, "A", "red", 100), e(2, B, "B", "blue", 50));
        Map<String, List<Integer>> cum = BalanceReport.cumulativeByTeam(games(2), es);
        assertEquals(List.of(0, 50), cum.get("blue"));
        assertEquals(List.of(100, 100), cum.get("red"));
    }

    @Test
    void theSparklineScalesBetweenLowAndHigh() {
        assertEquals("▁▅█", BalanceReport.spark(List.of(0, 50, 100), 0, 100));
        assertEquals("█", BalanceReport.spark(List.of(5), 5, 5), "no range: a full bar");
        assertEquals("", BalanceReport.spark(List.of(), 0, 10));
    }

    @Test
    void thePlacementPoolAddsUpThePlaces() {
        assertEquals(500 + 400 + 300, BalanceReport.placementPool(3, p -> p == 1 ? 500 : p == 2 ? 400 : 300));
        assertEquals(0, BalanceReport.placementPool(0, p -> 100));
    }

    @Test
    void theBiggestClimberIsTheTeamThatGainedTheMostPlaces() {
        // after game 1: a=300 b=200 c=100 d=0; after game 2: d=500 jumps to first, c passes b
        Map<String, List<Integer>> cum = new java.util.LinkedHashMap<>();
        cum.put("a", List.of(300, 310));
        cum.put("b", List.of(200, 210));
        cum.put("c", List.of(100, 250));
        cum.put("d", List.of(0, 500));
        var climb = BalanceReport.biggestClimber(cum, 1);
        assertEquals("d", climb.teamId());
        assertEquals(3, climb.places());
        assertNull(BalanceReport.biggestClimber(cum, 0), "no earlier game to compare with");
    }

    @Test
    void nobodyClimbsWhenTheOrderStaysTheSame() {
        Map<String, List<Integer>> cum = new java.util.LinkedHashMap<>();
        cum.put("a", List.of(300, 400));
        cum.put("b", List.of(200, 250));
        assertNull(BalanceReport.biggestClimber(cum, 1));
    }
}
