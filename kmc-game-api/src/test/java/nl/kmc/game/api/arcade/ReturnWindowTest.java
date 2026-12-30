package nl.kmc.game.api.arcade;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ReturnWindowTest {

    private final ReturnWindow w = new ReturnWindow();
    private final UUID a = new UUID(0, 1), b = new UUID(0, 2);

    @Test
    void backInTimeOnlyOnce() {
        assertTrue(w.left(a, 100, 600, false));
        assertTrue(w.back(a, 700));
        assertFalse(w.back(a, 700));
        assertFalse(w.left(a, 800, 600, false), "the second time he is out");
        assertFalse(w.back(a, 810));
        assertTrue(w.left(b, 800, 600, false), "somebody else still has his time");
    }

    @Test
    void tooLateIsOut() {
        w.left(a, 100, 600, false);
        assertFalse(w.back(a, 701));
        assertFalse(w.back(a, 200));
    }

    @Test
    void leavingIsNoWayToSurvive() {
        assertFalse(w.left(a, 100, 600, true));
        assertFalse(w.back(a, 110));
    }

    @Test
    void neverLeftOrTurnedOff() {
        assertFalse(w.back(a, 5));
        assertFalse(w.left(a, 5, 0, false));
        assertFalse(w.back(a, 5));
    }

    @Test
    void aNewGameStartsClean() {
        w.left(a, 0, 600, false);
        w.back(a, 10);
        w.left(b, 0, 600, false);
        w.clear();
        assertFalse(w.back(b, 10));
        assertTrue(w.left(a, 0, 600, false));
    }
}
