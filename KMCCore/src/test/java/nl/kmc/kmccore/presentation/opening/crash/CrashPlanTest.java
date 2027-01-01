package nl.kmc.kmccore.presentation.opening.crash;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CrashPlanTest {

    @Test
    void teamsSitInTheirOwnRows() {
        List<Integer> s = CrashPlan.seats(List.of(4, 3, 5, 1));
        assertEquals(List.of(0, 1, 2, 3, 4, 5, 6, 8, 9, 10, 11, 12, 16), s);
        assertEquals(s.size(), new HashSet<>(s).size());
        assertEquals(6, CrashPlan.rows(List.of(4, 3)));
        assertEquals(8, CrashPlan.rows(List.of(4, 4, 4, 4, 4, 4, 4, 4)));
    }

    @Test
    void theBeamHitsEverybodyOncePerTurn() {
        for (double at = -3.1; at < 3.1; at += 0.37) {
            int n = 0;
            for (int t = 0; t < Math.round(Math.PI * 2 / 0.05 * 3); t++) if (CrashPlan.swept(t * 0.05 - 0.05, t * 0.05, at)) n++;
            assertEquals(3, n, 1, "at " + at);
        }
        assertTrue(CrashPlan.swept(1, 1.05, 1.02));
        assertFalse(CrashPlan.swept(1, 1.05, 0.98));
    }

    @Test
    void theArrowPointsTheRightWay() {
        assertEquals("⬆", CrashPlan.arrow(0, 0, 10));          // yaw 0 looks south (+z)
        assertEquals("⬇", CrashPlan.arrow(180, 0, 10));
        assertEquals("⬅", CrashPlan.arrow(0, 10, 0));          // east is on your left when you look south
        assertEquals("➡", CrashPlan.arrow(180, 10, 0));
        assertEquals("⬆", CrashPlan.arrow(-90, 10, 0));
    }
}
