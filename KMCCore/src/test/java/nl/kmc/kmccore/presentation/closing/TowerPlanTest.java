package nl.kmc.kmccore.presentation.closing;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TowerPlanTest {

    @Test
    void theLastTeamStopsFirstAndTheFirstThreeStopTogether() {
        for (int n = 2; n <= 24; n++) {
            TowerPlan p = new TowerPlan(n);
            for (int place = n; place > 4; place--) {
                assertTrue(p.stop(place) < p.stop(place - 1), n + " teams, place " + place);
                assertTrue(p.height(place) < p.height(place - 1));
            }
            for (int place = 1; place <= Math.min(3, n); place++) {
                assertEquals(p.end(), p.stop(place));
                assertEquals(p.height(1), p.height(place), "nothing gives away who is who");
            }
            if (n > 3) assertTrue(p.stop(4) < p.end() - 40, "a moment of silence before the three stop");
            assertTrue(p.end() <= 20 * 22, n + " teams take " + p.end() + " ticks");
        }
    }

    /** Every tower has the same speed: who grows faster would be the winner, for everybody to see. */
    @Test
    void allTowersGrowAtTheSameSpeed() {
        TowerPlan p = new TowerPlan(8);
        double speed = (p.height(1) - 2) / (p.end() - TowerPlan.START);
        for (int place = 4; place <= 8; place++) assertEquals(speed, (p.height(place) - 2) / (p.stop(place) - TowerPlan.START), 1e-9);
    }

    @Test
    void thePodiumIsHigherThanTheRestAndTheRowFitsBehindTheStage() {
        TowerPlan p = new TowerPlan(8);
        assertTrue(p.revealed(1) > p.revealed(2) && p.revealed(2) > p.revealed(3) && p.revealed(3) > p.revealed(4));
        for (int n = 2; n <= 24; n++) {
            TowerPlan q = new TowerPlan(n);
            assertTrue(q.side(n - 1) <= 16.01, n + " teams");
            assertEquals(-q.side(0), q.side(n - 1), 1e-9);
            assertTrue(q.width() < q.spacing());
        }
    }
}
