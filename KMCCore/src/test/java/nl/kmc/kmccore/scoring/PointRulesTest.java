package nl.kmc.kmccore.scoring;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class PointRulesTest {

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
        UUID killer = UUID.randomUUID(), victim = UUID.randomUUID();
        String kill = PointRules.killKey(killer, victim);
        assertTrue(g.first(kill, 1000));
        assertFalse(g.first(kill, 1000), "the same kill twice");
        assertTrue(g.seen(kill));
        assertTrue(g.first(PointRules.killKey(victim, killer), 1000), "the other way round is another kill");
        now.addAndGet(1000);
        assertTrue(g.first(kill, 1000), "later on it counts again");
        g.clear();
        assertTrue(g.first(kill, 1000));
    }

    @Test
    void theGuardForgetsOldKeys() {
        AtomicLong now = new AtomicLong();
        AwardGuard g = new AwardGuard(now::get);
        for (int i = 0; i < 5000; i++) { now.addAndGet(10); assertTrue(g.first("k" + i, 100)); }
        assertFalse(g.first("k4999", 100));
    }
}
