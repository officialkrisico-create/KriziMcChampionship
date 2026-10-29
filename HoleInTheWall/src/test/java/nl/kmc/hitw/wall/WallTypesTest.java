package nl.kmc.hitw.wall;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class WallTypesTest {

    private WallTypes types;

    @BeforeEach
    void setUp() {
        types = new WallTypes();
        types.register(new WallTypeDef("NORMAL", "HOLES", "NORMAL", "ORANGE_CONCRETE", 1, 3.0, 5.0, 0, 0, 1.0, 1.0));
        types.register(new WallTypeDef("DOUBLE_HOLE", "HOLES", "DOUBLE", "PURPLE_CONCRETE", 2, 2.4, 5.0, 0, 0, 1.0, 1.0));
        types.register(new WallTypeDef("SPLIT", "HOLES", "SPLIT", "PINK_CONCRETE", 4, 1.6, 5.0, 0, 0, 1.0, 1.0));
        types.register(new WallTypeDef("LOW", "BAR", "LOW", "YELLOW_CONCRETE", 0, 0, 0, 0.0, 0.7, 0.5, 1.0));
    }

    private static double solidWidth(WallShape s) {
        return s.solids().stream().mapToDouble(Rect::width).sum();
    }

    @Test
    void holesWallIsTheFullWidthMinusItsGaps() {
        for (int seed = 0; seed < 200; seed++) {
            WallShape wall = types.build("NORMAL", new WallBuildContext(20, 0, 8, 17, 1.0, new Random(seed)));
            assertEquals(40 - 3.0, solidWidth(wall), 1e-9, "seed " + seed);
        }
    }

    @Test
    void doubleAndSplitWallsHaveTheRequestedNumberOfGaps() {
        for (int seed = 0; seed < 100; seed++) {
            WallShape dbl = types.build("DOUBLE_HOLE", new WallBuildContext(20, 0, 8, 17, 1.0, new Random(seed)));
            assertEquals(40 - 2 * 2.4, solidWidth(dbl), 1e-9, "double, seed " + seed);

            WallShape split = types.build("SPLIT", new WallBuildContext(20, 0, 8, 17, 1.0, new Random(seed)));
            double gaps = (40 - solidWidth(split)) / 1.6;
            assertTrue(gaps >= 1 - 1e-9 && gaps <= 4 + 1e-9, "split gap count " + gaps + ", seed " + seed);
        }
    }

    @Test
    void solidsNeverOverlapEachOther() {
        for (int seed = 0; seed < 100; seed++) {
            WallShape wall = types.build("SPLIT", new WallBuildContext(20, 0, 8, 17, 1.0, new Random(seed)));
            List<Rect> r = wall.solids();
            for (int i = 1; i < r.size(); i++) assertTrue(r.get(i).u0() >= r.get(i - 1).u1() - 1e-9, "seed " + seed);
        }
    }

    @Test
    void theMainGapIsAlwaysWithinReachOfTheAnchor() {
        for (int seed = 0; seed < 500; seed++) {
            double anchor = -10 + (seed % 21);
            double reach = 4;
            WallShape wall = types.build("NORMAL", new WallBuildContext(20, anchor, reach, 17, 1.0, new Random(seed)));
            assertTrue(wall.hasGap());
            double c = wall.gapCenter();
            assertTrue(Math.abs(c - anchor) <= reach + 1e-9 || Math.abs(c) >= 17 - 1.5 - 1e-6,
                    "gap " + c + " too far from anchor " + anchor + " (seed " + seed + ")");
        }
    }

    @Test
    void gapsStayInsideThePlatformsUsableWidth() {
        for (int seed = 0; seed < 300; seed++) {
            WallShape wall = types.build("DOUBLE_HOLE", new WallBuildContext(20, 15, 30, 17, 1.0, new Random(seed)));
            // the rectangle boundaries bound every gap; the first solid must reach the wall edge unless a gap sits there
            double leftmostSolidStart = wall.solids().get(0).u0();
            assertTrue(leftmostSolidStart <= -17 + 2.4 || leftmostSolidStart == -20, "seed " + seed);
        }
    }

    @Test
    void shrinkingTheGapScaleNeverMakesAHoleSmallerThanTheMinimum() {
        WallShape tiny = types.build("SPLIT", new WallBuildContext(20, 0, 8, 17, 0.1, new Random(3)));
        double gaps = 40 - solidWidth(tiny);
        assertTrue(gaps >= WallTypes.MIN_GAP - 1e-9, "total open width " + gaps);
    }

    @Test
    void barWallsHaveNoGapAndCoverTheWholeWidth() {
        WallShape low = types.build("LOW", new WallBuildContext(20, 0, 0, 17, 1.0, new Random(1)));
        assertFalse(low.hasGap());
        assertEquals(1, low.solids().size());
        assertEquals(40, low.solids().get(0).width(), 1e-9);
        assertEquals(0.7, low.maxHeight(), 1e-9);
    }

    @Test
    void unknownTypesAndShapesFailLoudly() {
        assertThrows(IllegalArgumentException.class,
                () -> types.build("NOPE", new WallBuildContext(20, 0, 0, 17, 1.0, new Random(1))));
        types.register(new WallTypeDef("WEIRD", "SPIRAL", "WEIRD", "STONE", 0, 0, 0, 0, 0, 1, 1));
        assertThrows(IllegalArgumentException.class,
                () -> types.build("WEIRD", new WallBuildContext(20, 0, 0, 17, 1.0, new Random(1))));
    }

    @Test
    void newShapesCanBeRegisteredWithoutTouchingTheCore() {
        types.registerShape("FLOATING", (def, ctx) -> new WallShape(def.id(), def.displayName(), def.material(),
                List.of(new Rect(-ctx.halfWidth(), ctx.halfWidth(), 2, 3)), ctx.halfWidth(), 1, 1, Double.NaN));
        types.register(new WallTypeDef("CEILING", "FLOATING", "CEILING", "STONE", 0, 0, 0, 0, 0, 1, 1));
        assertEquals(1, types.build("CEILING", new WallBuildContext(20, 0, 0, 17, 1.0, new Random(1))).solids().size());
    }

    @Test
    void typeLookupIsCaseInsensitive() {
        assertNotNull(types.get("normal"));
        assertNotNull(types.get("Double_Hole"));
        assertNull(types.get("missing"));
    }

    private WallTypeDef motif(String id, double slot, String... motifs) {
        return new WallTypeDef(id, "MOTIF", id, "STONE", 0, slot, 5.0, 0, 0, 1.0, 1.0,
                java.util.Map.of("motifs", List.of(motifs), "materials", List.of("STONE", "ANDESITE")));
    }

    @Test
    void aMotifWallKeepsItsMainSlotPassableAndNearTheAnchor() {
        types.register(motif("GAUNTLET", 1.7, "L.H.L", "H.L.H", "L.#.H"));
        types.register(motif("SLALOM", 1.7, ".#.#.", "#.#.#.#"));
        for (String id : List.of("GAUNTLET", "SLALOM")) {
            for (int seed = 0; seed < 300; seed++) {
                double anchor = -10 + (seed % 21);
                WallShape wall = types.build(id, new WallBuildContext(20, anchor, 5, 17, 1.0, new Random(seed)));
                assertTrue(wall.hasGap());
                double c = wall.gapCenter();
                // nothing solid at head height (1.0 .. 1.5) around the centre of the main slot: a standing player fits through
                for (Rect r : wall.solids())
                    assertFalse(r.u0() < c - 0.3 && r.u1() > c + 0.3 && r.y0() <= 1.0 && r.y1() >= 1.5 && r.y0() <= 0.7 + 1e-9 && r.y1() > 0.7,
                            id + " main slot blocked, seed " + seed);
                assertTrue(Math.abs(c - anchor) <= 5 + 8.5 || Math.abs(c) >= 17 - 5, id + " gap " + c + " far from anchor " + anchor);
                assertTrue(wall.material().equals("STONE") || wall.material().equals("ANDESITE"));
            }
        }
    }

    @Test
    void motifSolidsStayInsideTheWallAndDoNotOverlap() {
        types.register(motif("HURDLES", 1.8, "LL.LL", "L.L.L"));
        for (int seed = 0; seed < 200; seed++) {
            WallShape wall = types.build("HURDLES", new WallBuildContext(20, 0, 8, 17, 1.0, new Random(seed)));
            List<Rect> r = wall.solids();
            assertTrue(r.get(0).u0() >= -20 - 1e-9 && r.get(r.size() - 1).u1() <= 20 + 1e-9, "seed " + seed);
            for (int i = 1; i < r.size(); i++) assertTrue(r.get(i).u0() >= r.get(i - 1).u1() - 1e-9, "seed " + seed);
        }
    }

    @Test
    void anArchOnlyNarrowsTheHoleAboveHeadHeight() {
        types.register(new WallTypeDef("ARCH", "HOLES", "ARCH", "QUARTZ_BLOCK", 1, 3.8, 5.0, 0, 0, 1.0, 1.0, java.util.Map.of("arch", true)));
        WallShape wall = types.build("ARCH", new WallBuildContext(20, 0, 4, 17, 1.0, new Random(5)));
        for (Rect r : wall.solids()) if (r.y0() > 0) assertTrue(r.y0() >= 2.0, "arch corner starts at " + r.y0());
    }
}
