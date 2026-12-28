package nl.kmc.spleef.managers;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ShovelShapeTest {

    private static Set<String> cells(ShovelShape s, float yaw) {
        Set<String> out = new HashSet<>();
        for (int[] c : s.extra(5, 5, yaw)) out.add((c[0] - 5) + "," + (c[1] - 5));
        return out;
    }

    @Test
    void crossAndSquareTakeTheNeighbours() {
        assertEquals(Set.of("1,0", "-1,0", "0,1", "0,-1"), cells(ShovelShape.CROSS, 0));
        assertEquals(8, cells(ShovelShape.SQUARE, 0).size());
        assertFalse(cells(ShovelShape.SQUARE, 0).contains("0,0"));
    }

    @Test
    void theLineGoesAwayFromTheDigger() {
        assertEquals(Set.of("0,1", "0,2"), cells(ShovelShape.LINE, 10));
        assertEquals(Set.of("-1,0", "-2,0"), cells(ShovelShape.LINE, 90));
        assertEquals(Set.of("0,-1", "0,-2"), cells(ShovelShape.LINE, 180));
        assertEquals(Set.of("0,-1", "0,-2"), cells(ShovelShape.LINE, -178));
        assertEquals(Set.of("1,0", "2,0"), cells(ShovelShape.LINE, -90));
    }

    @Test
    void namesFromTheConfig() {
        assertEquals(ShovelShape.LINE, ShovelShape.parse("line"));
        for (String bad : List.of("", "x")) assertNull(ShovelShape.parse(bad));
    }
}
