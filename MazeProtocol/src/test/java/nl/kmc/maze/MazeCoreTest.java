package nl.kmc.maze;

import nl.kmc.maze.MazeGenerator.Params;
import nl.kmc.maze.MazeLayout.Cell;
import nl.kmc.maze.MazeLayout.GateType;
import nl.kmc.maze.ObjectiveBoard.Objective;
import nl.kmc.maze.ObjectiveBoard.State;
import nl.kmc.maze.RoleAssigner.Role;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MazeCoreTest {

    private static Params params() {
        return new Params(9, 5, 3, List.of(GateType.KEY, GateType.CODE, GateType.SWITCHES, GateType.POWER), 2, 15);
    }

    @Test
    void generatedMazesAreSolvableForManySeeds() {
        int made = 0;
        for (long seed = 0; seed < 150; seed++) {
            MazeLayout m = MazeGenerator.generate(seed, params());
            if (m == null) continue;
            made++;
            assertEquals(List.of(), MazeVerifier.problems(m), "seed " + seed);
            assertEquals(4, m.gates.size());
            assertTrue(m.reachable(Set.of()).contains(m.exit));
        }
        assertTrue(made >= 120, "too many failed seeds: only " + made + " of 150 made a maze");
    }

    @Test
    void theSameSeedMakesTheSameMaze() {
        MazeLayout a = MazeGenerator.generateVerified(7, params(), 20), b = MazeGenerator.generateVerified(7, params(), 20);
        assertNotNull(a);
        assertEquals(a.exit, b.exit);
        assertEquals(a.path, b.path);
        assertEquals(a.gates.get(1).code[0], b.gates.get(1).code[0]);
    }

    @Test
    void everyKindOfGateCanBePlaced() {
        Params all = new Params(9, 5, 3, List.of(GateType.KEY, GateType.PLATES, GateType.TIMED, GateType.CODE, GateType.BRIDGE, GateType.SWITCHES, GateType.POWER), 1, 12);
        MazeLayout m = MazeGenerator.generateVerified(3, all, 60);
        assertNotNull(m);
        assertEquals(7, m.gates.size());
        assertEquals(12, m.gates.get(2).seconds);
    }

    @Test
    void theVerifierCatchesAKeyThatLiesBehindItsOwnGate() {
        MazeLayout m = MazeGenerator.generateVerified(11, params(), 40);
        assertNotNull(m);
        // move the key of the first gate to the exit: unreachable before that gate opens
        m.gates.get(0).cells.set(0, m.exit);
        assertFalse(MazeVerifier.problems(m).isEmpty());
    }

    @Test
    void theVerifierCatchesABadCodeAndABadSwitchOrder() {
        MazeLayout m = MazeGenerator.generateVerified(5, params(), 40);
        assertNotNull(m);
        m.gates.get(1).code = new int[]{1, 2};
        m.gates.get(2).order = new int[]{0, 0, 1};
        var p = MazeVerifier.problems(m);
        assertTrue(p.stream().anyMatch(s -> s.contains("code")), p.toString());
        assertTrue(p.stream().anyMatch(s -> s.contains("schakelvolgorde")), p.toString());
    }

    @Test
    void secretRoomsAreNotPartOfTheMazeUntilOpened() {
        MazeLayout m = MazeGenerator.generateVerified(2, params(), 40);
        assertNotNull(m);
        for (Cell room : m.secret.keySet()) {
            assertFalse(m.reachable(Set.of()).contains(room));
            assertTrue(m.neighbors(room, Set.of()).isEmpty());
        }
    }

    @Test
    void objectivesUnlockInOrderAndPayOnce() {
        ObjectiveBoard b = new ObjectiveBoard(List.of(
                new Objective("g0", true, List.of()),
                new Objective("g1", true, List.of("g0")),
                new Objective("exit", true, List.of("g1")),
                new Objective("bonus", false, List.of())));
        assertEquals(State.LOCKED, b.state("g1"));
        assertNull(b.complete("g1"));                        // not available yet
        assertEquals(List.of("g1"), b.complete("g0"));
        assertNull(b.complete("g0"));                        // a second completion changes nothing
        assertTrue(b.complete("bonus").isEmpty());
        assertEquals(1, b.doneOptional());
        assertFalse(b.allMandatoryDone());
        b.complete("g1");
        b.complete("exit");
        assertTrue(b.allMandatoryDone());
        assertEquals(3, b.mandatoryTotal());
    }

    @Test
    void rolesAreCombinedForSmallTeamsAndAllFourAlwaysExist() {
        for (int n = 1; n <= 7; n++) {
            List<UUID> team = new java.util.ArrayList<>();
            for (int i = 0; i < n; i++) team.add(UUID.randomUUID());
            Map<UUID, Set<Role>> r = RoleAssigner.assign(team, RoleAssigner.defaultPolicy(Math.min(n, 4)), 42);
            assertEquals(n, r.size());
            Set<Role> covered = new java.util.HashSet<>();
            r.values().forEach(covered::addAll);
            assertEquals(Set.of(Role.values()), covered, "team of " + n);
            if (n >= 4) for (Set<Role> s : r.values()) assertFalse(s.isEmpty());
        }
    }

    @Test
    void roleAssignmentIsRepeatableForASeed() {
        List<UUID> team = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        assertEquals(RoleAssigner.assign(team, null, 9), RoleAssigner.assign(team, null, 9));
    }
}
