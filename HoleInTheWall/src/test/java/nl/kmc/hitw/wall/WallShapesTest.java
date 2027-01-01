package nl.kmc.hitw.wall;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** The deep, moving and team walls: tunnels with bends, sliding/shrinking/flapping gaps, fake holes, colour gates and the charged-jump bar. */
class WallShapesTest {

    private WallTypes types;

    private static WallBuildContext ctx(long seed, double anchor, List<String> teams) {
        return new WallBuildContext(22, anchor, 8, 17, 1.0, new Random(seed), 40, 18, teams,
                Map.of("RED", "RED_CONCRETE", "BLUE", "BLUE_CONCRETE", "GREEN", "LIME_CONCRETE"));
    }

    private static WallTypeDef def(String id, String shape, Map<String, Object> o) {
        return new WallTypeDef(id, shape, id, "GRAY_CONCRETE", 1, 3.0, 5.0, 0, 5.0, 1.0, 1.0, o);
    }

    @BeforeEach
    void setUp() {
        types = new WallTypes();
        types.register(def("TUNNEL", "TUNNEL", Map.of("slices", 5, "bends", 2, "bend-shift", 1.1)));
        types.register(def("GATES", "GATES", Map.of("pillar", 0.8)));
        types.register(def("SLIDER", "SLIDER", Map.of("shift", 7.0)));
        types.register(def("SHRINK", "SHRINK", Map.of()));
        types.register(def("SHUTTER", "SHUTTER", Map.of("period", 8.0, "open", 0.62)));
        types.register(def("CEILING", "CEILING", Map.of()));
        types.register(def("FAKE", "FAKE", Map.of()));
        types.register(def("DOUBLE", "DOUBLE", Map.of("shift", 3.2, "slice", 0.8)));
        types.register(def("HOURGLASS", "HOURGLASS", Map.of("waist", 1.6)));
        types.register(new WallTypeDef("CHARGE", "MOTIF", "CHARGE", "LIGHT_BLUE_CONCRETE", 0, 2.6, 5.0, 0, 0, 0.8, 1.0, Map.of("motifs", List.of(".J"))));
    }

    @Test
    void aTunnelIsFiveSlicesDeepAndItsGapBendsByAtMostTheBendShift() {
        for (int seed = 0; seed < 100; seed++) {
            WallShape w = types.build("TUNNEL", ctx(seed, 0, List.of()));
            assertEquals(5, w.thickness(), 1e-9);
            assertEquals(10, w.solids().size(), "two solids per slice");
            double prevCentre = Double.NaN;
            for (int slice = 0; slice < 5; slice++) {
                Rect left = w.solids().get(slice * 2), right = w.solids().get(slice * 2 + 1);
                assertTrue(left.hasDepth() && right.hasDepth());
                assertEquals(left.s0(), right.s0(), 1e-9);
                assertEquals(1.0, left.s1() - left.s0(), 1e-9);
                double centre = (left.u1() + right.u0()) / 2;
                if (!Double.isNaN(prevCentre)) assertTrue(Math.abs(centre - prevCentre) <= 1.1 + 1e-9, "a bend is at most the bend shift, seed " + seed);
                prevCentre = centre;
            }
        }
    }

    @Test
    void aTunnelBlocksOnlyInsideItsOwnSlices() {
        WallShape w = types.build("TUNNEL", ctx(3, 0, List.of()));
        Rect firstLeft = w.solids().get(0);
        double sideU = firstLeft.u0() + 0.5;                     // inside the solid part of the first slice
        double s = 10;
        // standing in the first slice's solid: a hit; the same u but 3 blocks further along the wall's travel (past the tunnel): none
        double inSliceS = s + (firstLeft.s0() + firstLeft.s1()) / 2;
        assertTrue(WallCollision.hits(w, 0, 0, 0, s, 0, inSliceS, 0, sideU, 1.8, 0.3));
        assertFalse(WallCollision.hits(w, 0, 0, 0, s, 0, s + 6, 0, sideU, 1.8, 0.3));
    }

    @Test
    void everyPlayerHasAGateAndOnlyHisOwnTeamPassesIt() {
        List<String> teams = List.of("RED", "BLUE", "GREEN");
        WallShape w = types.build("GATES", ctx(1, 0, teams));
        for (String team : teams) {
            Rect gate = w.solids().stream().filter(r -> team.equals(r.gate())).findFirst().orElseThrow();
            double u = (gate.u0() + gate.u1()) / 2;
            assertFalse(WallCollision.hits(w, 0, 0, 0, 10, 0, 10, 0, u, 1.8, 0.3, team), team + " passes its own gate");
            for (String other : teams) {
                if (other.equals(team)) continue;
                assertTrue(WallCollision.hits(w, 0, 0, 0, 10, 0, 10, 0, u, 1.8, 0.3, other), other + " is stopped at the gate of " + team);
            }
        }
        assertEquals("RED_CONCRETE", w.solids().stream().filter(r -> "RED".equals(r.gate())).findFirst().orElseThrow().material());
    }

    @Test
    void theGatesAreInTheOrderOfTheTeamsLeftToRight() {
        WallShape w = types.build("GATES", ctx(2, 0, List.of("GREEN", "RED", "BLUE")));
        List<String> order = w.solids().stream().filter(r -> r.gate() != null).map(Rect::gate).toList();
        assertEquals(List.of("GREEN", "RED", "BLUE"), order);
    }

    @Test
    void movingWallsKeepTheSameNumberOfRectanglesWhereverTheyAre() {
        for (String type : List.of("SLIDER", "SHRINK", "SHUTTER", "CEILING")) {
            WallShape w = types.build(type, ctx(5, 0, List.of()));
            assertNotNull(w.motion(), type);
            int n = w.solids().size();
            for (double s = 45; s > -20; s -= 1.7) assertEquals(n, w.solidsAt(s).size(), type + " at s=" + s);
        }
    }

    @Test
    void aSlidingGapMovesWhileTheWallApproachesAndStopsAtThePlatform() {
        WallShape w = types.build("SLIDER", ctx(9, 0, List.of()));
        double centreAtSpawn = gapCentre(w.solidsAt(40)), centreAtEdge = gapCentre(w.solidsAt(18));
        assertTrue(Math.abs(centreAtEdge - centreAtSpawn) > 2.0, "the gap has slid");
        assertEquals(centreAtEdge, gapCentre(w.solidsAt(0)), 1e-9, "over the platform the gap stays");
        assertEquals(centreAtEdge, w.gapCenter(), 1e-9, "the next wall is planned from where this gap ends");
    }

    @Test
    void aShrinkingGapEndsAtItsRealWidth() {
        WallShape w = types.build("SHRINK", ctx(4, 0, List.of()));
        double wide = gapWidth(w.solidsAt(40)), narrow = gapWidth(w.solidsAt(5));
        assertTrue(wide > narrow + 1.0, "wide " + wide + " narrow " + narrow);
        assertEquals(3.0, narrow, 1e-6);
    }

    @Test
    void aShutterIsClosedForAPartOfItsPeriod() {
        WallShape w = types.build("SHUTTER", ctx(6, 0, List.of()));
        int open = 0, closed = 0;
        for (double s = 0; s < 8; s += 0.25) { if (gapWidth(w.solidsAt(s)) > 0.5) open++; else closed++; }
        assertTrue(open > 8 && closed > 4, "open " + open + " closed " + closed);
    }

    @Test
    void aFakeHoleIsShutWithGlass() {
        for (int seed = 0; seed < 50; seed++) {
            WallShape w = types.build("FAKE", ctx(seed, 0, List.of()));
            Rect fake = w.solids().stream().filter(r -> "LIGHT_BLUE_STAINED_GLASS".equals(r.material())).findFirst().orElseThrow();
            double fu = (fake.u0() + fake.u1()) / 2;
            assertTrue(WallCollision.hits(w, 0, 0, 0, 10, 0, 10, 0, fu, 1.8, 0.3), "the fake hole is solid");
            assertFalse(WallCollision.hits(w, 0, 0, 0, 10, 0, 10, 0, w.gapCenter(), 1.8, 0.3), "the real gap is open, seed " + seed);
            assertTrue(Math.abs(fu - w.gapCenter()) >= 3.0, "the fake is not next to the real one");
        }
    }

    @Test
    void theChargeBarIsOnlyClearedByTheChargedJump() {
        WallShape w = types.build("CHARGE", ctx(1, 0, List.of()));
        // the J slot is a tall bar of 1.9; the other slot of the motif is the open main slot
        Rect bar = w.solids().stream().filter(r -> r.y1() <= 1.95 && r.y1() > 1.85 && r.y0() == 0).findFirst().orElseThrow();
        double u = (bar.u0() + bar.u1()) / 2;
        assertTrue(WallCollision.hits(w, 0, 0, 0, 10, 0, 10, 0, u, 1.8, 0.3), "standing: hit");
        assertTrue(WallCollision.hits(w, 0, 0, 0, 10, 0, 10, 1.25, u, 1.8, 0.3), "a normal jump (1.25): hit");
        assertFalse(WallCollision.hits(w, 0, 0, 0, 10, 0, 10, 2.1, u, 1.8, 0.3), "the charged jump (above 1.9): clear");
        assertFalse(WallCollision.hits(w, 0, 0, 0, 10, 0, 10, 0, w.gapCenter(), 1.8, 0.3), "the main slot is a plain gap");
    }

    @Test
    void youPassTheHourglassOnEitherSideOfTheSand() {
        for (int seed = 0; seed < 60; seed++) {
            WallShape w = types.build("HOURGLASS", ctx(seed, seed % 9 - 4, List.of()));
            Rect heap = w.solids().stream().filter(r -> "YELLOW_CONCRETE".equals(r.material()) && r.y0() == 0).findFirst().orElseThrow();
            double c = (heap.u0() + heap.u1()) / 2, side = Math.abs(w.gapCenter() - c);
            assertFalse(WallCollision.hits(w, 0, 0, 0, 10, 0, 10, 0, c - side, 1.8, 0.3), "left of the sand, seed " + seed);
            assertFalse(WallCollision.hits(w, 0, 0, 0, 10, 0, 10, 0, c + side, 1.8, 0.3), "right of the sand, seed " + seed);
            for (double y : new double[]{0, 1.25}) assertTrue(WallCollision.hits(w, 0, 0, 0, 10, 0, 10, y, c, 1.8, 0.3), "not through or over the sand");
            assertEquals(2, w.openings(0, 18), "two ways, seed " + seed);
        }
    }

    @Test
    void aDoubleWallHasTwoGapsAtDifferentPlaces() {
        for (int seed = 0; seed < 50; seed++) {
            WallShape w = types.build("DOUBLE", ctx(seed, 0, List.of()));
            assertTrue(w.solids().stream().anyMatch(r -> r.hasDepth() && r.s0() < 0));
            assertTrue(w.solids().stream().anyMatch(r -> r.hasDepth() && r.s0() > 0));
            double a = w.solids().get(0).u1(), b = w.solids().get(w.solids().size() - 2).u1();
            assertNotEquals(a, b, 1e-6);
        }
    }

    private static double gapCentre(List<Rect> solids) { return (solids.get(0).u1() + solids.get(1).u0()) / 2; }

    private static double gapWidth(List<Rect> solids) { return solids.get(1).u0() - solids.get(0).u1(); }
}
