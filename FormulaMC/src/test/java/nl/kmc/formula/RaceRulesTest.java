package nl.kmc.formula;

import nl.kmc.formula.boat.BoatMotion;
import nl.kmc.formula.boat.RaceRules;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RaceRulesTest {

    @Test void theSpeedOfABoatIsMeasuredFromItsPositions() {
        BoatMotion m = new BoatMotion();
        assertEquals(0, m.speed());
        for (int i = 0; i < 20; i++) m.add(i * 0.6, i * 0.8);
        assertEquals(1.0, m.speed(), 1e-9);
        assertEquals(0.6, m.velocity().getX(), 1e-9);
        assertEquals(0.8, m.velocity().getZ(), 1e-9);
    }

    @Test void unevenPacketsAreSmoothedAndTeleportsDoNotCount() {
        BoatMotion m = new BoatMotion();
        double x = 0;
        for (int i = 0; i < 20; i++) { if (i % 2 == 0) x += 2; m.add(x, 0); }   // two moves in one tick, none in the next
        assertEquals(1.0, m.speed(), 0.26);
        m.add(x + 500, 0);
        assertEquals(0, m.speed());
        m.add(x + 501, 0);
        assertEquals(1.0, m.speed(), 1e-9);
    }

    @Test void aBoostNeverSlowsABoatDown() {
        for (double start = 0; start <= 4; start += 0.1) {
            double v = start;
            for (int tick = 0; tick < 60; tick++) {
                double next = RaceRules.boost(v, start, 0.55, 1.1, 1.3);
                assertTrue(next >= v, start + " -> " + next);
                v = next;
            }
            assertEquals(Math.max(1.1, start * 1.3), v, 1e-9, "start " + start);
        }
    }

    @Test void onlyCloseBehindAndInTheSameDirectionIsAWake() {
        assertTrue(wake(4, 0, 1, 0, 1, 0));
        assertFalse(wake(-4, 0, 1, 0, 1, 0), "in front");
        assertFalse(wake(4, 3, 1, 0, 1, 0), "beside");
        assertFalse(wake(12, 0, 1, 0, 1, 0), "too far");
        assertFalse(wake(4, 0, 1, 0, -1, 0), "oncoming");
        assertFalse(wake(4, 0, 0.1, 0, 1, 0), "standing still");
        assertTrue(wake(-3, -3, -1, -1, -1, -1), "any direction of travel");
    }

    private static boolean wake(double dx, double dz, double vx, double vz, double lx, double lz) {
        return RaceRules.inWake(dx, dz, vx, vz, lx, lz, 1.5, 8, 1.5, 0.3);
    }

    @Test void carsShowWithinTheRadiusAndNeverInQualifying() {
        assertTrue(RaceRules.seesCar(false, true, 99, 10));
        assertFalse(RaceRules.seesCar(false, true, 101, 10));
        assertTrue(RaceRules.seesCar(false, false, 1e6, 10));
        assertFalse(RaceRules.seesCar(true, false, 1, 10));
    }

    @Test void theCrossingTimeLiesWithinThePoll() {
        assertEquals(1000, RaceRules.crossedAt(1000, 1100, 0));
        assertEquals(1025, RaceRules.crossedAt(1000, 1100, 0.25));
        assertEquals(1100, RaceRules.crossedAt(1000, 1100, 7));
    }
}
