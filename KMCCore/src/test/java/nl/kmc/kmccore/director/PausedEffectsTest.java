package nl.kmc.kmccore.director;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PausedEffectsTest {

    /** Counts down like the server and looks every other tick, like the pause does. */
    @Test
    void noEffectRunsOutDuringAPause() {
        for (int start : new int[]{4, 9, 10, 11, 15, 200}) {
            int left = start;
            for (int tick = 1; tick <= 2000; tick++) {
                left--;
                assertTrue(left > 0, "an effect of " + start + " ticks ran out");
                if (tick % 2 == 0 && PausedEffects.due(start, left, 10)) left = start;
            }
            if (PausedEffects.due(start, left, 0)) left = start;
            assertEquals(start, left);
        }
    }

    @Test
    void aLongerEffectThatCameLaterIsLeftAlone() { assertFalse(PausedEffects.due(100, 300, 0)); }
}
