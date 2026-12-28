package nl.kmc.laser;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ColorMixTest {

    @Test
    void primariesMakeTheSecondaries() {
        assertEquals("YELLOW", ColorMix.mix(List.of("RED", "GREEN")));
        assertEquals("PURPLE", ColorMix.mix(List.of("red", "blue")));
        assertEquals("CYAN", ColorMix.mix(List.of("GREEN", "BLUE")));
        assertEquals("WHITE", ColorMix.mix(List.of("RED", "GREEN", "BLUE")));
    }

    @Test
    void mixedColoursAreTakenApart() {
        assertEquals("WHITE", ColorMix.mix(List.of("YELLOW", "BLUE")));
        assertEquals("WHITE", ColorMix.mix(List.of("PURPLE", "GREEN")));
        assertEquals("YELLOW", ColorMix.mix(List.of("YELLOW", "RED")));
    }

    @Test
    void oneColourOrAnUnmixableOneMakesNothing() {
        assertNull(ColorMix.mix(List.of("RED")));
        assertNull(ColorMix.mix(List.of("RED", "RED")));
        assertNull(ColorMix.mix(List.of("RED", "ORANGE")));
        assertNull(ColorMix.mix(List.of()));
        assertNull(ColorMix.mix(null));
    }
}
