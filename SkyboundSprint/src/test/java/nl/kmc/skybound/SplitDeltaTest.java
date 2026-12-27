package nl.kmc.skybound;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SplitDeltaTest {

    @Test
    void fasterThanYourBestIsGreenAndNegative() {
        assertEquals("§a-0.50s", SkyboundSprintManager.splitDelta(9_500, 10_000));
    }

    @Test
    void slowerThanYourBestIsRedAndPositive() {
        assertEquals("§c+1.25s", SkyboundSprintManager.splitDelta(11_250, 10_000));
    }

    @Test
    void exactlyYourBestCountsAsGreen() {
        assertEquals("§a+0.00s", SkyboundSprintManager.splitDelta(10_000, 10_000));
    }
}
