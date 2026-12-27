package nl.kmc.kmccore.managers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AutomationRecoveryTest {

    private static AutomationManager.PreGameState sample() {
        return new AutomationManager.PreGameState("quake_craft", "auto-pre-quake_craft-3", "medals:\n  a: 1\n",
                1, 2, 2, "quake_craft", 1, 1, true, 1.5, false, List.of("red", "blue"), 120, 4, 9);
    }

    @Test
    void theStateSurvivesAWriteAndRead(@TempDir File dir) {
        File f = new File(dir, "recovery.yml");
        assertTrue(AutomationRecovery.save(f, sample()));
        assertEquals(sample(), AutomationRecovery.load(f));
    }

    @Test
    void withoutAFileThereIsNothingToRecover(@TempDir File dir) {
        assertNull(AutomationRecovery.load(new File(dir, "recovery.yml")));
        assertNull(AutomationRecovery.load(null));
    }

    @Test
    void clearRemovesTheFile(@TempDir File dir) {
        File f = new File(dir, "recovery.yml");
        AutomationRecovery.save(f, sample());
        AutomationRecovery.clear(f);
        assertFalse(f.exists());
        assertNull(AutomationRecovery.load(f));
        AutomationRecovery.clear(f);       // clearing twice is fine
    }

    @Test
    void aFileWithoutAGameIsIgnored(@TempDir File dir) throws Exception {
        File f = new File(dir, "recovery.yml");
        java.nio.file.Files.writeString(f.toPath(), "round: 3\n");
        assertNull(AutomationRecovery.load(f));
    }
}
