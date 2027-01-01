package nl.kmc.laser;

import nl.kmc.laser.LaserBoard.Comp;
import nl.kmc.laser.LaserBoard.Dir;
import nl.kmc.laser.LaserBoard.Type;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Bodies, prisms, walls that sink, floors, the straight pieces that are drawn, and the puzzles made with them. */
class LaserShowRulesTest {

    private static Comp comp(Type t, String id, String color) { Comp c = new Comp(); c.type = t; c.id = id; if (color != null) c.color = color; return c; }

    private static LaserBoard line(String color) {
        LaserBoard b = new LaserBoard(9, 9);
        b.set(0, 4, comp(Type.EMITTER, null, color));
        return b;
    }

    @Test
    void aBodyStopsTheBeam() {
        LaserBoard b = line("RED");
        b.set(8, 4, comp(Type.RECEIVER, "r1", null));
        assertTrue(LaserSim.trace(b, 200).isActive("r1"));
        var r = LaserSim.trace(b, 200, Set.of(4 * 9 + 5));
        assertFalse(r.isActive("r1"));
        assertEquals(1, r.runs.size());
        assertEquals(LaserSim.End.BODY, r.runs.getFirst().end);
        assertEquals(4.7, r.runs.getFirst().len, 1e-9);
        assertTrue(LaserSim.trace(b, 200, Set.of(3 * 9 + 5)).isActive("r1"), "next to the beam nothing happens");
    }

    @Test
    void aPrismSplitsInThreeColours() {
        LaserBoard b = line("WHITE");
        b.set(4, 4, comp(Type.PRISM, null, null));
        String[] need = {"RED", "GREEN", "BLUE"};
        int[][] at = {{4, 0}, {8, 4}, {4, 8}};
        for (int i = 0; i < 3; i++) { Comp c = comp(Type.RECEIVER, "r" + i, null); c.needColor = need[i]; b.set(at[i][0], at[i][1], c); }
        assertTrue(LaserSim.solved(b, 200));
        b.get(0, 4).color = "YELLOW";
        assertEquals(Set.of("r0", "r1"), LaserSim.trace(b, 200).active.keySet(), "yellow has no blue in it");
    }

    @Test
    void aGateSinksWhileItsReceiverIsLit() {
        LaserBoard b = line("RED");
        Comp g = comp(Type.GATE, null, null);
        g.unlockedBy = "key";
        b.set(3, 4, g);
        b.set(8, 4, comp(Type.RECEIVER, "r1", null));
        Comp e = comp(Type.EMITTER, null, "BLUE");
        b.set(0, 1, e);
        b.set(8, 1, comp(Type.RECEIVER, "key", null));
        assertTrue(LaserSim.trace(b, 200).isActive("r1"));
        var r = LaserSim.trace(b, 200, Set.of(9 + 4));
        assertFalse(r.isActive("r1"), "somebody stands in the light that keeps it open");
        assertFalse(r.isActive("key"));
    }

    @Test
    void theStraightPiecesFollowTheBeam() {
        LaserBoard b = line("RED");
        b.set(4, 4, comp(Type.MIRROR, "m1", null));
        b.set(4, 1, comp(Type.ABSORBER, null, null));
        var r = LaserSim.trace(b, 200);
        assertEquals(2, r.runs.size());
        var up = r.runs.get(1);
        assertEquals(Dir.N, up.dir);
        assertEquals(4, up.dist);
        assertEquals(2.5, up.len, 1e-9);
        assertEquals(LaserSim.End.ABSORBER, up.end);
        assertArrayEquals(new int[]{4, 1}, up.target());
    }

    @Test
    void noLightGoesThroughTheFloor() {
        LaserBoard b = new LaserBoard(9, 23);
        PuzzleDef.separate(b);
        assertEquals(7, PuzzleDef.floorRows(23));
        assertEquals(0, PuzzleDef.floorRows(22));
        Comp e = comp(Type.EMITTER, null, "RED");
        e.dir = Dir.S;
        b.set(3, 1, e);
        b.set(3, 9, comp(Type.RECEIVER, "r1", null));
        assertFalse(LaserSim.trace(b, 200).isActive("r1"));
    }

    @Test
    void theBuiltInPuzzlesAreGood() {
        Map<?, ?> root = new Yaml().load(getClass().getResourceAsStream("/builtin-puzzles.yml"));
        Set<PuzzleDef.View> views = new HashSet<>();
        for (Object o : (List<?>) root.get("puzzles")) {
            List<String> problems = new ArrayList<>();
            PuzzleDef d = PuzzleDef.parse((Map<?, ?>) o, 100, 120, problems);
            assertNotNull(d, problems.toString());
            assertEquals(List.of(), d.validate());
            views.add(d.view());
            List<String> again = PuzzleDraft.fromMap((Map<?, ?>) o).check();
            assertEquals(List.of(), again, "the editor can open it");
        }
        assertEquals(Set.of(PuzzleDef.View.AUTO, PuzzleDef.View.WALL, PuzzleDef.View.FLOORS), views);
    }

    @Test
    void generatedPuzzlesWorkOutFast() {
        Random rnd = new Random(5);
        int absorbers = 0, gates = 0;
        long slowest = 0;
        for (int i = 0; i < 25; i++) {
            List<PuzzleDef> made = new ArrayList<>();
            long t = System.nanoTime();
            made.add(PuzzleGenerator.generate("a", PuzzleDef.Difficulty.MEDIUM, 11, 9, 5, 1, 100, rnd));
            made.add(PuzzleGenerator.generate("b", PuzzleDef.Difficulty.HARD, 11, 9, 7, 1, 100, rnd));
            made.add(PuzzleGenerator.generatePrism("c", PuzzleDef.Difficulty.HARD, 11, 9, 2, 1, 100, rnd));
            made.add(PuzzleGenerator.generateFloors("d", PuzzleDef.Difficulty.HARD, 9, 7, 2, 1, 100, rnd));
            made.add(PuzzleGenerator.generateExpert("e", 13, 14, 4, 3, 1, 100, rnd));
            slowest = Math.max(slowest, (System.nanoTime() - t) / 1_000_000);
            for (PuzzleDef d : made) { assertNotNull(d, "made " + made); absorbers += d.board().find(Type.ABSORBER).size(); gates += d.board().find(Type.GATE).size(); }
        }
        System.out.println("five puzzles took at most " + slowest + " ms");
        assertTrue(absorbers > 50);
        assertTrue(gates > 10, "gates " + gates);
    }
}
