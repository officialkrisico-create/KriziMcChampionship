package nl.kmc.spleef.managers;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FloorBombTest {

    @Test
    void radiusOneIsThreeByThree() {
        var c = FloorBomb.cells(10, -4, 1);
        assertEquals(9, c.size());
        assertTrue(c.stream().anyMatch(a -> a[0] == 9 && a[1] == -5));
        assertTrue(c.stream().anyMatch(a -> a[0] == 11 && a[1] == -3));
        assertTrue(c.stream().anyMatch(a -> a[0] == 10 && a[1] == -4));
    }

    @Test
    void radiusZeroIsOneBlockAndHugeRadiiAreCapped() {
        assertEquals(1, FloorBomb.cells(0, 0, 0).size());
        assertEquals(1, FloorBomb.cells(0, 0, -3).size());
        assertEquals(121, FloorBomb.cells(0, 0, 99).size());
    }

    @Test
    void blocksNextToThePlayerAreSpared() {
        assertTrue(FloorBomb.spares(10, 10, 10.5, 10.5, 1.2));     // right under the player
        assertTrue(FloorBomb.spares(11, 10, 10.5, 10.5, 1.2));     // the next block
        assertFalse(FloorBomb.spares(13, 10, 10.5, 10.5, 1.2));    // further away
        assertFalse(FloorBomb.spares(10, 10, 10.5, 10.5, 0.0));    // safe distance 0 spares nothing
    }
}
