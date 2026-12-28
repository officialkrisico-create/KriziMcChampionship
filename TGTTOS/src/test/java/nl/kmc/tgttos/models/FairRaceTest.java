package nl.kmc.tgttos.models;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class FairRaceTest {

    private static final double[] MIN = {10, 0, -2}, MAX = {11, 3, 2};

    private static double[] p(double x, double y, double z) { return new double[]{x, y, z}; }

    @Test
    void aFastPlayerCannotJumpOverTheFinish() {
        assertEquals(0.5, Crossing.enters(p(8, 1, 0), p(12, 1, 0), MIN, MAX), 1e-9);
        assertEquals(-1, Crossing.enters(p(8, 5, 0), p(12, 5, 0), MIN, MAX), "over it is not through it");
        assertEquals(0, Crossing.enters(p(10.5, 1, 0), p(10.5, 1, 0), MIN, MAX), "standing in it counts");
        assertEquals(-1, Crossing.enters(p(8, 1, 0), p(9.9, 1, 0), MIN, MAX));
    }

    @Test
    void whoCrossesEarlierInTheTickIsFirst() {
        double near = Crossing.enters(p(9.9, 1, 0), p(10.3, 1, 0), MIN, MAX), far = Crossing.enters(p(9.7, 1, 0), p(10.1, 1, 0), MIN, MAX);
        assertTrue(near < far);
    }

    @Test
    void checkpointsLookAtTheWholeStep() {
        assertEquals(1, Crossing.distance(p(0, 0, 0), p(10, 0, 0), p(5, 0, 1)), 1e-9);
        assertEquals(5, Crossing.distance(p(0, 0, 0), p(10, 0, 0), p(-3, 4, 0)), 1e-9);
        assertEquals(2, Crossing.distance(p(0, 0, 0), p(0, 0, 0), p(0, 2, 0)), 1e-9);
    }

    @Test
    void variantsOnlyWhereTheyWork() {
        for (int i = 0; i < 200; i++) {
            MapVariant none = MapVariant.pick(1, List.of("backstep", "strict", "shove", "onzin"), 0, new Random(i));
            assertEquals(MapVariant.SHOVE, none);
            assertNull(MapVariant.pick(1, List.of("backstep"), 1, new Random(i)));
        }
        assertNull(MapVariant.pick(0, List.of("shove"), 3, new Random(1)));
        assertNull(MapVariant.pick(1, List.of(), 3, new Random(1)));
    }

    @Test
    void touchedCheckpointsAreForgottenOnTheNextMap() {
        RunnerState r = new RunnerState(java.util.UUID.randomUUID(), "x");
        r.startRound();
        r.setLastCheckpointIndex(2);
        r.setLastCheckpointIndex(-1);
        assertTrue(r.hasTouched(2));
        assertFalse(r.hasTouched(1));
        r.startRound();
        assertFalse(r.hasTouched(2));
    }
}
