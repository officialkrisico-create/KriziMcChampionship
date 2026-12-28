package nl.kmc.kmccore.scoring;

import nl.kmc.kmccore.scoring.GameRecordBook.Outcome;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class GameRecordBookTest {

    private static final UUID A = UUID.nameUUIDFromBytes("a".getBytes()), B = UUID.nameUUIDFromBytes("b".getBytes());

    @Test
    void theFirstResultIsARecordButNotAPersonalBest() {
        var b = new GameRecordBook();
        Outcome o = b.record("spleef", A, "Anna", 120, 1000);
        assertTrue(o.firstPlay());
        assertFalse(o.personalBest());
        assertTrue(o.gameRecord());
        assertEquals(0, o.previousRecord());
    }

    @Test
    void aBetterResultIsAPersonalBestAndMaybeTheRecord() {
        var b = new GameRecordBook();
        b.record("spleef", A, "Anna", 120, 1);
        b.record("spleef", B, "Ben", 200, 2);
        Outcome o = b.record("spleef", A, "Anna", 150, 3);
        assertTrue(o.personalBest());
        assertFalse(o.gameRecord());
        assertEquals(120, o.previousBest());
        Outcome o2 = b.record("spleef", A, "Anna", 250, 4);
        assertTrue(o2.personalBest());
        assertTrue(o2.gameRecord());
        assertEquals(200, o2.previousRecord());
        assertEquals("Ben", o2.previousHolder());
        assertEquals("Anna", b.record("spleef").name());
    }

    @Test
    void aWorseResultChangesOnlyTheTotals() {
        var b = new GameRecordBook();
        b.record("spleef", A, "Anna", 120, 1);
        Outcome o = b.record("spleef", A, "Anna", 80, 2);
        assertFalse(o.personalBest());
        assertFalse(o.gameRecord());
        var e = b.entry("spleef", A);
        assertEquals(2, e.plays());
        assertEquals(200, e.total());
        assertEquals(120, e.best());
        assertEquals(1, e.bestAt());
    }

    @Test
    void zeroAndNegativeResultsAreIgnored() {
        var b = new GameRecordBook();
        assertNull(b.record("spleef", A, "Anna", 0, 1));
        assertNull(b.record("spleef", A, "Anna", -5, 1));
        assertNull(b.record(null, A, "Anna", 5, 1));
        assertTrue(b.gameIds().isEmpty());
    }

    @Test
    void theRankingIsByTotalThenBestSingleGame() {
        var b = new GameRecordBook();
        b.record("g", A, "Anna", 100, 1);
        b.record("g", A, "Anna", 100, 2);       // total 200, best 100
        b.record("g", B, "Ben", 200, 3);        // total 200, best 200
        var r = b.ranking("g");
        assertEquals("Ben", r.get(0).name());
        assertEquals("Anna", r.get(1).name());
        assertTrue(b.ranking("nothing").isEmpty());
    }

    @Test
    void personalRecordsListEveryGameBestFirst() {
        var b = new GameRecordBook();
        b.record("a", A, "Anna", 50, 1);
        b.record("b", A, "Anna", 90, 2);
        b.record("b", B, "Ben", 10, 3);
        var p = b.personal(A);
        assertEquals(2, p.size());
        assertEquals("b", p.get(0).getKey());
        assertEquals(1, b.personal(B).size());
    }

    @Test
    void theRecordGoesToTheOneWhoGotItFirstOnATie() {
        var b = new GameRecordBook();
        b.record("g", B, "Ben", 100, 5);
        b.record("g", A, "Anna", 100, 9);
        assertEquals("Ben", b.record("g").name());
    }

    @Test
    void theMapFormRoundTrips() {
        var b = new GameRecordBook();
        b.record("g", A, "Anna", 100, 5);
        b.record("g", A, "Anna", 60, 6);
        b.record("h", B, "Ben", 7, 7);
        var back = GameRecordBook.fromMap(b.toMap());
        assertEquals(b.entry("g", A), back.entry("g", A));
        assertEquals(b.entry("h", B), back.entry("h", B));
        assertEquals(b.gameIds(), back.gameIds());
        assertTrue(GameRecordBook.fromMap(null).gameIds().isEmpty());
    }
}
