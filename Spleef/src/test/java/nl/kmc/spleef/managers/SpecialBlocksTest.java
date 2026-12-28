package nl.kmc.spleef.managers;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class SpecialBlocksTest {

    private static LinkedHashMap<String, Double> chances() {
        LinkedHashMap<String, Double> m = new LinkedHashMap<>();
        m.put("PACKED_ICE", 0.10);
        m.put("BLUE_ICE", 0.05);
        return m;
    }

    @Test
    void theSharesAreLaidOutOneAfterTheOther() {
        assertEquals("PACKED_ICE", SpecialBlocks.pick("SNOW_BLOCK", chances(), 0.0));
        assertEquals("PACKED_ICE", SpecialBlocks.pick("SNOW_BLOCK", chances(), 0.099));
        assertEquals("BLUE_ICE", SpecialBlocks.pick("SNOW_BLOCK", chances(), 0.10));
        assertEquals("BLUE_ICE", SpecialBlocks.pick("SNOW_BLOCK", chances(), 0.149));
        assertEquals("SNOW_BLOCK", SpecialBlocks.pick("SNOW_BLOCK", chances(), 0.151));
        assertEquals("SNOW_BLOCK", SpecialBlocks.pick("SNOW_BLOCK", chances(), 0.99));
    }

    @Test
    void withoutSpecialBlocksEverythingIsTheBase() {
        assertEquals("SNOW_BLOCK", SpecialBlocks.pick("SNOW_BLOCK", new LinkedHashMap<>(), 0.5));
    }

    @Test
    void theMixRoughlyFollowsTheShares() {
        Random r = new Random(3);
        int ice = 0, blue = 0, n = 20000;
        for (int i = 0; i < n; i++) {
            String m = SpecialBlocks.pick("SNOW_BLOCK", chances(), r.nextDouble());
            if (m.equals("PACKED_ICE")) ice++; else if (m.equals("BLUE_ICE")) blue++;
        }
        assertEquals(0.10, ice / (double) n, 0.015);
        assertEquals(0.05, blue / (double) n, 0.01);
    }

    @Test
    void hitsDefaultToOneAndNeverBelowOne() {
        assertEquals(1, SpecialBlocks.hits("SNOW_BLOCK", Map.of("PACKED_ICE", 2)));
        assertEquals(2, SpecialBlocks.hits("PACKED_ICE", Map.of("PACKED_ICE", 2)));
        assertEquals(1, SpecialBlocks.hits("PACKED_ICE", Map.of("PACKED_ICE", 0)));
    }
}
