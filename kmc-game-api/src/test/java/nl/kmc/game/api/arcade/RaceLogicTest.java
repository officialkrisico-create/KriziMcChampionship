package nl.kmc.game.api.arcade;

import nl.kmc.game.api.arcade.RaceLogic.Progress;
import nl.kmc.game.api.arcade.RaceLogic.Reach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RaceLogicTest {

    private static Progress p() { return new Progress(UUID.randomUUID()); }

    @Test
    void checkpointsCountInOrderAndOnlyOnce() {
        Progress r = p();
        assertEquals(Reach.OUT_OF_ORDER, r.reach(2, 10));     // cannot skip the first
        assertEquals(Reach.OK, r.reach(1, 20));
        assertEquals(Reach.ALREADY, r.reach(1, 30));          // no second reward
        assertEquals(Reach.OUT_OF_ORDER, r.reach(3, 40));
        assertEquals(Reach.OK, r.reach(2, 50));
        assertEquals(2, r.reached());
    }

    @Test
    void finishingNeedsEveryCheckpointAndHappensOnce() {
        Progress r = p();
        assertFalse(r.finish(100, 3));
        r.reach(1, 1); r.reach(2, 2);
        assertFalse(r.finish(100, 3));
        r.reach(3, 3);
        assertTrue(r.finish(120, 3));
        assertFalse(r.finish(130, 3));
        assertEquals(120, r.finishTick());
    }

    @Test
    void aFinishedRunnerCannotReachMore() {
        Progress r = p();
        r.reach(1, 1);
        r.finish(5, 1);
        assertEquals(Reach.ALREADY, r.reach(2, 6));
    }

    @Test
    void bonusesAndShortcutsPayOnce() {
        Progress r = p();
        assertTrue(r.takeBonus("a"));
        assertFalse(r.takeBonus("a"));
        assertTrue(r.takeShortcut("s"));
        assertFalse(r.takeShortcut("s"));
        assertEquals(1, r.bonusCount());
        assertEquals(1, r.shortcutCount());
    }

    @Test
    void penaltiesCountInTheFinalTimeAndNeverGoNegative() {
        Progress r = p();
        r.reach(1, 1);
        r.addPenalty(100);
        r.addPenalty(-50);
        r.finish(400, 1);
        assertEquals(500, r.finalTicks());
    }

    @Test
    void rankingPutsFinishersFirstByFinalTimeThenProgress() {
        Progress slow = p(), fast = p(), penalised = p(), far = p(), near = p();
        for (Progress x : List.of(slow, fast, penalised)) x.reach(1, 1);
        slow.finish(900, 1);
        fast.finish(700, 1);
        penalised.finish(650, 1);
        penalised.addPenalty(100);                  // 750 > 700
        far.reach(1, 5);
        near.reach(1, 9);
        List<Progress> ranked = RaceLogic.rank(List.of(near, slow, far, penalised, fast));
        assertEquals(List.of(fast, penalised, slow), ranked.subList(0, 3));
        assertEquals(List.of(far, near), ranked.subList(3, 5));      // same progress: first there wins
    }

    @Test
    void placementPointsDropTenPerPlaceToZero() {
        assertEquals(320, RaceLogic.placementPoints(1, 320, 10));
        assertEquals(310, RaceLogic.placementPoints(2, 320, 10));
        assertEquals(300, RaceLogic.placementPoints(3, 320, 10));
        assertEquals(0, RaceLogic.placementPoints(40, 320, 10));
    }

    @Test
    void clockFormatsMinutesSecondsAndTenths() {
        assertEquals("1:05.5", RaceLogic.clock(65 * 20 + 11));
        assertEquals("0:00.0", RaceLogic.clock(-4));
    }

    @Test
    void whoFinishesInTheSameTickSharesThePlace() {
        Progress a = p(), b = p(), c = p(), d = p(), e = p();
        assertTrue(a.finish(200, 0) && b.finish(180, 0) && c.finish(180, 0));
        List<Progress> r = RaceLogic.rank(List.of(a, b, c, d, e));
        assertEquals(List.of(1, 1, 3, 4, 5), java.util.stream.IntStream.range(0, 5).mapToObj(i -> RaceLogic.place(r, i)).toList(), "unfinished runners share nothing");
    }
}
