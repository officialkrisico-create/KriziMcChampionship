package nl.kmc.hitw.wall;

import nl.kmc.hitw.managers.PowerupOrbs;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** The spinner (a round window with turning spokes), the plate wall (a slit that a plate opens) and the orb kinds. */
class WallShapes3Test {

    private static final double ARRIVED = 18;         // the platform radius in the test context: the wall has arrived
    private WallTypes types;

    private static WallBuildContext ctx(long seed, double anchor) {
        return new WallBuildContext(22, anchor, 8, 17, 1.0, new Random(seed), 40, 18, List.of(), Map.of());
    }

    private static WallTypeDef def(String id, String shape, Map<String, Object> o) {
        return new WallTypeDef(id, shape, id, "GRAY_CONCRETE", 1, 3.0, 13, 0, 5.0, 1.0, 1.0, o);
    }

    @BeforeEach
    void setUp() {
        types = new WallTypes();
        types.register(def("SPINNER", "SPINNER", Map.of("radius", 3.0, "turns", 1.5)));
        types.register(def("PLATE", "PLATE", Map.of("slit", 1.4, "gate", 4.6, "plate-radius", 1.3)));
    }

    private static boolean hit(WallShape w, double s, double u, double py, double height) {
        return WallCollision.hits(w, 0, 0, 0, s, 0, s, py, u, height, 0.3);
    }

    @Test
    void theSpinnerCanBeWalkedThroughOnceItHasArrived() {
        for (int seed = 0; seed < 200; seed++) {
            WallShape w = types.build("SPINNER", ctx(seed, (seed % 9) - 4));
            assertTrue(w.hasGap());
            assertFalse(hit(w, ARRIVED, w.gapCenter(), 0, 1.8), "free part of the circle, seed " + seed);
        }
    }

    @Test
    void theSpinnerKeepsTheSameNumberOfRectanglesWhileItTurns() {
        WallShape w = types.build("SPINNER", ctx(1, 0));
        int n = w.solidsAt(40).size();
        for (double s = 40; s >= 18; s -= 1.5) assertEquals(n, w.solidsAt(s).size(), "s=" + s);
    }

    @Test
    void theSpinnerSpokesMoveWhileItComesCloser() {
        WallShape w = types.build("SPINNER", ctx(2, 0));
        assertNotEquals(w.solidsAt(40).toString(), w.solidsAt(28).toString(), "the spokes have turned");
        assertEquals(w.solidsAt(18).toString(), w.solidsAt(10).toString(), "they stand still once it has arrived");
    }

    @Test
    void theSpinnerWallIsClosedOutsideTheCircle() {
        WallShape w = types.build("SPINNER", ctx(3, 0));
        assertTrue(hit(w, ARRIVED, w.gapCenter() + 6, 0, 1.8), "next to the window is wall");
        assertTrue(hit(w, ARRIVED, w.gapCenter(), 8, 1.0), "above the window is wall");
    }

    @Test
    void thePlateWallIsASlitUntilThePlateIsPressed() {
        for (int seed = 0; seed < 100; seed++) {
            WallShape w = types.build("PLATE", ctx(seed, (seed % 7) - 3));
            PlateMotion pm = (PlateMotion) w.motion();
            double c = w.gapCenter();
            assertFalse(pm.pressed());
            assertFalse(hit(w, ARRIVED, c, 0, 1.8), "the slit can be walked through, seed " + seed);
            assertTrue(hit(w, ARRIVED, c + 1.5, 0, 1.8), "but the wall is close beside it");
            pm.press();
            assertTrue(pm.pressed());
            assertFalse(hit(w, ARRIVED, c + 1.5, 0, 1.8), "the gate is wide once the plate is pressed");
            assertTrue(hit(w, ARRIVED, c + 3.5, 0, 1.8), "but not wider than the gate");
        }
    }

    @Test
    void thePlateLiesOnThePlatformAwayFromTheLaneOfTheGap() {
        for (int seed = 0; seed < 300; seed++) {
            WallShape w = types.build("PLATE", ctx(seed, (seed % 9) - 4));
            PlateMotion pm = (PlateMotion) w.motion();
            assertTrue(Math.abs(pm.u - w.gapCenter()) >= 4.6 / 2 + 1.5 - 1e-9, "away from the gap, seed " + seed);
            assertTrue(Math.hypot(pm.u, pm.s) < 18, "on the platform, seed " + seed);
        }
    }

    @Test
    void thePlateOnlyCoversItsOwnSpot() {
        PlateMotion pm = new PlateMotion(p -> List.of(), 0, 0, 1.3);
        pm.place(10, 10, null);
        assertTrue(pm.covers(10.5, 10.5));
        assertFalse(pm.covers(12, 10));
    }

    @Test
    void orbKindsParseAndPickFromTheEnabledOnes() {
        assertEquals(PowerupOrbs.Kind.SLOWMO, PowerupOrbs.Kind.parse(" slowmo "));
        assertNull(PowerupOrbs.Kind.parse("fly"));
        Random r = new Random(5);
        for (int i = 0; i < 100; i++) assertEquals(PowerupOrbs.Kind.LEAP, PowerupOrbs.Kind.pick(List.of("leap", "nope"), r));
        assertNull(PowerupOrbs.Kind.pick(List.of(), r));
        assertNull(PowerupOrbs.Kind.pick(null, r));
    }
}
