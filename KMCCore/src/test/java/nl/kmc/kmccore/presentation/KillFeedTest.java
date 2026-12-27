package nl.kmc.kmccore.presentation;

import nl.kmc.kmccore.presentation.KillFeed.Streaks;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class KillFeedTest {

    private static final UUID A = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID B = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final UUID C = UUID.fromString("00000000-0000-0000-0000-00000000000c");

    @Test
    void aStreakGrowsWithEveryKillAndEndsWhenTheKillerDies() {
        Streaks s = new Streaks();
        assertEquals(1, s.onKill(A, B));
        assertEquals(2, s.onKill(A, C));
        assertEquals(3, s.onKill(A, B));
        assertEquals(3, s.of(A));
        s.onKill(B, A);                          // A is killed
        assertEquals(0, s.of(A));
        assertEquals(1, s.of(B));
    }

    @Test
    void anEnvironmentDeathOnlyEndsTheVictimsStreak() {
        Streaks s = new Streaks();
        s.onKill(A, B);
        assertEquals(0, s.onKill(null, A));
        assertEquals(0, s.of(A));
    }

    @Test
    void killingYourselfIsNoStreak() {
        Streaks s = new Streaks();
        s.onKill(A, B);
        assertEquals(0, s.onKill(A, A));
        assertEquals(0, s.of(A));
    }

    @Test
    void milestonesAreThe_ListedOnesAndEveryFiveAfterTheLast() {
        List<Integer> m = List.of(3, 5, 7, 10);
        assertFalse(KillFeed.isMilestone(1, m));
        assertFalse(KillFeed.isMilestone(2, m));
        assertTrue(KillFeed.isMilestone(3, m));
        assertFalse(KillFeed.isMilestone(4, m));
        assertTrue(KillFeed.isMilestone(7, m));
        assertTrue(KillFeed.isMilestone(10, m));
        assertFalse(KillFeed.isMilestone(12, m));
        assertTrue(KillFeed.isMilestone(15, m));
        assertTrue(KillFeed.isMilestone(20, m));
    }

    @Test
    void clearForgetsEverything() {
        Streaks s = new Streaks();
        s.onKill(A, B);
        s.clear();
        assertEquals(0, s.of(A));
    }
}
