package nl.kmc.kmccore.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class AsyncFilesTest {

    @TempDir File dir;

    @Test void theNewestTextOfEveryFileIsOnDiskAfterClosing() throws Exception {
        AsyncFiles files = new AsyncFiles(Logger.getLogger("AsyncFilesTest"));
        File a = new File(dir, "a.yml"), b = new File(dir, "sub/b.yml");
        for (int i = 0; i <= 500; i++) { files.save(a, "a" + i); files.save(b, "b" + i); }
        files.close();
        assertEquals("a500", Files.readString(a.toPath()));
        assertEquals("b500", Files.readString(b.toPath()));
        assertArrayEquals(new String[]{"a.yml", "sub"}, java.util.Arrays.stream(dir.list()).sorted().toArray(), "no temporary files left");
    }

    @Test void savingAfterClosingStillWrites() throws Exception {
        AsyncFiles files = new AsyncFiles(Logger.getLogger("AsyncFilesTest"));
        files.close();
        File a = new File(dir, "a.yml");
        files.save(a, "late");
        assertEquals("late", Files.readString(a.toPath()));
    }
}
