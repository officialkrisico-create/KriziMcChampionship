package nl.kmc.kmccore.host;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.IntPredicate;

import static org.junit.jupiter.api.Assertions.*;

class HostStageSpotTest {

    /** A flat floor at y=63 (solid), air above, optionally with a hole; everything from roofY upwards is solid (a ceiling). */
    private static HostStageSpot.Terrain flat(IntPredicate floorAt, int roofY) {
        return new HostStageSpot.Terrain() {
            @Override public boolean solid(int x, int y, int z) { return (y == 63 && floorAt.test(x)) || y >= roofY; }
            @Override public boolean passable(int x, int y, int z) { return !solid(x, y, z); }
        };
    }

    @Test
    void standsOnTheFloorAtTheCentre() {
        var s = HostStageSpot.find(flat(x -> true, 200), List.of(new double[]{10, 10}), 0, 0, 64);
        assertNotNull(s);
        assertEquals(64.0, s.y());
        assertEquals(10.5, s.x());
    }

    @Test
    void looksTowardsThePlayers() {
        var s = HostStageSpot.find(flat(x -> true, 200), List.of(new double[]{0, 0}), 0, 20, 64);
        assertEquals(0f, s.yaw(), 3f);                       // players to the south = yaw 0
        var w = HostStageSpot.find(flat(x -> true, 200), List.of(new double[]{0, 0}), -20, 0, 64);
        assertEquals(90f, w.yaw(), 3f);                      // players to the west = yaw 90
    }

    @Test
    void movesAwayFromAHoleAtTheCentre() {
        // no floor for x in 5..15 (the middle of the arena is a gap): the host stands on the nearest ring with floor
        var s = HostStageSpot.find(flat(x -> x < 5 || x > 15, 200), List.of(new double[]{10, 0}), 0, 0, 64);
        assertNotNull(s);
        assertTrue(s.x() < 5 || s.x() > 15, "stood in the hole at x=" + s.x());
    }

    @Test
    void usesTheNextCentreWhenTheFirstHasNoGround() {
        var s = HostStageSpot.find(flat(x -> x > 100, 200), List.of(new double[]{0, 0}, new double[]{105, 0}), 0, 0, 64);
        assertNotNull(s);
        assertTrue(s.x() > 100);
    }

    @Test
    void needsRoomAboveTheHead() {
        // a roof directly above the floor: there is no standing room at all
        assertNull(HostStageSpot.find(flat(x -> true, 65), List.of(new double[]{0, 0}), 0, 0, 64));
    }

    @Test
    void returnsNullWhenThereIsNothingToStandOn() {
        assertNull(HostStageSpot.find(flat(x -> false, 200), List.of(new double[]{0, 0}), 0, 0, 64));
    }
}
