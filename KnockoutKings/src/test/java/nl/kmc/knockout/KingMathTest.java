package nl.kmc.knockout;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class KingMathTest {

    @Test void theHigherThePercentageTheFurther() {
        double before = 0;
        for (int p = 0; p <= 200; p += 10) { double f = KingMath.far(p, 0.75, 0.8); assertTrue(f > before); before = f; }
        assertEquals(0.75, KingMath.far(-20, 0.75, 0.8), 1e-9);
    }

    @Test void aWallSendsYouBackTheWayYouCame() {
        assertArrayEquals(new double[]{-0.9, 0.45}, KingMath.bounce(1, 0.5, true, false, 0.9), 1e-9);
        assertArrayEquals(new double[]{0.9, -0.45}, KingMath.bounce(1, 0.5, false, true, 0.9), 1e-9);
        assertArrayEquals(new double[]{-1, -0.5}, KingMath.bounce(1, 0.5, true, true, 1), 1e-9);
        assertArrayEquals(new double[]{-1, 0.5}, KingMath.bounce(1, 0.5, false, false, 1), 1e-9);       // a corner
    }

    @Test void everyRoundSomethingElse() {
        List<String> pool = List.of("A", "B", "C", "D");
        for (int seed = 0; seed < 50; seed++) {
            var plan = KingMath.plan(pool, 9, new Random(seed));
            assertEquals(9, plan.size());
            assertEquals("A", plan.getFirst());
            assertEquals(4, new HashSet<>(plan.subList(0, 4)).size());
            for (int i = 1; i < 9; i++) assertNotEquals(plan.get(i - 1), plan.get(i));
        }
        assertEquals(List.of("A", "A"), KingMath.plan(List.of("A"), 2, new Random(1)));
    }

    @Test void unknownWeaponsAreLeftOut() {
        assertEquals(List.of(Weapon.PAN, Weapon.HAMMER), Weapon.plan(List.of("pan", "spoon", "HAMMER", "pan"), 2, new Random(1)));
        assertEquals(List.of(Weapon.STICK), Weapon.plan(List.of(), 1, new Random(1)));
        for (Weapon w : Weapon.values()) assertTrue(w.power > 0 && w.percent > 0 && w.wait >= 0);
    }
}
