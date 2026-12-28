package nl.kmc.pyro.engine;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class EngineTest {

    @Test void coloursGradientsAndGhosts() {
        assertEquals(0xFF8800, Palette.parse("#ff8800").pick(0).at(0.5));
        ColorRun g = Palette.parse("#ff0000>#0000ff").pick(0);
        assertEquals(0xFF0000, g.at(0));
        assertEquals(0x0000FF, g.at(1));
        assertEquals(ColorRun.DARK, Palette.parse("red>dark>blue").pick(0).at(0.5));
        assertEquals(7, Palette.parse("rainbow").size());
        assertThrows(IllegalArgumentException.class, () -> Palette.parse("paars"));
        assertThrows(IllegalArgumentException.class, () -> Palette.parse("dark"));
        assertThrows(IllegalArgumentException.class, () -> Palette.parse(""));
    }

    @Test void aPaletteThatRefersToItselfIsRefused() {
        assertEquals(1, Palette.setCustom(Map.of("lus", "lus", "goed", "red,blue")).size());
        assertEquals(2, Palette.parse("goed").size());
        Palette.setCustom(Map.of());
    }

    @Test void theBudgetIsNeverExceededAndStarsGoBeforeTails() {
        Budget b = new Budget(100, 1, 1000);
        int heads = 0, tails = 0;
        for (int t = 0; t < 50; t++) {
            b.nextTick();
            int now = 0;
            for (int i = 0; i < 80; i++) if (b.allow(false)) { now++; if (t > 5) heads++; }
            for (int i = 0; i < 300; i++) if (b.allow(true)) { now++; if (t > 5) tails++; }
            assertTrue(now <= 100);
        }
        assertEquals(44 * 80, heads);
        assertTrue(tails > 44 * 15);
    }

    @Test void clearLeavesNothing() {
        Sky s = new Sky(1, new Budget(100, 1, 100), t -> fail(t));
        s.add(new Star());
        s.after(5, () -> fail("should be gone"));
        s.clear();
        assertTrue(s.idle());
        for (int i = 0; i < 10; i++) s.tick(new Recorder());
    }

    @Test void aMistakeInOneStarDoesNotStopTheRest() {
        int[] errors = {0};
        Sky s = new Sky(1, new Budget(100, 1, 100), t -> errors[0]++);
        Star bad = new Star(), good = new Star();
        bad.motion = (x, r) -> { throw new IllegalStateException("kapot"); };
        s.add(bad);
        s.add(good);
        s.after(1, () -> { throw new IllegalStateException("ook kapot"); });
        for (int i = 0; i < 3; i++) s.tick(new Recorder());
        assertEquals(2, errors[0]);
        assertEquals(1, s.stars());
    }

    @Test void theSkyDoesNotFillUpForever() {
        Sky s = new Sky(1, new Budget(100, 1, 3), t -> fail(t));
        for (int i = 0; i < 3; i++) assertTrue(s.add(new Star()));
        assertFalse(s.add(new Star()));
    }

    @Test void duringRunsEveryTick() {
        Sky s = new Sky(1, new Budget(100, 1, 3), t -> fail(t));
        java.util.List<Long> at = new java.util.ArrayList<>();
        s.during(4, i -> at.add(s.tick()));
        for (int i = 0; i < 10; i++) s.tick(new Recorder());
        assertEquals(List.of(0L, 1L, 2L, 3L), at);
    }
}
