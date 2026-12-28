package nl.kmc.kmccore.host;

import nl.kmc.kmccore.scoring.PointsLedger.Entry;
import nl.kmc.kmccore.scoring.PointsLedger.GameInfo;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class HostRecapTest {

    private static final UUID A = UUID.nameUUIDFromBytes("a".getBytes()), B = UUID.nameUUIDFromBytes("b".getBytes());

    private static Entry e(int seq, String game, UUID p, String name, String team, int pts) {
        return new Entry(0, 1, seq, game, "PLACEMENT", p, name, team, pts, 1.0, 0, pts, p == null);
    }

    private static final List<GameInfo> GAMES = List.of(new GameInfo(1, "spleef", 1, 0), new GameInfo(2, "bingo", 1, 0), new GameInfo(3, "tnt", 1, 0));

    @Test
    void theBestPerformanceAddsAPlayersPointsWithinOneGame() {
        var entries = List.of(e(1, "spleef", A, "Anna", "red", 60), e(1, "spleef", A, "Anna", "red", 50),
                e(2, "bingo", B, "Ben", "blue", 100), e(2, "bingo", null, null, "blue", 500));
        var p = HostRecap.bestPerformance(entries);
        assertEquals("Anna", p.name());
        assertEquals(110, p.points());
        assertEquals("spleef", p.gameId());
    }

    @Test
    void noScorersMeansNoPerformance() {
        assertNull(HostRecap.bestPerformance(List.of()));
        assertNull(HostRecap.bestPerformance(List.of(e(1, "spleef", null, null, "red", 50))));
    }

    @Test
    void theTeamWithTheMostGameWinsIsDominant() {
        var entries = List.of(e(1, "spleef", A, "Anna", "red", 100), e(1, "spleef", B, "Ben", "blue", 40),
                e(2, "bingo", A, "Anna", "red", 70), e(2, "bingo", B, "Ben", "blue", 20),
                e(3, "tnt", B, "Ben", "blue", 90), e(3, "tnt", A, "Anna", "red", 10));
        var d = HostRecap.mostGameWins(GAMES, entries);
        assertEquals("red", d.teamId());
        assertEquals(2, d.wins());
        assertNull(HostRecap.mostGameWins(GAMES, List.of()));
    }

    @Test
    void theBiggestClimbIsFoundAndNamesItsGame() {
        // blue is ahead after game 1; red wins game 2 big and overtakes: climbs one place in game 2
        var entries = List.of(e(1, "spleef", A, "Anna", "red", 10), e(1, "spleef", B, "Ben", "blue", 50),
                e(2, "bingo", A, "Anna", "red", 100), e(2, "bingo", B, "Ben", "blue", 10),
                e(3, "tnt", A, "Anna", "red", 5), e(3, "tnt", B, "Ben", "blue", 5));
        var c = HostRecap.biggestClimb(GAMES, entries);
        assertNotNull(c);
        assertEquals("red", c.teamId());
        assertEquals(1, c.places());
        assertEquals("bingo", c.gameId());
        assertNull(HostRecap.biggestClimb(List.of(GAMES.get(0)), entries));
    }
}
