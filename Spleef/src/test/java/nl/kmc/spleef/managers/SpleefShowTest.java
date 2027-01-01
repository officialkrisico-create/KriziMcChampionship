package nl.kmc.spleef.managers;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SpleefShowTest {

    private static boolean[][] floor(int w, int d, double holes) {
        Random r = new Random(5);
        boolean[][] f = new boolean[w][d];
        for (boolean[] row : f) for (int z = 0; z < d; z++) row[z] = r.nextDouble() > holes;
        return f;
    }

    @Test
    void aTurnedFloorFitsAgainExactly() {
        for (int[] size : new int[][]{{39, 39}, {20, 20}, {31, 18}}) {
            boolean[][] f = floor(size[0], size[1], 0.3);
            Turn t = new Turn(f);
            boolean[][] after = new boolean[size[0]][size[1]];
            int n = 0;
            for (int x = 0; x < size[0]; x++) for (int z = 0; z < size[1]; z++) if (f[x][z]) { int[] e = t.end(x, z); assertFalse(after[e[0]][e[1]]); after[e[0]][e[1]] = true; n++; }
            assertTrue(n > 0);
            for (int x = -3; x < size[0] + 3; x++) for (int z = -3; z < size[1] + 3; z++) {
                boolean in = x >= 0 && z >= 0 && x < size[0] && z < size[1];
                assertEquals(in && f[x][z], t.covers(x, z, 0), "start " + x + " " + z);
                assertEquals(in && after[x][z], t.covers(x, z, t.angle), "end " + x + " " + z);
            }
        }
    }

    @Test
    void whoStandsStillOnAFullFloorNeverStandsInAHole() {
        Turn t = new Turn(floor(39, 39, 0));
        for (double a = 0; a <= t.angle; a += 0.03) for (int x = 6; x < 33; x++) for (int z = 6; z < 33; z++) assertTrue(t.covers(x, z, a));
        assertTrue(t.margin() >= 8 && t.margin() <= 9);
        for (double a = 0; a <= t.angle; a += 0.03) for (int i = -t.margin() - 1; i <= 39 + t.margin(); i++) { assertFalse(t.covers(i, -t.margin() - 1, a)); assertFalse(t.covers(-t.margin() - 1, i, a)); }
    }

    @Test
    void itStartsAndStopsGently() {
        Turn t = new Turn(floor(39, 39, 0));
        double most = 0;
        for (int i = 1; i <= 120; i++) most = Math.max(most, t.at(i / 120.0) - t.at((i - 1) / 120.0));
        assertEquals(t.angle, t.at(1), 1e-9);
        assertTrue(most * 19 < 0.45, "the edge moves " + most * 19 + " per tick");
        assertTrue(t.at(1 / 120.0) < most / 10);
    }

    @Test
    void everyRoundHasItsOwnColourAndTheFirstComesBack() {
        Set<String> seen = new HashSet<>();
        String block = "LIGHT_BLUE_STAINED_GLASS", second = "PURPLE_CONCRETE";
        for (int round = 0; round < 5; round++) {
            block = PalaceColours.in(block, round);
            second = PalaceColours.in(second, round);
            assertTrue(seen.add(block));
            assertTrue(seen.add(second));
            assertNotNull(org.bukkit.Material.getMaterial(block));
            assertNotNull(org.bukkit.Material.getMaterial(second));
        }
        assertEquals("LIGHT_BLUE_STAINED_GLASS", PalaceColours.in(block, 0));
        assertEquals("PURPLE_CONCRETE", PalaceColours.in(second, 0));
        assertNull(PalaceColours.in("PACKED_ICE", 2));
        assertNull(PalaceColours.in("WHITE_CONCRETE", 2));
    }

    @Test
    void theDrillCutsALongTrenchWithoutGapsAndNotUnderTheDriller() {
        for (int deg = 0; deg < 360; deg += 5) {
            double a = Math.toRadians(deg), dx = Math.sin(a), dz = Math.cos(a), ox = 0.3 + dx * 2, oz = 0.6 + dz * 2;
            Set<Long> cells = new HashSet<>();
            for (int x = -25; x <= 25; x++) for (int z = -25; z <= 25; z++) if (SpleefShow.trench(x + 0.5 - ox, z + 0.5 - oz, dx, dz, 20)) {
                cells.add(x * 1000L + z);
                assertTrue(Math.hypot(x + 0.5 - 0.3, z + 0.5 - 0.6) > 1.0, "under the driller at " + deg);
            }
            assertTrue(cells.size() >= 20 && cells.size() <= 48, deg + ": " + cells.size());
            for (double far = 0.5; far < 20; far += 0.5) assertTrue(cells.contains((long) Math.floor(ox + dx * far) * 1000L + (long) Math.floor(oz + dz * far)), "gap at " + deg + " " + far);
        }
    }

    @Test
    void theFlameReachesTheFloorInFrontAndNeverYourOwnFeet() {
        assertTrue(SpleefShow.inFlame(0, 3, 0, 1));
        assertFalse(SpleefShow.inFlame(0, 0.8, 0, 1));
        assertFalse(SpleefShow.inFlame(0, -3, 0, 1));
        assertFalse(SpleefShow.inFlame(3, 3, 0, 1));
        assertFalse(SpleefShow.inFlame(0, 6, 0, 1));
    }

    @Test
    void skatesKeepGoingButNotForEverFaster() {
        double v = 0.28;
        int still = 0;
        for (; v > 0.05 && still < 400; still++) v = v * 0.546 + SpleefShow.glide(v, 0.6);                    // lets go of the keys
        assertTrue(still > 15 && still < 60, "slides on for " + still + " ticks");
        v = 0;
        for (int i = 0; i < 200; i++) { v = v * 0.546 + 0.13 + SpleefShow.glide(v, 0.6); assertTrue(v < 0.56, "too fast " + v); }   // runs on
        assertTrue(v > 0.4);
    }
}
