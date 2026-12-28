package nl.kmc.skywars.managers;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LootPlanTest {

    private static final List<LootPlan.Option> TABLE = List.of(new LootPlan.Option(0.5, 1, 1), new LootPlan.Option(0.7, 16, 32),
            new LootPlan.Option(1, 2, 5), new LootPlan.Option(0.2, 1, 3), new LootPlan.Option(0, 1, 1));

    @Test
    void theSameSeedGivesTheSameLootAndAnotherSeedDoesNot() {
        assertEquals(LootPlan.make(TABLE, 4, 3, 7, 42), LootPlan.make(TABLE, 4, 3, 7, 42));
        assertNotEquals(LootPlan.make(TABLE, 4, 3, 7, 42), LootPlan.make(TABLE, 4, 3, 7, 43));
    }

    @Test
    void amountsStayWithinTheTableAndChanceZeroNeverAppears() {
        for (long seed = 0; seed < 500; seed++) for (LootPlan.Drop d : LootPlan.make(TABLE, 3, 3, 7, seed)) {
            var o = TABLE.get(d.entry());
            assertTrue(d.amount() >= o.min() && d.amount() <= o.max());
            assertNotEquals(4, d.entry());
        }
    }

    @Test
    void anEmptyTableGivesNothing() { assertTrue(LootPlan.make(List.of(), 3, 3, 7, 1).isEmpty()); }
}
