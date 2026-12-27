package nl.kmc.blockball;

import nl.kmc.blockball.BallTrail.Point;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BallTrailTest {

    @Test
    void itKeepsTheLastPositionsOldestFirst() {
        BallTrail t = new BallTrail(3);
        for (int i = 1; i <= 5; i++) t.record(i, 0, 0);
        List<Point> s = t.snapshot();
        assertEquals(3, s.size());
        assertEquals(3, s.get(0).x());
        assertEquals(5, s.get(2).x());
    }

    @Test
    void aTrailThatIsNotFullYetStartsAtTheFirstPoint() {
        BallTrail t = new BallTrail(10);
        t.record(1, 2, 3);
        t.record(4, 5, 6);
        assertEquals(2, t.size());
        assertEquals(1, t.snapshot().get(0).x());
        t.clear();
        assertEquals(0, t.size());
        assertTrue(t.snapshot().isEmpty());
    }

    @Test
    void interpolationWalksAlongThePath() {
        List<Point> path = List.of(new Point(0, 0, 0), new Point(10, 0, 0), new Point(10, 10, 0));
        assertEquals(0, BallTrail.at(path, 0).x());
        assertEquals(5, BallTrail.at(path, 0.25).x(), 1e-9);
        assertEquals(10, BallTrail.at(path, 0.5).x(), 1e-9);
        assertEquals(5, BallTrail.at(path, 0.75).y(), 1e-9);
        assertEquals(10, BallTrail.at(path, 1).y(), 1e-9);
        assertEquals(10, BallTrail.at(path, 7).y(), 1e-9, "beyond the end stays on the last point");
        assertEquals(0, BallTrail.at(path, -1).x(), 1e-9);
        assertNull(BallTrail.at(List.of(), 0.5));
    }

    @Test
    void aReplayTakesLongerWhenItIsSlower() {
        assertEquals(58, BallTrail.replayTicks(30, 2, 1.0));
        assertEquals(116, BallTrail.replayTicks(30, 2, 0.5));
        assertEquals(0, BallTrail.replayTicks(1, 2, 1.0));
    }
}
