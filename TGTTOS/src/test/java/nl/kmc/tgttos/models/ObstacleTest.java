package nl.kmc.tgttos.models;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ObstacleTest {

    private final Obstacle swing = new Obstacle(Obstacle.Kind.SWING, 0, 13, 0, -90, 10.4, 80, 0), spin = new Obstacle(Obstacle.Kind.SPIN, 0, 1.45, 0, -90, 7, 80, 0);

    @Test void survivesTheConfig() {
        assertEquals(swing, Obstacle.parse(swing.toText()));
        assertEquals(spin, Obstacle.parse(spin.toText()));
        assertNull(Obstacle.parse("onzin;1;2"));
    }

    @Test void theHammerHitsInTheMiddleAndMissesAtTheEndOfItsSwing() {
        double[] way = swing.hit(0, 0, 1, 0);
        assertNotNull(way);
        assertNull(swing.hit(20, 0, 1, 0));                              // a quarter further it hangs far to the side
        double[] later = swing.head(1);
        assertTrue(later[0] * way[0] + later[2] * way[1] > 0, "you are knocked the way the hammer goes");
        double[] back = swing.hit(40, 0, 1, 0);
        assertTrue(back[0] * way[0] + back[1] * way[1] < 0, "and the other way when it comes back");
    }

    @Test void theBeamCanBeJumped() {
        assertNotNull(spin.hit(0, 4, 1, 0));
        assertNull(spin.hit(0, 4, 2.0, 0), "a jump of one block is enough");
        assertNull(spin.hit(0, 0, 1, 4), "the beam is not there yet");
        assertNotNull(spin.hit(20, 0, 1, 4));
        double[] way = spin.hit(0, 4, 1, 0);
        double a = spin.angle(1);
        assertTrue(way[1] * Math.sin(a) > 0, "knocked the way it turns");
    }

    @Test void aRingCountsForTheWholeStep() {
        Obstacle ring = new Obstacle(Obstacle.Kind.RING, 10, 5, 0, -90, 4, 80, 0);
        assertTrue(ring.through(new double[]{5, 5, 0}, new double[]{15, 5, 0}));
        assertFalse(ring.through(new double[]{5, 12, 0}, new double[]{15, 12, 0}));
    }
}
