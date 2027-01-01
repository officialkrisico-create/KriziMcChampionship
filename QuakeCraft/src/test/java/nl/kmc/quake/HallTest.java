package nl.kmc.quake;

import nl.kmc.quake.models.*;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class HallTest {

    @Test void aGunOverheatsOnlyWhenYouKeepFiringFast() {
        Heat slow = new Heat(0.13), fast = new Heat(0.13);
        for (int i = 0; i < 60; i++) assertFalse(slow.shot(i * 1500L, 0.2), "normal fire, shot " + i);
        int n = 0;
        while (!fast.shot(n * 750L, 0.2)) { n++; assertTrue(n < 30); }
        assertTrue(n > 6, "rapid fire gives at least a handful of shots: " + n);
        assertTrue(fast.jammed(n * 750L) && fast.look(n * 750L) == 2);
        assertFalse(fast.jammed(n * 750L + 4000));
    }

    @Test void pulsesFollowTheLinesToTheFight() {
        Circuits c = new Circuits();
        for (int i = 0; i < 30; i++) c.add(i, 0);
        for (int i = 1; i < 20; i++) c.add(15, i);
        var roads = c.to(2, 3, 8, 40, 5);
        assertTrue(roads.size() >= 2);
        for (var r : roads) {
            assertEquals(new Circuits.Cell(2, 0), r.getLast());
            for (int i = 1; i < r.size(); i++) assertTrue(Math.abs(r.get(i).x() - r.get(i - 1).x()) <= 1 && Math.abs(r.get(i).z() - r.get(i - 1).z()) <= 1);
        }
        assertTrue(c.to(100, 100, 8, 40, 5).isEmpty());
    }

    @Test void aWallOfLightIsLongAndStops() {
        Trail t = new Trail(4);
        Trail.Piece gone = null;
        for (int i = 0; i < 40; i++) { var g = t.ride(i, 64, 0, i + 1, 0); if (g != null) gone = g; }
        assertEquals(4, t.pieces().size());
        assertNotNull(gone);
        assertTrue(t.touches(30, 64, 0.3, 0.5));
        assertFalse(t.touches(30, 64, 1, 0.5));
        assertFalse(t.touches(5, 64, 0, 0.5), "the old part is gone");
        assertFalse(t.touches(30, 66, 0, 0.5), "jumped over it");
    }

    @Test void everythingHappensOnceInARound() {
        for (int s = 0; s < 50; s++) for (var v : RoundPlan.Variant.values()) {
            var l = RoundPlan.of(180, v, new Random(s));
            assertEquals(v == RoundPlan.Variant.CYCLES ? 0 : 1, l.stream().filter(m -> m.event() == RoundPlan.Event.RULE).count());
            assertEquals(1, l.stream().filter(m -> m.event() == RoundPlan.Event.DARK).count());
            for (int i = 1; i < l.size(); i++) assertTrue(l.get(i).second() - l.get(i - 1).second() >= 30, "time for each of them");
            assertTrue(l.getLast().second() < 165);
        }
    }

    @Test void theColoursExist() {
        for (var r : RoundPlan.Rule.values()) for (String c : new String[]{"BLUE", "LIGHT_BLUE", "ORANGE", "RED"}) for (String k : new String[]{"_STAINED_GLASS", "_CONCRETE", "_WOOL"}) {
            String to = RoundPlan.colour(c + k, r);
            assertNotNull(org.bukkit.Material.getMaterial(to), to);
        }
        assertNull(RoundPlan.colour("WHITE_STAINED_GLASS", RoundPlan.Rule.MOON));
        assertNull(RoundPlan.colour("COAL_BLOCK", RoundPlan.Rule.MOON));
    }

    @Test void theTrainTakesTheEmptyLane() {
        int[] full = new int[40];
        java.util.Arrays.fill(full, 9);
        full[20] = full[19] = full[21] = 0;                   // the middle does not count
        full[29] = full[30] = full[31] = 1;
        assertEquals(30, RoundPlan.lane(full, 20, 6));
    }
}
