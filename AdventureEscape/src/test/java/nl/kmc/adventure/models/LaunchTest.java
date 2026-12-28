package nl.kmc.adventure.models;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LaunchTest {

    @Test
    void lookingSouthLaunchesPlusZ() {
        double[] v = Launch.velocity(0, 1.5, 0.9);
        assertEquals(0, v[0], 1e-9);
        assertEquals(0.9, v[1], 1e-9);
        assertEquals(1.5, v[2], 1e-9);
    }

    @Test
    void lookingEastLaunchesPlusX() {
        double[] v = Launch.velocity(-90, 1.0, 0.5);
        assertEquals(1.0, v[0], 1e-9);
        assertEquals(0, v[2], 1e-9);
    }

    @Test
    void theHorizontalSpeedIsTheForwardValueInEveryDirection() {
        for (int yaw = -180; yaw <= 180; yaw += 15) {
            double[] v = Launch.velocity(yaw, 2.0, 1.0);
            assertEquals(2.0, Math.hypot(v[0], v[2]), 1e-9);
        }
    }

    @Test
    void aPureBounceHasNoHorizontalPart() {
        double[] v = Launch.velocity(123, 0, 1.6);
        assertEquals(0, v[0], 1e-9);
        assertEquals(0, v[2], 1e-9);
        assertEquals(1.6, v[1], 1e-9);
    }
}
