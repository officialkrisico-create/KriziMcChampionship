package nl.kmc.adventure.models;

import nl.kmc.adventure.models.RacerData.CheckpointResult;
import nl.kmc.adventure.models.RacerData.ShortcutResult;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RacerShortcutTest {

    private static RacerData racer() {
        RacerData r = new RacerData(UUID.randomUUID(), "Anna");
        r.startFirstLap(1000);
        return r;
    }

    @Test
    void aShortcutCreditsTheSkippedCheckpoints() {
        RacerData r = racer();
        assertEquals(CheckpointResult.OK, r.passCheckpoint(1));
        assertEquals(CheckpointResult.OK, r.passCheckpoint(2));
        assertEquals(ShortcutResult.TAKEN, r.takeShortcut(2, 5));       // skips 3 and 4
        assertEquals(4, r.getLastCheckpointIndex());
        assertTrue(r.getCheckpointsThisLap().containsAll(java.util.Set.of(1, 2, 3, 4)));
        assertEquals(CheckpointResult.ALREADY_PASSED, r.passCheckpoint(3));
        assertEquals(CheckpointResult.OK, r.passCheckpoint(5));
    }

    @Test
    void theFinishNeedsAllCheckpointsAfterAShortcutToo() {
        RacerData r = racer();
        r.passCheckpoint(1);
        r.takeShortcut(1, 4);
        assertFalse(r.hasAllCheckpoints(4));
        r.passCheckpoint(4);
        assertTrue(r.hasAllCheckpoints(4));
    }

    @Test
    void aShortcutOnlyWorksRightAfterItsStartCheckpoint() {
        RacerData r = racer();
        assertEquals(ShortcutResult.WRONG_POSITION, r.takeShortcut(2, 5));     // checkpoint 2 not passed yet
        r.passCheckpoint(1);
        r.passCheckpoint(2);
        r.passCheckpoint(3);
        assertEquals(ShortcutResult.WRONG_POSITION, r.takeShortcut(2, 5));     // already beyond it
        assertEquals(3, r.getLastCheckpointIndex(), "nothing changed");
    }

    @Test
    void aShortcutFromTheStartOfTheLapIsPossible() {
        RacerData r = racer();
        assertEquals(ShortcutResult.TAKEN, r.takeShortcut(0, 3));
        assertEquals(2, r.getLastCheckpointIndex());
        assertEquals(CheckpointResult.OK, r.passCheckpoint(3));
    }

    @Test
    void aGateThatSkipsNothingDoesNothing() {
        RacerData r = racer();
        r.passCheckpoint(1);
        assertEquals(ShortcutResult.NOT_A_SKIP, r.takeShortcut(1, 2));
        assertEquals(ShortcutResult.NOT_A_SKIP, r.takeShortcut(1, 1));
        assertEquals(1, r.getLastCheckpointIndex());
    }

    @Test
    void aNewLapStartsWithoutTheCreditedCheckpoints() {
        RacerData r = racer();
        r.passCheckpoint(1);
        r.takeShortcut(1, 3);
        r.passCheckpoint(3);
        r.completeLap(5000);
        assertEquals(0, r.getLastCheckpointIndex());
        assertTrue(r.getCheckpointsThisLap().isEmpty());
        assertEquals(ShortcutResult.TAKEN, r.takeShortcut(0, 3));
    }
}
