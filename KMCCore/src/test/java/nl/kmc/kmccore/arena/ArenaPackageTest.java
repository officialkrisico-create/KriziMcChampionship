package nl.kmc.kmccore.arena;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class ArenaPackageTest {

    private static ArenaPackage.Manifest manifest() {
        return new ArenaPackage.Manifest(1, "survival_games", "main", 123L, "kmc_survival_games", new int[]{1, 2, 3, 4, 5, 6}, true, List.of());
    }

    @Test
    void aPackageRoundTripsWithSettingsBlocksAndExtraFiles(@TempDir File dir) throws Exception {
        File cfg = new File(dir, "c.yml"), blocks = new File(dir, "b.bin"), podium = new File(dir, "podium.yml");
        Files.writeString(cfg.toPath(), "game: survival_games\n");
        Files.write(blocks.toPath(), new byte[]{1, 2, 3, 4});
        Files.writeString(podium.toPath(), "center: x\n");
        File zip = new File(dir, "out/sg.zip");
        ArenaPackage.write(zip, manifest(), cfg, blocks, Map.of("podium.yml", podium));

        var m = ArenaPackage.readManifest(zip);
        assertEquals("survival_games", m.game());
        assertEquals("main", m.arena());
        assertEquals("kmc_survival_games", m.world());
        assertArrayEquals(new int[]{1, 2, 3, 4, 5, 6}, m.bounds());
        assertTrue(m.blocks());
        assertEquals(List.of("podium.yml"), m.files());

        File target = new File(dir, "extracted");
        var names = ArenaPackage.extract(zip, target, 1_000_000);
        assertTrue(names.containsAll(List.of("config.yml", "blocks.kmcarena", "files/podium.yml")));
        assertEquals("game: survival_games\n", Files.readString(new File(target, "config.yml").toPath()));
        assertArrayEquals(new byte[]{1, 2, 3, 4}, Files.readAllBytes(new File(target, "blocks.kmcarena").toPath()));
        assertTrue(new File(target, "files/podium.yml").isFile());
    }

    @Test
    void aPackageWithoutBlocksSaysSo(@TempDir File dir) throws Exception {
        File cfg = new File(dir, "c.yml");
        Files.writeString(cfg.toPath(), "a: 1\n");
        File zip = new File(dir, "x.zip");
        ArenaPackage.write(zip, manifest(), cfg, null, null);
        assertFalse(ArenaPackage.readManifest(zip).blocks());
    }

    private static File evil(File dir, String entry) throws Exception {
        File zip = new File(dir, "evil.zip");
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip.toPath()))) {
            out.putNextEntry(new ZipEntry("manifest.yml"));
            out.write("format: 1\ngame: g\narena: main\n".getBytes());
            out.closeEntry();
            out.putNextEntry(new ZipEntry(entry));
            out.write("pwned".getBytes());
            out.closeEntry();
        }
        return zip;
    }

    @Test
    void entriesOutsideTheKnownNamesAreIgnoredAndPathTricksNeverWriteOutside(@TempDir File dir) throws Exception {
        File target = new File(dir, "target");
        for (String name : List.of("../escape.txt", "files/../../escape.txt", "/abs.txt", "files/sub/dir.yml", "other.yml", "files/.hidden")) {
            var done = ArenaPackage.extract(evil(dir, name), target, 1000);
            assertTrue(done.isEmpty(), name + " must not be extracted");
        }
        assertFalse(new File(dir, "escape.txt").exists());
        assertFalse(new File(dir.getParentFile(), "escape.txt").exists());
    }

    @Test
    void aTooBigPackageIsRefusedAndLeavesNothingBehind(@TempDir File dir) throws Exception {
        File zip = evil(dir, "config.yml");
        File target = new File(dir, "t");
        assertThrows(java.io.IOException.class, () -> ArenaPackage.extract(zip, target, 3));
        assertFalse(new File(target, "config.yml").exists());
    }

    @Test
    void somethingThatIsNotAPackageIsRefused(@TempDir File dir) throws Exception {
        File junk = new File(dir, "junk.zip");
        Files.write(junk.toPath(), new byte[]{1, 2, 3});
        assertThrows(java.io.IOException.class, () -> ArenaPackage.readManifest(junk));
        File noManifest = new File(dir, "nm.zip");
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(noManifest.toPath()))) {
            out.putNextEntry(new ZipEntry("config.yml"));
            out.write(1);
            out.closeEntry();
        }
        assertThrows(java.io.IOException.class, () -> ArenaPackage.readManifest(noManifest));
    }
}
