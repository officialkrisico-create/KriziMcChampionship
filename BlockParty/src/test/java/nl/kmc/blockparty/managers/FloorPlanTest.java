package nl.kmc.blockparty.managers;

import nl.kmc.blockparty.models.Colors;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class FloorPlanTest {

    @Test void everyColourIsOnTheFloor() {
        for (int seed = 0; seed < 20; seed++) {
            var seen = new HashSet<Material>();
            for (Material[] row : FloorGenerator.layout(Colors.ALL, 6, 39, 39, new Random(seed))) for (Material m : row) seen.add(m);
            assertTrue(seen.size() >= 15, "only " + seen.size());          // two seeds can fall on the same spot
        }
    }

    @Test void aWholeFloorFitsInTheShow() {
        for (int seed = 0; seed < 30; seed++) {
            int n = FloorGenerator.slabs(FloorGenerator.layout(Colors.ALL, 30, 39, 39, new Random(seed)), m -> true).size();
            assertTrue(n <= 480, n + " pieces");
        }
    }

    @Test void fourQuarterTurnsAreNone() {
        Material[][] a = FloorGenerator.layout(Colors.ALL, 12, 39, 39, new Random(2)), b = a;
        for (int i = 0; i < 4; i++) { b = FloorGenerator.quarter(b); if (i == 0) assertEquals(a[3][5], b[5][35]); }
        assertArrayEquals(a, b);
    }
}
