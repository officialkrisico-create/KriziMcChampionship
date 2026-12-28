package nl.kmc.quake.models;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BountyTest {

    @Test
    void aBountyStartsAtTheMinimumStreak() {
        assertFalse(Bounty.active(2, 3));
        assertTrue(Bounty.active(3, 3));
        assertFalse(Bounty.active(10, 0), "a minimum of 0 switches bounties off");
    }

    @Test
    void theRewardGrowsPerKillAboveTheMinimumUpToTheMaximum() {
        assertEquals(0, Bounty.reward(2, 3, 20, 5, 80));
        assertEquals(20, Bounty.reward(3, 3, 20, 5, 80));
        assertEquals(35, Bounty.reward(6, 3, 20, 5, 80));
        assertEquals(80, Bounty.reward(30, 3, 20, 5, 80));
    }

    @Test
    void oddSettingsNeverGiveNegativeOrHugeRewards() {
        assertEquals(0, Bounty.reward(5, 3, -10, -2, 80));
        assertEquals(0, Bounty.reward(5, 3, 20, 5, -1));
        assertEquals(Integer.MAX_VALUE, Bounty.reward(Integer.MAX_VALUE, 1, 0, Integer.MAX_VALUE, Integer.MAX_VALUE));
    }
}
