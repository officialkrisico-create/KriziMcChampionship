package nl.kmc.kmccore.arena;

import nl.kmc.kmccore.arena.SceneryCodec.Ent;
import nl.kmc.kmccore.arena.SceneryCodec.Scenery;
import nl.kmc.kmccore.arena.SceneryCodec.Tile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SceneryCodecTest {

    private static Scenery sample() {
        return new Scenery("kmc_lobby",
                List.of(new Tile(1, 64, -3, "container", new byte[]{1, 2, 3}), new Tile(5, 70, 9, "sign", new byte[0])),
                List.of(new Ent("minecraft:armor_stand", 10.5, 65.0, -2.5, 90f, -10f, new byte[]{9, 8, 7, 6})));
    }

    @Test
    void roundTripKeepsEverything() throws IOException {
        Scenery back = SceneryCodec.decode(SceneryCodec.encode(sample()), 100, 1000);
        assertEquals("kmc_lobby", back.world());
        assertEquals(2, back.tiles().size());
        assertEquals("container", back.tiles().get(0).kind());
        assertArrayEquals(new byte[]{1, 2, 3}, back.tiles().get(0).data());
        assertEquals(-3, back.tiles().get(0).z());
        var e = back.entities().get(0);
        assertEquals("minecraft:armor_stand", e.type());
        assertEquals(10.5, e.x());
        assertEquals(90f, e.yaw());
        assertArrayEquals(new byte[]{9, 8, 7, 6}, e.nbt());
    }

    @Test
    void anEmptySceneryRoundTrips() throws IOException {
        Scenery back = SceneryCodec.decode(SceneryCodec.encode(new Scenery("w", List.of(), List.of())), 10, 10);
        assertTrue(back.isEmpty());
    }

    @Test
    void aFileCannotClaimMoreThanTheLimit() throws IOException {
        byte[] data = SceneryCodec.encode(sample());
        assertThrows(IOException.class, () -> SceneryCodec.decode(data, 1, 1000));          // 2 tiles, limit 1
        assertThrows(IOException.class, () -> SceneryCodec.decode(data, 100, 2));           // a record of 3 bytes, limit 2
    }

    @Test
    void garbageIsRefused() {
        assertThrows(IOException.class, () -> SceneryCodec.decode(new byte[]{1, 2, 3, 4, 5}, 10, 10));
    }

    @Test
    void writesAndReadsAFile(@TempDir File dir) throws IOException {
        File f = new File(dir, "scenery.kmcarena");
        SceneryCodec.write(f, sample());
        assertFalse(new File(dir, "scenery.kmcarena.tmp").exists());
        assertEquals(2, SceneryCodec.read(f, 100, 1000).tiles().size());
    }
}
