package nl.kmc.tgttos.models;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MapTwistTest {

    @Test
    void parseKnowsTheIdsAndIgnoresCase() {
        assertEquals(MapTwist.SPEED, MapTwist.parse("speed"));
        assertEquals(MapTwist.DARK, MapTwist.parse("  Dark "));
        assertNull(MapTwist.parse("lava"));
        assertNull(MapTwist.parse(null));
    }

    @Test
    void zeroChanceNeverRollsATwist() {
        Random r = new Random(1);
        for (int i = 0; i < 200; i++) assertNull(MapTwist.pick(0, List.of("speed"), r));
    }

    @Test
    void fullChanceAlwaysRollsOneOfTheEnabledTwists() {
        Random r = new Random(2);
        Set<MapTwist> seen = EnumSet.noneOf(MapTwist.class);
        for (int i = 0; i < 300; i++) {
            MapTwist t = MapTwist.pick(1.0, List.of("speed", "leap", "nonsense"), r);
            assertNotNull(t);
            seen.add(t);
        }
        assertEquals(EnumSet.of(MapTwist.SPEED, MapTwist.LEAP), seen);
    }

    @Test
    void nothingEnabledMeansNoTwist() {
        assertNull(MapTwist.pick(1.0, List.of(), new Random(3)));
        assertNull(MapTwist.pick(1.0, List.of("nonsense"), new Random(3)));
        assertNull(MapTwist.pick(1.0, null, new Random(3)));
    }

    @Test
    void theChanceIsRoughlyRespected() {
        Random r = new Random(4);
        int hits = 0;
        for (int i = 0; i < 2000; i++) if (MapTwist.pick(0.3, List.of("heavy"), r) != null) hits++;
        assertTrue(hits > 450 && hits < 750, "hits " + hits);
    }
}
