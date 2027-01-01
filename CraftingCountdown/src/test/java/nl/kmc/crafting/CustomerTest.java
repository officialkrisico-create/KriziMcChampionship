package nl.kmc.crafting;

import nl.kmc.crafting.OrderLogic.Line;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class CustomerTest {

    @Test void aHarderOrderAndASmallerTeamGetMoreTime() {
        for (Customer c : Customer.values()) {
            assertTrue(c.patienceTicks(60, 25, 3, 1, 4) > c.patienceTicks(60, 25, 2, 1, 4));
            assertTrue(c.patienceTicks(60, 25, 2, 3, 4) > c.patienceTicks(60, 25, 2, 1, 4));
            assertTrue(c.patienceTicks(60, 25, 2, 1, 1) > c.patienceTicks(60, 25, 2, 1, 2));
            assertTrue(c.patienceTicks(60, 25, 2, 1, 2) > c.patienceTicks(60, 25, 2, 1, 4));
        }
        assertEquals(110 * 20, Customer.WITCH.patienceTicks(60, 25, 2, 1, 4));
        assertTrue(Customer.VILLAGER.patienceTicks(60, 25, 2, 1, 4) > Customer.PIGLIN.patienceTicks(60, 25, 2, 1, 4));
    }

    @Test void everyKindComesEquallyOftenAndTheFirstIsAVillager() {
        for (int seed = 0; seed < 30; seed++) {
            var q = Customer.queue(new Random(seed), 31);
            assertEquals(31, q.size());
            assertEquals(Customer.VILLAGER, q.getFirst());
            for (Customer c : Customer.values()) assertEquals(10, q.subList(1, 31).stream().filter(x -> x == c).count());
            for (int i = 1; i < 31; i++) assertNotEquals(q.get(i - 1), q.get(i), "seed " + seed + " at " + i);
            assertEquals(q, Customer.queue(new Random(seed), 31));
        }
    }

    @Test void onlyTheWitchWantsHerOrderInOrder() {
        List<Line> lines = List.of(new Line("TORCH", 4), new Line("BREAD", 2));
        assertFalse(Customer.WITCH.takes(1, new int[]{3, 0}, lines));
        assertTrue(Customer.WITCH.takes(0, new int[]{3, 0}, lines));
        assertTrue(Customer.WITCH.takes(1, new int[]{4, 0}, lines));
        assertTrue(Customer.VILLAGER.takes(1, new int[]{0, 0}, lines));
    }

    @Test void theMoodGetsWorseAndTheMachineRattlesHarder() {
        int last = 0;
        double push = 0;
        for (double left = 1; left >= 0; left -= 0.01) {
            int m = Customer.mood(left).ordinal();
            assertTrue(m >= last); last = m;
            assertTrue(Customer.pressure(left) >= push); push = Customer.pressure(left);
            assertEquals(10, Customer.bar(left).chars().filter(c -> c == '■').count());
        }
        assertEquals(0, Customer.pressure(0.5));
        assertEquals(1, Customer.pressure(0));
        assertFalse(Customer.bar(0.01).startsWith("§c§8"), "somebody who still waits shows at least one block");
    }

    @Test void everyPartOfTheWorkshopStandsOnItsOwnPlot() {
        for (int n = 0; n < Blueprint.PARTS; n++) {
            var part = Blueprint.part(n);
            assertFalse(part.isEmpty());
            for (var b : part) {
                String at = "part " + n + " " + b;
                assertTrue(b.w() > 0 && b.h() > 0 && b.l() > 0, at);
                if (b.move() == Blueprint.Move.CRANE || b.move() == Blueprint.Move.GLOBE) continue;    // these are drawn round their own point
                assertTrue(Math.abs(b.x()) <= Blueprint.HALF + 0.5 && b.z() > 1.9 && b.z() < Blueprint.BACK, at);
                if (b.move() != Blueprint.Move.LEVEL) assertTrue(b.y() - b.h() / 2 > -0.01, at);
            }
        }
        assertTrue(Math.hypot(4 + 0.4, 0.4) + Math.abs(Blueprint.CRANE[0]) < 11);
    }

    @Test void thePlotTurnsItsBackToTheMiddle() {
        assertEquals(0, Plot.quarter(1, 5)); assertEquals(1, Plot.quarter(5, 1));
        assertEquals(2, Plot.quarter(1, -5)); assertEquals(3, Plot.quarter(-5, 1));
    }

    @Test void theMachineKnowsWhatToDoWithEverything() {
        assertEquals(Blueprint.Work.MELT, Blueprint.work("IRON_PICKAXE"));
        assertEquals(Blueprint.Work.PACK, Blueprint.work("WHITE_BED"));
        assertEquals(Blueprint.Work.PRESS, Blueprint.work("CHEST"));
    }
}
