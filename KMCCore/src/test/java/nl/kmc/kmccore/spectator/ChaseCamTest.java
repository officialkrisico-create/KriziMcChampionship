package nl.kmc.kmccore.spectator;

import nl.kmc.kmccore.spectator.ChaseCam.Pose;
import nl.kmc.kmccore.spectator.ChaseCam.View;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ChaseCamTest {

    @Test
    void yawZeroLooksSouthAndNinetyLooksWest() {
        double[] s = ChaseCam.direction(0);
        assertEquals(0, s[0], 1e-9);
        assertEquals(1, s[1], 1e-9);
        double[] w = ChaseCam.direction(90);
        assertEquals(-1, w[0], 1e-9);
        assertEquals(0, w[1], 1e-9);
    }

    @Test
    void theChaseCameraSitsBehindAndAboveAndLooksAtThePlayer() {
        Pose p = ChaseCam.ideal(View.CHASE, 10, 64, 10, 0f, 4, 2, 0);     // the player looks south, so the camera is north of him
        assertEquals(10, p.x(), 1e-9);
        assertEquals(6, p.z(), 1e-9);
        assertEquals(66, p.y(), 1e-9);
        assertEquals(0f, p.yaw(), 1e-3);            // it looks south, the same way
        assertTrue(p.pitch() > 0 && p.pitch() < 45, "looks slightly down: " + p.pitch());
    }

    @Test
    void theCameraAlwaysLooksAtThePlayerWhateverTheView() {
        for (double angle = 0; angle < 360; angle += 45) {
            Pose p = ChaseCam.ideal(View.ORBIT, 0, 70, 0, 30f, 5, 2, angle);
            double[] d = ChaseCam.direction(p.yaw());
            // walking from the camera along its yaw reaches the player's x/z
            double t = Math.hypot(p.x(), p.z());
            assertEquals(0, p.x() + d[0] * t, 1e-6, "angle " + angle);
            assertEquals(0, p.z() + d[1] * t, 1e-6, "angle " + angle);
            assertEquals(5, t, 1e-6);
        }
    }

    @Test
    void orbitMovesTheCameraAroundTheSameDistance() {
        Pose a = ChaseCam.ideal(View.ORBIT, 0, 0, 0, 0f, 5, 2, 0);
        Pose b = ChaseCam.ideal(View.ORBIT, 0, 0, 0, 0f, 5, 2, 90);
        assertNotEquals(a.x(), b.x(), 1e-6);
        assertEquals(Math.hypot(a.x(), a.z()), Math.hypot(b.x(), b.z()), 1e-9);
    }

    @Test
    void easingMovesPartOfTheWayAndTakesTheShortWayRoundForAngles() {
        Pose cur = new Pose(0, 0, 0, 170f, 0f), want = new Pose(10, 4, -10, -170f, 20f);
        Pose half = ChaseCam.ease(cur, want, 0.5);
        assertEquals(5, half.x(), 1e-9);
        assertEquals(2, half.y(), 1e-9);
        assertEquals(10f, half.pitch(), 1e-4);
        assertEquals(180f, Math.abs(half.yaw()), 1e-3, "170 to -170 goes through 180, not through 0");
        assertEquals(want.x(), ChaseCam.ease(cur, want, 1).x(), 1e-9);
        assertEquals(cur.x(), ChaseCam.ease(cur, want, 0).x(), 1e-9);
    }

    @Test
    void aWallPullsTheCameraCloser() {
        assertEquals(4.0, ChaseCam.clearDistance(4.0, Double.NaN), 1e-9);
        assertEquals(4.0, ChaseCam.clearDistance(4.0, 9.0), 1e-9);
        assertEquals(1.6, ChaseCam.clearDistance(4.0, 2.0), 1e-9);
        assertEquals(0.6, ChaseCam.clearDistance(4.0, 0.2), 1e-9, "never inside the player");
    }

    @Test
    void wrapKeepsAnglesInRange() {
        assertEquals(-170f, ChaseCam.wrap(190f), 1e-4);
        assertEquals(170f, ChaseCam.wrap(-190f), 1e-4);
        assertEquals(10f, ChaseCam.wrap(370f), 1e-4);
    }

    @Test
    void viewsParse() {
        assertEquals(View.ORBIT, View.parse(" orbit "));
        assertNull(View.parse("fly"));
    }
}
