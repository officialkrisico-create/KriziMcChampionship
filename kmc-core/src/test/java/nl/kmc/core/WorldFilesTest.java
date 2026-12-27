package nl.kmc.core;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WorldFilesTest {

    @Test
    void theNewLayoutPutsAWorldNextToTheMainDimension() {
        File main = new File("srv/world/dimensions/minecraft/overworld");
        List<File> c = WorldFiles.candidates(main, new File("srv"), "Bingo Test");
        assertEquals(new File("srv/world/dimensions/minecraft/bingo_test"), c.get(0));
        assertEquals(new File("srv", "Bingo Test"), c.get(1));
    }

    @Test
    void theOldLayoutOnlyKnowsTheContainer() {
        List<File> c = WorldFiles.candidates(new File("srv/world"), new File("srv"), "bingo_template");
        assertEquals(1, c.size());
        assertEquals(new File("srv", "bingo_template"), c.get(0));
    }

    @Test
    void keysAreLowerCaseWithUnderscores() {
        assertEquals("kmc_knockout_kings_tweede", WorldFiles.keyOf("KMC Knockout_Kings Tweede".replace("KMC ", "kmc_").replace(' ', '_')));
        assertEquals("my_world", WorldFiles.keyOf("My World"));
    }

    @Test
    void noMainWorldStillGivesTheOldPlace() {
        assertEquals(List.of(new File("srv", "x")), WorldFiles.candidates(null, new File("srv"), "x"));
    }
}
