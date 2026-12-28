package nl.kmc.hitw.managers;

import nl.kmc.hitw.config.PatternDef;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class ShrinkPlanTest {

    @Test
    void thePlatformShrinksInStepsAndStopsAtTheMinimum() {
        ShrinkPlan p = ShrinkPlan.of(true, 18, 9, 2, 25, 15, 4);
        assertEquals(18, p.radiusAt(24.9));
        assertEquals(16, p.radiusAt(25));
        assertEquals(14, p.radiusAt(40));
        assertEquals(9, p.radiusAt(1000));
        for (double t = 0; t < 200; t += 0.05) assertTrue(p.radiusAt(t + 0.05) <= p.radiusAt(t));
    }

    @Test
    void itWarnsExactlyBeforeEveryStepAndNeverAfterTheLast() {
        ShrinkPlan p = ShrinkPlan.of(true, 18, 9, 2, 25, 15, 4);
        assertFalse(p.warns(20.9));
        assertTrue(p.warns(21.1));
        assertTrue(p.warns(24.9));
        assertFalse(p.warns(25.1));
        assertFalse(p.warns(500));
    }

    @Test
    void offMeansFullSize() {
        assertEquals(18, ShrinkPlan.of(false, 18, 9, 2, 25, 15, 4).radiusAt(500));
        assertFalse(ShrinkPlan.of(false, 18, 9, 2, 25, 15, 4).warns(24));
    }

    @Test
    void hardPatternsTakeOverLaterInTheRound() {
        List<PatternDef> defs = List.of(def("easy", 0, "NORMAL"), def("mid", 30, "ARCH"), def("hard", 60, "FAST"));
        assertTrue(share(defs, 65) < 0.3, "easy walls late in the round: " + share(defs, 65));
        assertEquals(1.0, share(defs, 5), 1e-9);
    }

    private static PatternDef def(String name, double min, String type) {
        return new PatternDef(name, 1, min, 1e9, 0, 1, List.of(new PatternDef.Step(type, 1)));
    }

    private static double share(List<PatternDef> defs, double t) {
        PatternPlanner p = new PatternPlanner(defs, List.of(0.0, 90.0), new Random(4), 60, 0.25);
        int easy = 0;
        for (int i = 0; i < 2000; i++) if (p.poll(t, Map.of()).typeId().equals("NORMAL")) easy++;
        return easy / 2000.0;
    }
}
