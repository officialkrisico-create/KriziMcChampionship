package nl.kmc.hitw.wall;

import nl.kmc.hitw.config.HitwConfig;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** The search that keeps walls fair, first on walls of which the answer is known, then on everything that ships. */
class WallSolverTest {

    private static final WallSolver SOLVER = new WallSolver(new WallSolver.Skill(5.0, 10, 0.25, 1.8, 1.5, 24, 0.2));
    private static final HitwConfig CFG = new HitwConfig();

    @BeforeAll
    static void load() {
        CFG.load(YamlConfiguration.loadConfiguration(new InputStreamReader(
                WallSolverTest.class.getResourceAsStream("/config.yml"), StandardCharsets.UTF_8)));
    }

    private static WallShape wall(double thickness, Rect... solids) {
        return new WallShape("T", "T", "RED_CONCRETE", List.of(solids), 22, thickness, 1, Double.NaN);
    }

    private static boolean possible(WallShape w, double speed, double u) {
        return SOLVER.solve(List.of(new WallSolver.Incoming(w, 32, 1)), speed, 0, 17, null).from(u);
    }

    @Test
    void aClosedWallIsImpossibleAndNoWallIsNot() {
        assertFalse(possible(wall(1, new Rect(-22, 22, 0, 12)), 8, 0));
        assertTrue(SOLVER.solve(List.of(), 8, 0, 17, null).from(0));
    }

    @Test
    void aLowBarNeedsAJumpAndATallOneTheChargedJump() {
        assertTrue(possible(wall(0.5, new Rect(-22, 22, 0, 0.7)), 10, 0));
        WallShape tall = wall(0.5, new Rect(-22, 22, 0, 1.7));
        assertTrue(possible(tall, 10, 0));
        WallSolver noCharge = new WallSolver(new WallSolver.Skill(5, 10, 0.25, 1.8, 1.5, 0, 0));
        assertFalse(noCharge.solve(List.of(new WallSolver.Incoming(tall, 32, 1)), 10, 0, 17, null).from(0));
        assertFalse(possible(wall(0.5, new Rect(-22, 22, 0, 3.2)), 10, 0));
        assertFalse(possible(tall, 30, 0), "no time left to charge");
    }

    @Test
    void aHighBarNeedsSneaking() {
        assertTrue(possible(wall(0.7, new Rect(-22, 22, 1.6, 12)), 10, 0));
        assertFalse(possible(wall(0.7, new Rect(-22, 22, 1.4, 12)), 10, 0));
    }

    @Test
    void aHoleFurtherAwayThanYouCanRunIsImpossible() {
        WallShape w = wall(1, new Rect(-22, 8, 0, 12), new Rect(11, 22, 0, 12));           // the opening is at 9.5
        assertTrue(possible(w, 10, 0), "9 blocks in 2.7 seconds");
        assertFalse(possible(w, 20, 0), "9 blocks in 1 second");
        assertTrue(possible(w, 20, 9.5), "already there");
    }

    @Test
    void ownTeamGateIsOpen() {
        WallShape w = wall(1, new Rect(-22, 0, 0, 12), new Rect(0, 22, 0, 12).with("RED_CONCRETE", "red"));
        assertTrue(SOLVER.solve(List.of(new WallSolver.Incoming(w, 32, 1)), 8, 0, 17, "red").from(0));
        assertFalse(SOLVER.solve(List.of(new WallSolver.Incoming(w, 32, 1)), 8, 0, 17, "blue").from(0));
    }

    /**
     * What the game does, for every shipped type, every size of the platform and the speeds of a whole round: with the
     * steps the game takes (slower, wider) there is always a way through from everywhere on the platform.
     */
    @Test
    void everyShippedWallCanBeMadeFair() {
        // (types are independent of each other, so they are checked at the same time)
        List<String> bad = CFG.wallTypes.ids().parallelStream().filter(id -> {
            for (int radius : new int[]{9, 13, 18}) for (double speed : new double[]{5, 10, 17.5}) for (int seed = 0; seed < 3; seed++) {
                double pace = 0;
                for (int tries = 0; tries < 4 && pace == 0; tries++) pace = pace(id, radius, speed, seed * 10 + tries, 1 + 0.25 * tries);
                if (pace == 0) return true;
            }
            return false;
        }).toList();
        assertEquals(List.of(), bad);
    }

    private static double pace(String id, int radius, double speed, long seed, double scale) {
        double spawn = 18 + CFG.spawnMargin;
        Random rnd = new Random(seed);
        WallBuildContext ctx = new WallBuildContext(22, 0, Math.max(4, 5.6 * 0.55 * (spawn - radius) / speed), radius * 0.88, scale, rnd, spawn, radius,
                List.of("red", "blue"), Map.of("red", "RED_CONCRETE", "blue", "BLUE_CONCRETE"));
        WallShape w = CFG.wallTypes.build(id, ctx);
        for (double pace = 1; ; pace = Math.max(CFG.slowestPace, pace * 0.82)) {
            boolean ok = true;
            for (int s = -radius + 3; s <= radius - 3 && ok; s += 3) {
                double edge = WallSolver.edge(radius, s);
                var in = List.of(new WallSolver.Incoming(w, spawn, w.speedMult() * pace));
                for (String team : new String[]{"red", "blue"})
                    for (double u : new double[]{-edge * 0.8, 0, edge * 0.8}) ok = ok && SOLVER.survives(in, speed, s, u, radius, team);
            }
            if (ok) return pace;
            if (pace <= CFG.slowestPace) return 0;
        }
    }

    /** One spawn decision with 32 players must not cost a noticeable part of a tick. */
    @Test
    void theSearchIsFast() {
        WallShape w = CFG.wallTypes.build("COMBO_ARCH_SLIDER", new WallBuildContext(22, 0, 6, 15, 1, new Random(1), 32, 18, List.of(), Map.of()));
        for (int i = 0; i < 300; i++) SOLVER.solve(List.of(new WallSolver.Incoming(w, 32, 1)), 8, 0, 17, null);
        long t = System.nanoTime();
        for (int i = 0; i < 100; i++) SOLVER.solve(List.of(new WallSolver.Incoming(w, 32, 1)), 8, i % 10, 14, null);
        double ms = (System.nanoTime() - t) / 1e8;
        System.out.println("[solver] " + ms + " ms per row");
        assertTrue(ms < 5, ms + " ms");
    }
}
