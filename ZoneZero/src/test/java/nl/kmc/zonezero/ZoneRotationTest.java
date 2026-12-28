package nl.kmc.zonezero;

import nl.kmc.zonezero.ZoneRotation.Move;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ZoneRotationTest {

    private static final List<String> ALL = List.of("a", "b", "c", "d", "e");

    @Test
    void theNumberOfOpenZonesIsClamped() {
        assertEquals(5, ZoneRotation.activeCount(5, 0));
        assertEquals(5, ZoneRotation.activeCount(5, 9));
        assertEquals(3, ZoneRotation.activeCount(5, 3));
        assertEquals(0, ZoneRotation.activeCount(0, 3));
        assertEquals(1, ZoneRotation.activeCount(5, 1));
    }

    @Test
    void theStartHasTheWantedNumberOfDifferentZones() {
        for (int seed = 0; seed < 50; seed++) {
            Set<String> s = ZoneRotation.initial(ALL, 3, new Random(seed));
            assertEquals(3, s.size());
            assertTrue(ALL.containsAll(s));
        }
        assertEquals(5, ZoneRotation.initial(ALL, 0, new Random(1)).size());
    }

    @Test
    void aMoveClosesAnOpenZoneAndOpensAClosedOne() {
        Set<String> active = new LinkedHashSet<>(List.of("a", "b", "c"));
        for (int seed = 0; seed < 100; seed++) {
            Move m = ZoneRotation.next(ALL, active, null, null, new Random(seed));
            assertTrue(active.contains(m.leaving()));
            assertFalse(active.contains(m.arriving()));
        }
    }

    @Test
    void theZoneThatJustOpenedStaysPutAndTheOneThatJustClosedDoesNotComeBackAtOnce() {
        Set<String> active = new LinkedHashSet<>(List.of("a", "b", "c"));
        Set<String> leaving = new HashSet<>(), arriving = new HashSet<>();
        Random rnd = new Random(42);
        for (int i = 0; i < 200; i++) {
            Move m = ZoneRotation.next(ALL, active, "a", "d", rnd);
            leaving.add(m.leaving());
            arriving.add(m.arriving());
        }
        assertEquals(Set.of("b", "c"), leaving);
        assertEquals(Set.of("e"), arriving);
    }

    @Test
    void justMovedZoneIsNotExcludedWhenItIsTheOnlyOpenOne() {
        Move m = ZoneRotation.next(List.of("a", "b"), new LinkedHashSet<>(List.of("a")), "a", "b", new Random(1));
        assertEquals("a", m.leaving());
        assertEquals("b", m.arriving());
    }

    @Test
    void nothingMovesWhenEveryZoneIsOpen() {
        assertNull(ZoneRotation.next(ALL, new LinkedHashSet<>(ALL), null, null, new Random(1)));
        assertNull(ZoneRotation.next(ALL, new LinkedHashSet<>(), null, null, new Random(1)));
    }
}
