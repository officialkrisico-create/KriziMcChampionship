package nl.kmc.hitw.wall;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** Tall walls: stencils, half walls, windows, growing gaps, mist / flicker, curtains and combinations of two kinds of wall. */
class WallShapes2Test {

    private static final double H = 13;
    private WallTypes types;

    private static WallBuildContext ctx(long seed, double anchor) {
        return new WallBuildContext(22, anchor, 8, 17, 1.0, new Random(seed), 40, 18, List.of(), Map.of());
    }

    private static WallTypeDef def(String id, String shape, double gap, Map<String, Object> o) {
        return new WallTypeDef(id, shape, id, "GRAY_CONCRETE", 1, gap, H, 0, 5.0, 1.0, 1.0, o);
    }

    @BeforeEach
    void setUp() {
        types = new WallTypes();
        for (String s : List.of("heart", "star", "diamond", "arrow", "cross", "castle", "keyhole", "pyramid"))
            types.register(def("ST_" + s, "STENCIL", 3.0, Map.of("stencil", s)));
        types.register(def("HALF", "HALF", 3.0, Map.of("open", "NONE")));
        types.register(def("HALF_CROUCH", "HALF", 3.0, Map.of("open", "CROUCH")));
        types.register(def("HALF_JUMP", "HALF", 3.0, Map.of("open", "JUMP")));
        types.register(def("WINDOW", "WINDOW", 3.0, Map.of("sill", 0.7, "lintel", 3.2)));
        types.register(def("GROWING", "GROWING", 3.6, Map.of("start-scale", 0.0)));
        types.register(def("MIST", "HIDDEN", 3.2, Map.of("visible-within", 7.0)));
        types.register(def("FLICKER", "HIDDEN", 3.0, Map.of("flicker-seconds", 1.0, "visible-within", 99.0)));
        types.register(def("NORMAL", "HOLES", 3.0, Map.of()));
        types.register(def("NARROW", "HOLES", 1.8, Map.of()));
        types.register(def("ARCH", "HOLES", 3.8, Map.of("arch", true)));
        types.register(new WallTypeDef("LOW", "BAR", "LOW", "GRAY_CONCRETE", 0, 0, 0, 0.0, 0.7, 0.5, 1.0));
        types.register(new WallTypeDef("HIGH", "BAR", "HIGH", "GRAY_CONCRETE", 0, 0, 0, 1.6, 12.0, 0.7, 1.0));
        types.register(def("SLIDER", "SLIDER", 3.0, Map.of("shift", 7.0)));
        types.register(def("SERIES", "COMBO", 0, Map.of("parts", List.of("LOW", "HIGH"), "mode", "SERIES", "space", 2.0)));
        types.register(def("SPLIT", "COMBO", 0, Map.of("parts", List.of("NARROW", "ARCH"), "mode", "SPLIT")));
        types.register(def("SPLIT_MOVING", "COMBO", 0, Map.of("parts", List.of("SLIDER", "ARCH"), "mode", "SPLIT")));
        types.register(def("POOL", "COMBO", 0, Map.of("mode", "AUTO", "pool", List.of("NORMAL", "NARROW", "ARCH", "LOW", "HIGH", "WINDOW", "ST_heart"))));
    }

    /** Can a player of the given height, with feet at {@code py}, walk through the wall at sideways position {@code u} (all the way through its depth)? */
    private boolean passes(WallShape w, double u, double py, double height) {
        for (double d = -w.thickness() / 2 + 0.05; d < w.thickness() / 2; d += 0.2)
            if (WallCollision.hits(w, 0, 0, 0, 10, 0, 10 + d, py, u, height, 0.3)) return false;
        return true;
    }

    @Test
    void everyStencilCanBeWalkedThroughOnTheDoorAndHasAShapeCutOutHigherUp() {
        for (String s : List.of("heart", "star", "diamond", "arrow", "cross", "castle", "keyhole", "pyramid")) {
            for (int seed = 0; seed < 60; seed++) {
                WallShape w = types.build("ST_" + s, ctx(seed, seed % 7 - 3));
                assertTrue(w.hasGap(), s);
                assertTrue(passes(w, w.gapCenter(), 0, 1.8), s + " door, seed " + seed);
                assertTrue(w.solids().stream().mapToDouble(Rect::y1).max().orElse(0) >= 12.9, s + " is a tall wall");
                assertTrue(w.solids().stream().anyMatch(r -> r.y0() > 3), s + " has solid pieces above the door");
            }
        }
    }

    @Test
    void theHeartIsHollowInTheMiddleAndSolidAtTheTopCenter() {
        WallShape w = types.build("ST_heart", ctx(1, 0));
        double c = w.gapCenter();
        assertTrue(passes(w, c, 9.1, 0.5), "the body of the heart is open");
        assertTrue(WallCollision.hits(w, 0, 0, 0, 10, 0, 10, 12.3, c, 0.5, 0.1), "the top row is solid");
        assertTrue(WallCollision.hits(w, 0, 0, 0, 10, 0, 10, 5, c + 3.0, 0.5, 0.1), "next to the stem is solid");
    }

    @Test
    void halfWallsLeaveTheAnchorSideOpen() {
        for (int seed = 0; seed < 100; seed++) {
            double anchor = (seed % 9) - 4;
            WallShape plain = types.build("HALF", ctx(seed, anchor));
            assertTrue(passes(plain, plain.gapCenter(), 0, 1.8), "plain half wall, seed " + seed);
            WallShape duck = types.build("HALF_CROUCH", ctx(seed, anchor));
            assertTrue(passes(duck, duck.gapCenter(), 0, 1.5), "ducking under the bar, seed " + seed);
            assertFalse(passes(duck, duck.gapCenter(), 0, 1.8), "standing hits the bar");
            WallShape jump = types.build("HALF_JUMP", ctx(seed, anchor));
            assertTrue(passes(jump, jump.gapCenter(), 0.8, 1.8), "jumping over the bar, seed " + seed);
            assertFalse(passes(jump, jump.gapCenter(), 0, 1.8), "walking into the low bar hits");
            double covered = plain.solids().stream().mapToDouble(r -> r.u1() - r.u0()).sum();
            assertTrue(covered > 4 && covered < 2 * 22 - 4, "a real half wall, covered " + covered);
        }
    }

    @Test
    void aWindowNeedsAJump() {
        for (int seed = 0; seed < 50; seed++) {
            WallShape w = types.build("WINDOW", ctx(seed, 0));
            assertFalse(passes(w, w.gapCenter(), 0, 1.8), "the sill blocks a walking player");
            assertTrue(passes(w, w.gapCenter(), 0.8, 1.8), "jump through, seed " + seed);
            assertTrue(WallCollision.hits(w, 0, 0, 0, 10, 0, 10, 3.5, w.gapCenter(), 1.0, 0.3), "the lintel is solid above the window");
        }
    }

    @Test
    void aGrowingGapIsClosedFirstAndOpenWhenTheWallArrives() {
        WallShape w = types.build("GROWING", ctx(3, 0));
        assertNotNull(w.motion());
        double c = w.gapCenter();
        assertTrue(WallCollision.hits(w, 0, 0, 0, 40, 0, 40, 0, c, 1.8, 0.3), "closed far away");
        assertFalse(WallCollision.hits(w, 0, 0, 0, 18, 0, 18, 0, c, 1.8, 0.3), "open at the platform");
    }

    @Test
    void mistIsOnlyDrawnCloseByAndFlickerBlinksButBothStaySolid() {
        WallShape mist = types.build("MIST", ctx(5, 0));
        assertFalse(mist.visibleAt(40, 0));
        assertFalse(mist.visibleAt(30, 0));
        assertTrue(mist.visibleAt(20, 0));
        assertTrue(WallCollision.hits(mist, 0, 0, 0, 40, 0, 40, 0, mist.gapCenter() + 5, 1.8, 0.3), "solid even when you cannot see it");
        WallShape flicker = types.build("FLICKER", ctx(5, 0));
        for (int tick = 0; tick < 200; tick++)
            assertEquals(tick / 20 % 2 == 0, flicker.visibleAt(40 - tick * 0.2, tick / 20.0), "a second on, a second off: tick " + tick);
        types.register(def("OLD_FLICKER", "HIDDEN", 3.0, Map.of("flicker-period", 1.1, "flicker-on", 0.55, "visible-within", 99.0)));
        assertFalse(types.build("OLD_FLICKER", ctx(5, 0)).visibleAt(20, 1.5), "an older config blinks per second too");
    }

    @Test
    void aSeriesComboPutsBothWallsBehindEachOther() {
        WallShape w = types.build("SERIES", ctx(1, 0));
        assertEquals(0.5 + 0.7 + 2.0, w.thickness(), 1e-9);
        List<Rect> deep = w.solids().stream().filter(Rect::hasDepth).toList();
        assertEquals(2, deep.size());
        Rect front = deep.get(0), back = deep.get(1);
        assertTrue(front.s1() < back.s0(), "a space between them");
        assertEquals(0.7, front.y1(), 1e-9, "the first part (low wall) is in front");
        assertEquals(1.6, back.y0(), 1e-9);
    }

    @Test
    void aSplitComboHasTwoKindsOfWallAndKeepsAPassableGap() {
        for (int seed = 0; seed < 100; seed++) {
            WallShape w = types.build("SPLIT", ctx(seed, (seed % 7) - 3));
            assertTrue(w.hasGap(), "seed " + seed);
            assertTrue(passes(w, w.gapCenter(), 0, 1.8), "the gap of a split wall is open, seed " + seed);
            assertTrue(w.solids().stream().anyMatch(r -> r.u1() <= 0.01) && w.solids().stream().anyMatch(r -> r.u0() >= -0.01), "both halves");
        }
    }

    @Test
    void aComboWithAMovingPartMoves() {
        WallShape w = types.build("SPLIT_MOVING", ctx(2, 0));
        assertNotNull(w.motion());
        assertNotEquals(w.solidsAt(40).size(), 0);
    }

    @Test
    void aRandomComboAlwaysBuildsFromThePool() {
        for (int seed = 0; seed < 200; seed++) {
            WallShape w = types.build("POOL", ctx(seed, (seed % 9) - 4));
            assertFalse(w.solidsAt(40).isEmpty(), "seed " + seed);
            assertEquals("POOL", w.typeId());
        }
    }
}
