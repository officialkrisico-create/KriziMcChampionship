package nl.kmc.quake.managers;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class SpawnPlanTest {

    private static List<SpawnPlan.Place> line(int n) {
        List<SpawnPlan.Place> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(new SpawnPlan.Place("p" + i, i * 10, 0, 0));
        return out;
    }

    private static final List<SpawnPlan.Kind<String>> KINDS = List.of(new SpawnPlan.Kind<>("weak", 80, 1, true),
            new SpawnPlan.Kind<>("good", 30, 2, true), new SpawnPlan.Kind<>("epic", 10, 4, false), new SpawnPlan.Kind<>("legend", 4, 8, false));

    @Test
    void everyPlaceGetsOneTurnPerCycle() {
        SpawnPlan<String> plan = new SpawnPlan<>(line(9), KINDS, new Random(1));
        for (int cycle = 0; cycle < 20; cycle++) {
            HashSet<String> seen = new HashSet<>();
            for (int i = 0; i < 9; i++) seen.add(plan.next(false).place());
            assertEquals(9, seen.size());
        }
    }

    @Test
    void theStrongOnesAreDividedEvenly() {
        for (long seed = 0; seed < 50; seed++) {
            SpawnPlan<String> plan = new SpawnPlan<>(line(8), KINDS, new Random(seed));
            for (int i = 0; i < 8 * 12; i++) plan.next(false);
            int min = Integer.MAX_VALUE, max = 0;
            for (var p : line(8)) { min = Math.min(min, plan.received(p.id())); max = Math.max(max, plan.received(p.id())); }
            assertTrue(max - min <= 8, "seed " + seed + ": " + min + " to " + max);
        }
    }

    @Test
    void theWeightsStillDecideWhatAppears() {
        SpawnPlan<String> plan = new SpawnPlan<>(line(10), KINDS, new Random(3));
        Map<String, Integer> n = new HashMap<>();
        for (int i = 0; i < 12400; i++) n.merge(plan.next(false).type(), 1, Integer::sum);
        assertEquals(8000, n.get("weak"), 300);
        assertEquals(400, n.get("legend"), 80);
    }

    @Test
    void nothingStrongInTheFirstCycles() {
        SpawnPlan<String> plan = new SpawnPlan<>(line(30), KINDS, new Random(5));
        for (int i = 0; i < 30; i++) assertTrue(List.of("weak", "good").contains(plan.next(true).type()));
    }

    @Test
    void turnsJumpAcrossTheArena() {
        List<SpawnPlan.Place> order = SpawnPlan.spread(line(10), new Random(2));
        for (int i = 1; i < 8; i++) assertTrue(Math.abs(order.get(i).x() - order.get(i - 1).x()) >= 20);
    }

    @Test
    void noPlacesGivesNothing() { assertNull(new SpawnPlan<>(List.of(), KINDS, new Random(1)).next(false)); }
}
