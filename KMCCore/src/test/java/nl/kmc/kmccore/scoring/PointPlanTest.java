package nl.kmc.kmccore.scoring;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** The arithmetic of points.yml, with the file that is shipped. */
class PointPlanTest {

    static final PointPlan PLAN = PointPlan.of(YamlConfiguration.loadConfiguration(
            new InputStreamReader(PointPlanTest.class.getResourceAsStream("/points.yml"), StandardCharsets.UTF_8)));

    private static double sum(int players) {
        double s = 0;
        for (int i = 1; i <= players; i++) s += PLAN.placement(i, players);
        return s;
    }

    @Test
    void theMultiplierClimbsEvenlyAndTheLastRoundPaysTheMost() {
        double before = 0;
        for (int r = 1; r <= 8; r++) {
            double m = PLAN.multiplier(r, 8);
            assertTrue(m > before, "round " + r);
            before = m;
        }
        assertEquals(1.0, PLAN.multiplier(1, 8));
        assertEquals(2.5, PLAN.multiplier(7, 8));
        assertEquals(3.0, PLAN.multiplier(8, 8));
        assertEquals(1.0, PLAN.multiplier(1, 1), "a single game pays the plain points");
        assertEquals(1.0, PLAN.multiplier(1, 2));
        assertEquals(3.0, PLAN.multiplier(2, 2));
        assertEquals(3.0, PLAN.multiplier(12, 8), "an extra round is a last round too");
    }

    @Test
    void theGoldenRoundNeverGoesAboveTheLastOne() {
        assertEquals(1.5, PLAN.golden(1.0));
        assertEquals(3.0, PLAN.golden(2.75));
        assertEquals(3.0, PLAN.golden(3.0));
    }

    @Test
    void everyPlacePaysLessThanTheOneBeforeWithAnyNumberOfPlayers() {
        for (int n = 1; n <= 40; n++) {
            for (int i = 2; i <= n; i++) assertTrue(PLAN.placement(i, n) < PLAN.placement(i - 1, n), i + " of " + n);
            assertEquals(350, PLAN.placement(1, n), 1e-9);
            if (n > 1) assertEquals(20, PLAN.placement(n, n), 1e-9);
        }
        assertEquals(0, PLAN.placement(0, 8));
    }

    @Test
    void soloGamesAndTeamGamesHandOutAboutTheSame() {
        double solo = sum(32), team = 0;
        for (int i = 1; i <= 8; i++) { solo += PLAN.teamBonus(i); team += PLAN.teamGame(i); }
        assertEquals(solo, team, solo * 0.05);
    }

    @Test
    void aSharedPotAddsUpAndNobodyGetsMoreThanTheMost() {
        Map<String, Double> earned = new LinkedHashMap<>(Map.of("a", 900.0, "b", 50.0, "c", 30.0, "d", 0.0));
        var out = PointPlan.share(earned, 250, 200);
        assertEquals(200, out.get("a"));
        assertEquals(31, out.get("b"));
        assertEquals(19, out.get("c"));
        assertEquals(0, out.get("d"));
        assertEquals(400, PointPlan.share(Map.of("a", 5.0, "b", 9.0), 1000, 200).values().stream().mapToInt(Integer::intValue).sum(), "everybody at the cap");
        assertTrue(PointPlan.share(Map.<String, Double>of(), 100, 50).isEmpty());
    }
}
