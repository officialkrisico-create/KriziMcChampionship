package nl.kmc.laser;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PuzzleDraftTest {

    /** The shipped easy_corner: an emitter to the east, a mirror that has to be turned, a receiver to the north of it. */
    private static PuzzleDraft corner() {
        PuzzleDraft d = (PuzzleDraft) PuzzleDraft.create("my_corner", "easy", 7, 5);
        assertNull(d.place(0, 2, "emitter", List.of("dir=EAST", "color=RED")));
        assertNull(d.place(3, 2, "mirror", List.of("orient=BACKSLASH", "id=m1")));
        assertNull(d.place(3, 0, "receiver", List.of("id=r1")));
        assertNull(d.place(5, 3, "wall", List.of()));
        return d;
    }

    @Test
    void aFinishedDraftPassesTheGamesOwnChecks() {
        assertEquals(List.of(), corner().check());
    }

    @Test
    void theDraftBecomesARealPuzzleWithTheGivenSettings() {
        PuzzleDraft d = corner();
        d.setTimeLimit(90);
        d.setPoints(150);
        PuzzleDef def = d.toDef(new ArrayList<>());
        assertNotNull(def);
        assertEquals("my_corner", def.id());
        assertEquals(PuzzleDef.Difficulty.EASY, def.difficulty());
        assertEquals(90, def.timeLimitSeconds());
        assertEquals(150, def.points());
        assertEquals(7, def.board().width());
        assertNotNull(LaserSim.solve(def.board(), PuzzleDef.MAX_STEPS));
    }

    @Test
    void missingPartsAreReported() {
        PuzzleDraft d = (PuzzleDraft) PuzzleDraft.create("empty", "easy", 5, 5);
        List<String> problems = d.check();
        assertTrue(problems.stream().anyMatch(p -> p.contains("emitter")), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("receiver")), problems.toString());
    }

    @Test
    void aPuzzleThatStartsSolvedIsReported() {
        PuzzleDraft d = (PuzzleDraft) PuzzleDraft.create("solved", "easy", 5, 3);
        d.place(0, 1, "emitter", List.of("dir=EAST"));
        d.place(4, 1, "receiver", List.of("id=r1"));
        assertTrue(d.check().stream().anyMatch(p -> p.contains("al opgelost")), d.check().toString());
    }

    @Test
    void placingReplacesWhatWasThereAndWallsAndComponentsShareTheCell() {
        PuzzleDraft d = (PuzzleDraft) PuzzleDraft.create("xx", "medium", 5, 5);
        d.place(2, 2, "mirror", List.of("id=a"));
        d.place(2, 2, "wall", List.of());
        assertEquals(List.of("2,2"), d.toMap().get("walls"));
        assertEquals(0, ((List<?>) d.toMap().get("components")).size());
        d.place(2, 2, "absorber", List.of());
        assertFalse(d.toMap().containsKey("walls"));
        d.clear(2, 2);
        assertEquals(0, ((List<?>) d.toMap().get("components")).size());
    }

    @Test
    void badInputGivesAnErrorTextNotAnException() {
        PuzzleDraft d = (PuzzleDraft) PuzzleDraft.create("xx", "easy", 5, 5);
        assertNotNull(d.place(9, 9, "mirror", List.of()), "outside the board");
        assertNotNull(d.place(1, 1, "laser", List.of()), "unknown part");
        assertNotNull(d.place(1, 1, "mirror", List.of("dir")), "not key=value");
        assertNotNull(d.place(1, 1, "mirror", List.of("size=3")), "unknown option");
        assertInstanceOf(String.class, PuzzleDraft.create("a", "easy", 5, 5), "name too short");
        assertInstanceOf(String.class, PuzzleDraft.create("ok_name", "wild", 5, 5), "unknown difficulty");
        assertInstanceOf(String.class, PuzzleDraft.create("ok_name", "easy", 2, 5), "too small");
        assertInstanceOf(String.class, PuzzleDraft.create("ok name", "easy", 5, 5), "space in the name");
    }

    @Test
    void theAsciiPictureShowsTheCoordinates() {
        List<String> pic = corner().ascii();
        assertEquals("   0123456", pic.get(0));
        assertEquals(" 0 ...R...", pic.get(1));      // the receiver at (3,0)
        assertEquals(" 2 >..\\...", pic.get(3));      // the emitter at (0,2) and the mirror at (3,2)
        assertEquals(" 3 .....#.", pic.get(4));       // the wall at (5,3)
    }

    @Test
    void aDraftThatDoesNotParseYetStillShowsItsWalls() {
        PuzzleDraft d = (PuzzleDraft) PuzzleDraft.create("xx", "easy", 4, 3);
        d.place(1, 1, "mirror", List.of("id=m"));
        d.place(2, 1, "mirror", List.of("id=m"));              // the same id twice: does not parse
        d.place(0, 0, "wall", List.of());
        assertEquals(" 0 #...", d.ascii().get(1));
    }

    @Test
    void aSavedPuzzleCanBeLoadedAgainAndEditedFurther(@TempDir File dir) throws Exception {
        File f = CustomPuzzles.file(dir);
        assertTrue(CustomPuzzles.load(f).isEmpty());
        CustomPuzzles.save(f, corner().toMap());
        List<Map<?, ?>> saved = CustomPuzzles.load(f);
        assertEquals(1, saved.size());
        assertEquals("my_corner", saved.get(0).get("id"));

        PuzzleDraft again = PuzzleDraft.fromMap(saved.get(0));
        assertEquals(List.of(), again.check(), "what comes back from the file is still a valid puzzle");
        again.place(1, 4, "absorber", List.of());
        CustomPuzzles.save(f, again.toMap());                   // same id: replaced, not duplicated
        assertEquals(1, CustomPuzzles.load(f).size());

        PuzzleDef def = PuzzleDef.parse(CustomPuzzles.load(f).get(0), 100, 120, new ArrayList<>());
        assertNotNull(def);
        assertEquals(1, def.board().find(LaserBoard.Type.ABSORBER).size());
    }

    @Test
    void deleteRemovesOnlyThatPuzzle(@TempDir File dir) throws Exception {
        File f = CustomPuzzles.file(dir);
        CustomPuzzles.save(f, corner().toMap());
        PuzzleDraft other = corner();
        other = PuzzleDraft.fromMap(Map.of("id", "other", "difficulty", "EASY", "size", List.of(7, 5), "components", other.toMap().get("components")));
        CustomPuzzles.save(f, other.toMap());
        assertTrue(CustomPuzzles.delete(f, "my_corner"));
        assertFalse(CustomPuzzles.delete(f, "my_corner"));
        assertEquals(1, CustomPuzzles.load(f).size());
        assertEquals("other", CustomPuzzles.load(f).get(0).get("id"));
    }
}
