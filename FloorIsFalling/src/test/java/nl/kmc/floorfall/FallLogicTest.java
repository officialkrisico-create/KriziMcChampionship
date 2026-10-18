package nl.kmc.floorfall;

import nl.kmc.floorfall.FallLogic.Group;
import nl.kmc.floorfall.FallLogic.Pattern;
import nl.kmc.floorfall.FallLogic.SectionSpec;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class FallLogicTest {

    private static List<SectionSpec> specs() {
        return List.of(
                new SectionSpec("a", 1, 1, 0), new SectionSpec("b", 1, 1, 0),
                new SectionSpec("c", 2, 1, 2), new SectionSpec("d", 3, 2, 0),
                new SectionSpec("e", 4, 2, 0), new SectionSpec("perm", 0, 2, 0));
    }

    @Test
    void sectionsWithTheSameOrderCollapseTogetherAndOrderZeroNever() {
        List<Group> g = FallLogic.plan(specs(), Pattern.SEQUENCE, new Random(1));
        assertEquals(4, g.size());
        assertEquals(List.of("a", "b"), g.get(0).ids());
        assertEquals(List.of("c"), g.get(1).ids());
        assertTrue(g.stream().noneMatch(x -> x.ids().contains("perm")));
    }

    @Test
    void randomKeepsTheLevelsInOrder() {
        for (long seed = 0; seed < 30; seed++) {
            List<Group> g = FallLogic.plan(specs(), Pattern.RANDOM, new Random(seed));
            assertEquals(4, g.size());
            int last = 0;
            for (Group x : g) { assertTrue(x.level() >= last, "level went back, seed " + seed); last = x.level(); }
        }
    }

    @Test
    void theScheduleSpeedsUpAndNeverGoesBelowTheMinimum() {
        List<Group> g = FallLogic.plan(specs(), Pattern.SEQUENCE, new Random(1));
        long[] t = FallLogic.schedule(g, 20, 10, 4, 3);
        assertEquals(20 * 20, t[0]);
        assertEquals((20 + 10) * 20, t[1]);              // base interval
        assertEquals((20 + 10 + 6 + 2) * 20, t[2]);      // 10 - 4 = 6, plus the 2 s pause of group "c"
        assertEquals((20 + 10 + 6 + 2 + 3) * 20, t[3]);  // 10 - 8 = 2, held at the minimum of 3
        for (int i = 1; i < t.length; i++) assertTrue(t[i] > t[i - 1]);
    }

    @Test
    void levelsAreCountedFromTheTop() {
        List<Double> floors = List.of(100.0, 92.0, 84.0, 76.0);
        assertEquals(1, FallLogic.levelOf(101, floors));      // standing on the top floor
        assertEquals(2, FallLogic.levelOf(93, floors));
        assertEquals(2, FallLogic.levelOf(97, floors));       // falling from 1 to 2
        assertEquals(4, FallLogic.levelOf(77, floors));
        assertEquals(5, FallLogic.levelOf(50, floors));       // below everything
    }

    @Test
    void theLastSurvivorWinsAndTheLastOneOutIsBestOfTheRest() {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID(), d = UUID.randomUUID();
        // c went out first, then d; a and b are alive, b is deeper
        List<UUID> r = FallLogic.survivorRanking(List.of(a, b), List.of(c, d), Map.of(a, 2, b, 3));
        assertEquals(List.of(b, a, d, c), r);
    }
}
