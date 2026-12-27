package nl.kmc.kmccore.lobby;

import nl.kmc.kmccore.lobby.ParkourRun.Kind;
import nl.kmc.kmccore.lobby.ParkourRun.Spot;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ParkourRunTest {

    private static ParkourRun run() {
        return new ParkourRun(new Spot(0, 70, 0), List.of(new Spot(10, 72, 0), new Spot(20, 75, 0)), new Spot(30, 75, 5), 1.8, 8);
    }

    @Test
    void theClockStartsWhenYouStepOnTheStart() {
        ParkourRun r = run();
        assertEquals(Kind.NONE, r.update(5, 70, 0, 100).kind());
        assertFalse(r.running());
        assertEquals(Kind.STARTED, r.update(0.5, 70, 0.5, 100).kind());
        assertTrue(r.running());
        assertEquals(40, r.elapsed(140));
    }

    @Test
    void checkpointsMustBeTouchedInOrder() {
        ParkourRun r = run();
        r.update(0, 70, 0, 0);
        assertEquals(Kind.NONE, r.update(20, 75, 0, 10).kind(), "the second checkpoint first does nothing");
        var first = r.update(10, 72, 0, 20);
        assertEquals(Kind.CHECKPOINT, first.kind());
        assertEquals(1, first.index());
        assertEquals(Kind.CHECKPOINT, r.update(20, 75, 0, 40).kind());
        assertEquals(2, r.reached());
    }

    @Test
    void theFinishOnlyCountsAfterAllCheckpoints() {
        ParkourRun r = run();
        r.update(0, 70, 0, 0);
        assertEquals(Kind.NONE, r.update(30, 75, 5, 10).kind(), "finish before the checkpoints");
        r.update(10, 72, 0, 20);
        r.update(20, 75, 0, 40);
        var done = r.update(30, 75, 5, 100);
        assertEquals(Kind.FINISHED, done.kind());
        assertEquals(100, done.ticks());
        assertFalse(r.running());
    }

    @Test
    void fallingSendsYouBackToTheLastCheckpoint() {
        ParkourRun r = run();
        r.update(0, 70, 0, 0);
        assertEquals(new Spot(0, 70, 0), r.respawn(), "no checkpoint yet: the start");
        r.update(10, 72, 0, 20);
        assertEquals(Kind.FELL, r.update(12, 50, 0, 30).kind());
        assertEquals(new Spot(10, 72, 0), r.respawn());
        assertTrue(r.running(), "falling does not end the run");
    }

    @Test
    void theHeightMattersForTouchingASpot() {
        ParkourRun r = run();
        assertEquals(Kind.NONE, r.update(0, 80, 0, 0).kind(), "far above the start");
    }

    @Test
    void cancelStopsTheRun() {
        ParkourRun r = run();
        r.update(0, 70, 0, 0);
        r.cancel();
        assertFalse(r.running());
        assertEquals(0, r.elapsed(100));
    }

    @Test
    void theTopListIsFastestFirstAndLimited() {
        UUID a = new UUID(0, 1), b = new UUID(0, 2), c = new UUID(0, 3);
        var top = ParkourRun.top(Map.of(a, 900L, b, 400L, c, 650L), 2);
        assertEquals(2, top.size());
        assertEquals(b, top.get(0).getKey());
        assertEquals(c, top.get(1).getKey());
        assertTrue(ParkourRun.top(Map.of(), 5).isEmpty());
    }

    @Test
    void clockFormatsTicks() {
        assertEquals("0:00.0", ParkourRun.clock(0));
        assertEquals("1:05.5", ParkourRun.clock(20 * 65 + 11));
    }
}
