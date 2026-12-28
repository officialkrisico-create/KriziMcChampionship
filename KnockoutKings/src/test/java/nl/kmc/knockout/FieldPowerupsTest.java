package nl.kmc.knockout;

import nl.kmc.knockout.FieldPowerups.Kind;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class FieldPowerupsTest {

    @Test
    void kindsParseByIdIgnoringCase() {
        assertEquals(Kind.HEAVY, Kind.parse(" Heavy "));
        assertNull(Kind.parse("laser"));
        assertNull(Kind.parse(null));
    }

    @Test
    void aRandomKindComesFromTheValidIds() {
        Random r = new Random(2);
        Set<Kind> seen = new HashSet<>();
        for (int i = 0; i < 100; i++) seen.add(FieldPowerups.pickKind(List.of("speed", "punch", "nonsense"), r));
        assertEquals(Set.of(Kind.SPEED, Kind.PUNCH), seen);
        assertNull(FieldPowerups.pickKind(List.of("nonsense"), r));
    }

    @Test
    void aSpotStaysInsideTheMargin() {
        Random r = new Random(5);
        for (int i = 0; i < 500; i++) {
            double[] s = FieldPowerups.spot(0, 20, 10, 30, 3, r);
            assertTrue(s[0] >= 3 && s[0] <= 17, "x " + s[0]);
            assertTrue(s[1] >= 13 && s[1] <= 27, "z " + s[1]);
        }
    }

    @Test
    void aTinyPlatformGivesTheMiddle() {
        double[] s = FieldPowerups.spot(0, 4, 0, 4, 3, new Random(1));
        assertEquals(2, s[0], 1e-9);
        assertEquals(2, s[1], 1e-9);
    }

    @Test
    void reachIsAFlatCircleAndABodyHigh() {
        assertTrue(FieldPowerups.inReach(10.5, 64, 10.5, 10, 64, 10, 1.2));
        assertFalse(FieldPowerups.inReach(12, 64, 10, 10, 64, 10, 1.2));
        assertFalse(FieldPowerups.inReach(10, 70, 10, 10, 64, 10, 1.2));
        assertFalse(FieldPowerups.inReach(10, 60, 10, 10, 64, 10, 1.2));
    }

    @Test
    void punchAndHeavyBothCount() {
        assertEquals(1.0, FieldPowerups.knockbackFactor(false, false, 1.5, 0.5), 1e-9);
        assertEquals(1.5, FieldPowerups.knockbackFactor(true, false, 1.5, 0.5), 1e-9);
        assertEquals(0.5, FieldPowerups.knockbackFactor(false, true, 1.5, 0.5), 1e-9);
        assertEquals(0.75, FieldPowerups.knockbackFactor(true, true, 1.5, 0.5), 1e-9);
    }
}
