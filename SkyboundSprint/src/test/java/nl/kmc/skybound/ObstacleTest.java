package nl.kmc.skybound;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ObstacleTest {

    private static Obstacle sweeper() {
        Obstacle o = new Obstacle("s", Obstacle.Type.SWEEPER);
        o.length = 4; o.period = 40; o.height = 0.5;
        return o;
    }

    @Test
    void theArmHitsEverybodyInReachOnceEveryHalfTurn() {
        Obstacle o = sweeper();
        for (double r = 0.5; r <= 4; r += 0.5) for (int deg = 0; deg < 360; deg += 15) {
            double[] p = {Math.cos(Math.toRadians(deg)) * r, 0, Math.sin(Math.toRadians(deg)) * r};
            int hits = 0;
            for (int t = 0; t < 20; t += 2) if (o.hit(t, t + 2, p, p) != null) hits++;
            assertTrue(hits > 0, "missed at " + r + " and " + deg);
        }
    }

    @Test
    void jumpingOverItAndStandingOutsideIsSafe() {
        Obstacle o = sweeper();
        assertNull(o.hit(0, 40, new double[]{2, 0.6, 0}, new double[]{2, 0.6, 0}));
        assertNull(o.hit(0, 40, new double[]{4.7, 0, 0}, new double[]{4.7, 0, 0}));
    }

    @Test
    void aFastArmDoesNotSkipAnybody() {
        Obstacle o = sweeper();
        o.period = 18;                                                // almost 30 blocks per second at the tip
        double[] p = {0, 0, 3.9};
        int hits = 0;
        for (int t = 0; t < 9; t++) if (o.hit(t, t + 1, p, p) != null) hits++;
        assertTrue(hits > 0);
    }

    @Test
    void aFastRunnerDoesNotGoThroughASlider() {
        Obstacle o = new Obstacle("b", Obstacle.Type.SLIDER);
        o.width = o.depth = o.height = 1;
        o.z2 = 0;
        assertNotNull(o.hit(0, 2, new double[]{-3, 0, 0}, new double[]{3, 0, 0}));
        assertNull(o.hit(0, 2, new double[]{-3, 0, 2}, new double[]{3, 0, 2}));
    }

    @Test
    void thePushGoesTheWayTheArmTurns() {
        Obstacle o = sweeper();
        Obstacle.Push a = o.hit(0, 0.1, new double[]{3, 0, 0}, new double[]{3, 0, 0});
        assertTrue(a.z() > 0.5);
        o.period = -40;
        Obstacle.Push b = o.hit(0, 0.1, new double[]{3, 0, 0}, new double[]{3, 0, 0});
        assertTrue(b.z() < -0.5);
    }

    @Test
    void blinkGivesAWarningAndRepeats() {
        Obstacle o = new Obstacle("k", Obstacle.Type.BLINK);
        assertEquals(2, o.state(0));
        assertEquals(1, o.state(45));
        assertEquals(0, o.state(60));
        assertEquals(0, o.state(99));
        assertEquals(2, o.state(100));
        assertTrue(o.problems().isEmpty());
    }

    @Test
    void impossibleObstaclesAreRefused() {
        Obstacle o = sweeper();
        assertTrue(o.problems().isEmpty());
        o.period = 0;
        assertFalse(o.problems().isEmpty());
        o.period = 12;
        assertFalse(o.problems().isEmpty(), "too fast at the tip");
        assertTrue(sweeper().everTouches(1, 0, 1));
        assertFalse(sweeper().everTouches(6, 0, 1));
    }
}
