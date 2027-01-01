package nl.kmc.tnttag.managers;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MushroomTest {

    @Test
    void theCloudGrowsToACapOnAStemAndIsGoneAtTheEnd() {
        double capWide = 0, stemWide = 0, low = 99;
        for (int i = 0; i < Mushroom.PARTS; i++) {
            double[] p = Mushroom.part(i, 0.7), end = Mushroom.part(i, 1);
            double out = Math.hypot(p[0], p[2]);
            if (i < Mushroom.STEM) stemWide = Math.max(stemWide, out); else { capWide = Math.max(capWide, out); low = Math.min(low, p[1]); }
            assertTrue(p[1] > 0 && p[3] > 0.5);
            assertTrue(end[3] < 0.1);
        }
        assertTrue(capWide > stemWide * 2, capWide + " " + stemWide);
        assertTrue(low > 8);
    }

    @Test
    void noBlockJumps() {
        for (int i = 0; i < Mushroom.PARTS; i++) for (int a = 2; a < 76; a += 2) {
            double[] p = Mushroom.part(i, a / 76.0), q = Mushroom.part(i, (a + 2) / 76.0);
            assertTrue(Math.sqrt(Math.pow(p[0] - q[0], 2) + Math.pow(p[1] - q[1], 2) + Math.pow(p[2] - q[2], 2)) < 1.8, i + " at " + a);
        }
    }

    @Test
    void everyBlockBecomesSmoke() { for (int i = 0; i < Mushroom.PARTS; i++) { double c = Mushroom.cools(i); assertTrue(c > 0.1 && c < 0.45); } }
}
