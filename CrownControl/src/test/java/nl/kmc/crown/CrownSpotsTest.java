package nl.kmc.crown;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class CrownSpotsTest {

    @Test
    void aSpotStaysInsideTheZoneAndAwayFromTheEdge() {
        Random r = new Random(1);
        for (int i = 0; i < 500; i++) {
            double[] s = CrownSpots.random(0, 40, 10, 50, 3, 20, 30, 0, r);
            assertTrue(s[0] >= 3 && s[0] <= 37, "x " + s[0]);
            assertTrue(s[1] >= 13 && s[1] <= 47, "z " + s[1]);
        }
    }

    @Test
    void theCrownMovesAwayFromWhereItWas() {
        Random r = new Random(2);
        for (int i = 0; i < 300; i++) {
            double[] s = CrownSpots.random(0, 40, 0, 40, 2, 20, 20, 10, r);
            assertTrue(Math.hypot(s[0] - 20, s[1] - 20) >= 10 - 1e-9);
        }
    }

    @Test
    void aTinyZoneGivesItsMiddle() {
        double[] s = CrownSpots.random(0, 4, 0, 4, 3, 0, 0, 5, new Random(3));
        assertEquals(2, s[0], 1e-9);
        assertEquals(2, s[1], 1e-9);
    }

    @Test
    void whenNothingIsFarEnoughTheFarthestTryIsUsed() {
        double[] s = CrownSpots.random(0, 6, 0, 6, 1, 3, 3, 100, new Random(4));
        assertNotNull(s);
        assertTrue(s[0] >= 1 && s[0] <= 5);
    }
}
