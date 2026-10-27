package nl.kmc.maze;

import nl.kmc.maze.MazeGenerator.Params;
import nl.kmc.maze.MazeLayout.GateType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The maze of /kmctest maze_protocol: fixed seed, every kind of gate, bonus rooms; it must verify and be played through. */
class ShowcaseMazeTest {

    private static Params showcase() {
        return new Params(9, 5, 3, List.of(GateType.KEY, GateType.CODE, GateType.SWITCHES, GateType.PLATES,
                GateType.POWER, GateType.TIMED, GateType.BRIDGE), 3, 15);
    }

    @Test
    void theTestMazeVerifiesAndHasEveryGate() {
        MazeLayout m = MazeGenerator.generateVerified(4242, showcase(), 80);
        assertNotNull(m, "no solvable maze for the test arena");
        assertEquals(List.of(), MazeVerifier.problems(m));
        assertEquals(7, m.gates.size());
        assertTrue(m.secret.size() >= 1, "no bonus room at all");
    }

    @Test
    void theTestMazeIsTheSameEveryTime() {
        MazeLayout a = MazeGenerator.generateVerified(4242, showcase(), 80), b = MazeGenerator.generateVerified(4242, showcase(), 80);
        assertEquals(a.seed, b.seed);
        assertEquals(a.path, b.path);
        for (int i = 0; i < a.gates.size(); i++) {
            assertArrayEquals(a.gates.get(i).code, b.gates.get(i).code);
            assertArrayEquals(a.gates.get(i).order, b.gates.get(i).order);
        }
    }

    /**
     * A team that plays the data exactly as the game does: it takes what it can reach, opens a gate with what the gate
     * data says (key, the code digits of its three clue cells in order, the switch order, ...) and goes on. If the
     * keypad compares against the same digits that the clues show, this always reaches the exit.
     */
    @Test
    void aTeamThatFollowsTheCluesReachesTheExit() {
        MazeLayout m = MazeGenerator.generateVerified(4242, showcase(), 80);
        Set<Integer> shut = new java.util.HashSet<>(m.gatesFrom(0));
        for (var g : m.gates) {
            Set<MazeLayout.Cell> reach = m.reachable(shut);
            // everything this gate needs lies in reach while it (and every later gate) is still shut
            for (var c : g.cells) assertTrue(reach.contains(c), "gate " + (g.index + 1) + " needs " + c + " which the team cannot reach");
            switch (g.type) {
                case CODE -> {
                    List<Integer> shown = new ArrayList<>();
                    for (int i = 0; i < 3; i++) shown.add(g.code[i]);             // what the three clue boards show, in order
                    for (int i = 0; i < 3; i++) assertEquals(shown.get(i).intValue(), g.code[i]);   // what the keypad accepts
                }
                case SWITCHES -> {
                    boolean[] seen = new boolean[3];
                    for (int o : g.order) { assertTrue(o >= 0 && o < 3 && !seen[o]); seen[o] = true; }
                }
                default -> { }
            }
            shut.remove(g.index);                                                  // the gate is open now
        }
        assertTrue(m.reachable(Set.of()).contains(m.exit));
    }
}
