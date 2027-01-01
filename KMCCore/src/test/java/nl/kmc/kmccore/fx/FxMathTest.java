package nl.kmc.kmccore.fx;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class FxMathTest {

    @Test void aCrackIsOneLinePerArmFromTheMiddleToTheEdge() {
        for (int seed = 0; seed < 50; seed++) {
            var all = FxMath.crack(new Random(seed), 7, 4);
            int pieces = all.size() / 7;
            assertEquals(0, all.size() % 7);
            for (int arm = 0; arm < 7; arm++) for (int i = 0; i < pieces; i++) {
                var s = all.get(arm * pieces + i);
                if (i == 0) assertEquals(0, Math.hypot(s.x1(), s.z1()), 1e-9);
                else {
                    var before = all.get(arm * pieces + i - 1);
                    assertEquals(before.x2(), s.x1(), 1e-9);
                    assertTrue(s.width() <= before.width() && s.delay() > before.delay());
                }
                if (i == pieces - 1) assertEquals(4, Math.hypot(s.x2(), s.z2()), 1e-9);
                assertTrue(s.length() > 0 && s.delay() < 1);
            }
        }
    }

    @Test void aThrownPieceComesBackToTheGround() {
        for (double up : new double[]{0.2, 0.5, 1}) {
            double air = FxMath.airTime(up);
            assertEquals(0, FxMath.thrown(up, air), 1e-9);
            assertEquals(0, FxMath.thrown(up, air + 30), 1e-9);
            assertTrue(FxMath.thrown(up, air / 2) > FxMath.thrown(up, air / 4));
        }
    }

    @Test void anArcStartsAndEndsWhereItShould() {
        double[] a = {1, 2, 3}, b = {5, 0, -3};
        assertArrayEquals(a, FxMath.arc(a, b, 3, -1), 1e-9);
        assertArrayEquals(b, FxMath.arc(a, b, 3, 2), 1e-9);
        assertEquals(1 + 3, FxMath.arc(a, b, 3, 0.5)[1], 1e-9);
    }

    @Test void theCurvesStayBetweenZeroAndOne() {
        for (double t = -0.5; t < 1.5; t += 0.05) {
            for (double v : new double[]{FxMath.drop(t), FxMath.easeOut(t), FxMath.swell(t, 0.25)}) assertTrue(v >= 0 && v <= 1, "at " + t + ": " + v);
        }
        assertEquals(1, FxMath.drop(0)); assertEquals(0, FxMath.drop(1));
        assertEquals(1, FxMath.swell(0.5, 0.25));
        assertTrue(FxMath.ringPieces(0.5) >= 8 && FxMath.ringPieces(100) <= 28);
    }

    @Test void slabsCoverEveryCellOnceAndHoldOneKind() {
        Random r = new Random(4);
        for (int run = 0; run < 40; run++) {
            int[][] g = new int[1 + r.nextInt(20)][1 + r.nextInt(20)];
            for (int[] row : g) for (int z = 0; z < row.length; z++) row[z] = r.nextInt(4) - 1;
            int[][] hits = new int[g.length][g[0].length];
            for (var s : FxMath.merge(g)) for (int a = 0; a < s.w(); a++) for (int b = 0; b < s.d(); b++) {
                assertEquals(s.what(), g[s.x() + a][s.z() + b]);
                hits[s.x() + a][s.z() + b]++;
            }
            for (int x = 0; x < g.length; x++) for (int z = 0; z < g[0].length; z++) assertEquals(g[x][z] < 0 ? 0 : 1, hits[x][z]);
        }
        assertEquals(1, FxMath.merge(new int[39][39]).size());
    }

    @Test void aThrownPlayerLandsWhereHeWasSent() {
        for (double[] to : new double[][]{{20, -3, 8}, {-30, 5, 2}, {0, 0, 0}}) {
            double[] v = FxMath.throwTo(to[0], to[1], to[2], 34), at = new double[3];
            for (int i = 0; i < 34; i++) {
                for (int k = 0; k < 3; k++) at[k] += v[k];
                v[0] *= 0.91; v[2] *= 0.91; v[1] = (v[1] - 0.08) * 0.98;
            }
            assertArrayEquals(to, at, 1e-6);
        }
    }

    @Test void thePushThatKeepsYouGoingMakesUpForTheFriction() {
        for (boolean ground : new boolean[]{true, false}) {
            double v = 0;
            for (int i = 0; i < 200; i++) v = (v + FxMath.keep(0.2, ground)) * (ground ? 0.546 : 0.91);
            assertEquals(0.2, v + FxMath.keep(0.2, ground), 1e-6);
        }
    }
}
