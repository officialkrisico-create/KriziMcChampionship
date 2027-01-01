package nl.kmc.tnttag.models;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BombTest {

    private static PlayerState player(String n) { return new PlayerState(UUID.randomUUID(), n); }

    @Test
    void oneOfTheThreeWiresIsWrong() {
        for (int wrong = 0; wrong < 3; wrong++) {
            WireBox b = new WireBox(UUID.randomUUID(), wrong);
            int good = 0, bad = 0;
            for (int s = -999; s < 90; s++) { if (b.cut(s) > 0) good++; if (b.cut(s) < 0) bad++; }
            assertEquals(2, good);
            assertEquals(1, bad);
        }
    }

    @Test
    void theHeartBeatsFasterWhenTheBombIsCloser() {
        int last = 1;
        for (double d = 0; d < 20; d += 0.5) { int b = TagRules.heartbeat(d); assertTrue(b >= last); assertEquals(0, b % 2, "the game counts in steps of two"); last = b; }
        assertEquals(0, TagRules.heartbeat(20));
        assertEquals(0, TagRules.heartbeat(Double.MAX_VALUE));
    }

    @Test
    void aFakeBombIsOnlyFakeWhileSomebodyHoldsIt() {
        PlayerState a = player("a");
        a.setFake(true);
        assertFalse(a.isFake());
        a.receiveBomb(10);
        assertTrue(a.isFake());
        a.newRound();
        a.receiveBomb(20);
        assertFalse(a.isFake(), "a new round starts with real bombs");
    }

    @Test
    void whoIsDefusedCannotGetABombForAWhile() {
        PlayerState a = player("a"), b = player("b");
        a.receiveBomb(0);
        b.receiveBomb(0);
        a.defuse(120);
        assertFalse(a.isIt());
        assertEquals(TagRules.Result.IMMUNE, TagRules.check(b, a, 100, 20));
        assertEquals(TagRules.Result.OK, TagRules.check(b, a, 120, 20));
    }
}
