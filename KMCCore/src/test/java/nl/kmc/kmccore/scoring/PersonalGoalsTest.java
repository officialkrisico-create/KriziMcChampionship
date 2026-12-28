package nl.kmc.kmccore.scoring;

import nl.kmc.kmccore.scoring.PersonalGoals.Kind;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PersonalGoalsTest {

    private static final UUID A = UUID.nameUUIDFromBytes("a".getBytes());

    @Test
    void kindsParseByIdIgnoringCase() {
        assertEquals(Kind.WINS, Kind.parse(" Wins "));
        assertNull(Kind.parse("coins"));
        assertNull(Kind.parse(null));
    }

    @Test
    void aPointsGoalIsReachedOnceAndAnnouncedOnce() {
        var g = new PersonalGoals();
        assertNull(g.set(A, Kind.POINTS, 500));
        assertTrue(g.onPoints(A, 400).isEmpty());
        var reached = g.onPoints(A, 520);
        assertEquals(1, reached.size());
        assertEquals(Kind.POINTS, reached.get(0).kind());
        assertTrue(g.onPoints(A, 600).isEmpty(), "announced only once");
    }

    @Test
    void winsPodiumsAndBestAreCountedPerGame() {
        var g = new PersonalGoals();
        g.set(A, Kind.WINS, 2);
        g.set(A, Kind.PODIUMS, 3);
        g.set(A, Kind.BEST, 150);
        assertTrue(g.onGame(A, 100, 100, 1).isEmpty());
        var second = g.onGame(A, 260, 160, 1);
        assertEquals(2, second.size());                       // wins 2 and best 160
        var s = g.stats(A);
        assertEquals(2, s.wins());
        assertEquals(2, s.podiums());
        assertEquals(160, s.best());
        var third = g.onGame(A, 300, 40, 3);
        assertEquals(1, third.size());
        assertEquals(Kind.PODIUMS, third.get(0).kind());
    }

    @Test
    void anUnknownPlacementCountsNeither() {
        var g = new PersonalGoals();
        g.onGame(A, 50, 50, 0);
        assertEquals(0, g.stats(A).wins());
        assertEquals(0, g.stats(A).podiums());
    }

    @Test
    void goalsAreLimitedAndValidated() {
        var g = new PersonalGoals();
        assertEquals("bad-target", g.set(A, Kind.POINTS, 0));
        assertEquals("unknown-kind", g.set(A, null, 5));
        g.set(A, Kind.POINTS, 1);
        g.set(A, Kind.WINS, 1);
        g.set(A, Kind.PODIUMS, 1);
        g.set(A, Kind.BEST, 1);
        assertNull(g.set(A, Kind.BEST, 9), "replacing is fine");
        assertEquals(4, g.goalsOf(A).size());
        g.remove(A, Kind.BEST);
        assertEquals(3, g.goalsOf(A).size());
    }

    @Test
    void progressIsCappedAtTheTarget() {
        var g = new PersonalGoals();
        g.set(A, Kind.POINTS, 100);
        g.onPoints(A, 40);
        assertEquals(40, g.goalsOf(A).get(0).progress(g.stats(A)));
        g.onPoints(A, 400);
        assertEquals(100, g.goalsOf(A).get(0).progress(g.stats(A)));
    }

    @Test
    void theMapFormRoundTripsAndResetClears() {
        var g = new PersonalGoals();
        g.set(A, Kind.POINTS, 300);
        g.onGame(A, 320, 120, 2);
        var back = PersonalGoals.fromMap(g.toMap());
        assertEquals(g.goalsOf(A), back.goalsOf(A));
        assertEquals(g.stats(A), back.stats(A));
        assertTrue(back.onPoints(A, 999).isEmpty(), "the reached goal was already announced");
        back.resetAll();
        assertTrue(back.goalsOf(A).isEmpty());
        assertEquals(PersonalGoals.Stats.NONE, back.stats(A));
    }
}
