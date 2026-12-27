package nl.kmc.kmccore.presentation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WinnerFlyoverTest {

    @Test
    void theCameraStaysOnTheCircleAndLooksAtTheCentre() {
        double[][] spots = WinnerFlyover.orbit(10, 64, -5, 7, 2.2, 6, 0, Math.PI);
        assertEquals(6, spots.length);
        for (double[] s : spots) {
            assertEquals(7, Math.hypot(s[0] - 10, s[2] + 5), 1e-9, "radius");
            assertEquals(66.2, s[1], 1e-9, "height above the centre");
            assertTrue(s[4] > 0, "looking down at the winner");
        }
    }

    @Test
    void theYawPointsFromTheCameraToTheCentre() {
        double[][] s = WinnerFlyover.orbit(0, 0, 0, 5, 0, 2, 0, 0);       // the camera at +x looks towards -x: yaw 90
        assertEquals(90.0, s[0][3], 1e-6);
        double[][] t = WinnerFlyover.orbit(0, 0, 0, 5, 0, 1, Math.PI / 2, 0);   // the camera at +z looks towards -z: yaw 180
        assertEquals(180.0, Math.abs(t[0][3]), 1e-6);
    }

    @Test
    void everyWaypointLastsAtLeastFiveTicks() {
        assertEquals(java.util.List.of(20, 20, 20, 20, 20, 20), WinnerFlyover.waypointDurations(6, 6));
        assertEquals(5, WinnerFlyover.waypointDurations(1, 12).get(0));
    }

    @Test
    void confettiGrowsWithTheMarginOfTheWin() {
        assertEquals(1, Confetti.intensity(500, 480));       // a close finish
        assertEquals(2, Confetti.intensity(500, 400));
        assertEquals(3, Confetti.intensity(500, 100));       // a runaway
        assertEquals(1, Confetti.intensity(0, 0));
        assertTrue(Confetti.perTick(3) > Confetti.perTick(2) && Confetti.perTick(2) > Confetti.perTick(1));
        assertEquals(Confetti.perTick(3), Confetti.perTick(9), "intensity is capped at 3");
    }
}
