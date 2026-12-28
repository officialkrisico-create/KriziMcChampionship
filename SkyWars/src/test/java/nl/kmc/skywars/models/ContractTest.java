package nl.kmc.skywars.models;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ContractTest {

    @Test
    void teamsFinishInOrderAndOnlyOnce() {
        Contract c = new Contract(Contract.Type.KILL, 2, 60);
        assertEquals(0, c.step("red", null));
        assertEquals(0, c.step("blue", null));
        assertEquals(1, c.step("blue", null));
        assertEquals(0, c.step("blue", null), "no second reward");
        assertEquals(2, c.step("red", null));
        assertEquals(2, c.progress("blue"));
    }

    @Test
    void theSameChestCountsOncePerTeam() {
        Contract c = new Contract(Contract.Type.LOOT, 2, 60);
        c.step("red", "1,2,3");
        assertEquals(0, c.step("red", "1,2,3"));
        assertEquals(1, c.progress("red"));
        c.step("blue", "1,2,3");
        assertEquals(1, c.progress("blue"));
        assertEquals(1, c.step("red", "4,5,6"));
    }

    @Test
    void nothingCountsAfterTheTime() {
        Contract c = new Contract(Contract.Type.BUILD, 1, 2);
        assertTrue(c.second());
        assertFalse(c.second());
        assertEquals(0, c.step("red", null));
    }
}
