package nl.kmc.kmccore.scoring;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class PointRulesTest {

    @Test
    void everyFactorIsAppliedInOrder() {
        var s = PointRules.award(100, 1.5, 1.0 / 3, 2.0, 1.25);
        assertEquals(100, s.scaled(), "150 -> a third is 50 -> doubled");
        assertEquals(125, s.credited());
        assertEquals(25, s.comeback());
    }

    @Test
    void aSmallAwardNeverDisappearsAndNothingStaysNothing() {
        assertEquals(1, PointRules.award(1, 1, 1.0 / 3, 0.1, 1).credited());
        assertEquals(0, PointRules.award(0, 3, 1, 1, 2).credited());
        assertEquals(0, PointRules.award(-50, 3, 1, 1, 2).credited());
        assertEquals(40, PointRules.award(40, 1, 1, 0, 1).credited(), "a factor of 0 means not set");
    }

    @Test
    void onlyTheLastTeamGetsTheComebackAndOnlyWithARealGap() {
        var order = List.of("a", "b", "c");
        assertEquals(1.25, PointRules.comeback("c", order, 500, 300, 100, 1.25));
        assertEquals(1.0, PointRules.comeback("b", order, 500, 300, 100, 1.25));
        assertEquals(1.0, PointRules.comeback("c", order, 350, 300, 100, 1.25));
        assertEquals(1.0, PointRules.comeback("a", List.of("a"), 0, 0, 0, 1.25), "one team is not last");
        assertEquals(1.0, PointRules.comeback(null, order, 500, 0, 0, 1.25));
    }

    @Test
    void takingAwayStopsAtZero() {
        assertEquals(30, PointRules.removable(100, 30));
        assertEquals(10, PointRules.removable(10, 30));
        assertEquals(0, PointRules.removable(0, 30));
        assertEquals(0, PointRules.removable(50, -5));
    }

    @Test
    void theSameAwardCountsOncePerWindow() {
        AtomicLong now = new AtomicLong(1000);
        AwardGuard g = new AwardGuard(now::get);
        UUID p = UUID.randomUUID();
        assertTrue(g.first(PointRules.placementKey("quake_craft", 1, p), 15_000));
        assertFalse(g.first(PointRules.placementKey("quake_craft", 1, p), 15_000), "the same placement twice");
        assertTrue(g.seen(PointRules.placementKey("quake_craft", 1, p)));
        assertTrue(g.first(PointRules.placementKey("quake_craft", 2, p), 15_000), "the next round of the series pays again");
        assertTrue(g.first(PointRules.placementKey("spleef", 1, p), 15_000), "another game too");
        now.addAndGet(15_000);
        assertTrue(g.first(PointRules.placementKey("quake_craft", 1, p), 15_000), "a rerun later on");
        g.clear();
        assertTrue(g.first(PointRules.placementKey("quake_craft", 1, p), 15_000));
    }

    @Test
    void theGuardForgetsOldKeys() {
        AtomicLong now = new AtomicLong();
        AwardGuard g = new AwardGuard(now::get);
        for (int i = 0; i < 5000; i++) { now.addAndGet(10); assertTrue(g.first("k" + i, 100)); }
        assertFalse(g.first("k4999", 100));
    }
}
