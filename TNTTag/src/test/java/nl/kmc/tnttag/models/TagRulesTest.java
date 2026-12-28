package nl.kmc.tnttag.models;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static nl.kmc.tnttag.models.TagRules.Result.*;
import static org.junit.jupiter.api.Assertions.*;

class TagRulesTest {

    private static PlayerState p(String n) { return new PlayerState(UUID.randomUUID(), n); }

    @Test
    void theBombCannotComeStraightBack() {
        PlayerState a = p("a"), b = p("b"), c = p("c");
        a.receiveBomb(0);
        assertEquals(HOLD, TagRules.check(a, b, 10, 20));
        assertEquals(OK, TagRules.check(a, b, 20, 20));
        a.passBomb(20, 80);
        b.receiveBomb(20);
        assertEquals(IMMUNE, TagRules.check(b, a, 99, 20));
        assertEquals(OK, TagRules.check(b, c, 99, 20), "somebody else can get it");
        assertEquals(OK, TagRules.check(b, a, 100, 20));
        assertEquals(INVALID, TagRules.check(a, c, 100, 20), "a no longer holds it");
    }

    @Test
    void deadPlayersHoldersAndShields() {
        PlayerState a = p("a"), b = p("b"), c = p("c");
        a.receiveBomb(0);
        b.receiveBomb(0);
        assertEquals(INVALID, TagRules.check(a, b, 50, 20));
        assertEquals(INVALID, TagRules.check(a, a, 50, 20));
        c.setShielded(true);
        assertEquals(SHIELD, TagRules.check(a, c, 50, 20));
        c.eliminate(1);
        assertEquals(INVALID, TagRules.check(a, c, 50, 20));
    }

    @Test
    void protectionIsNeverMoreThanHalfOfWhatIsLeft() {
        assertEquals(80, TagRules.immunityTicks(4, 30));
        assertEquals(80, TagRules.immunityTicks(4, 8));
        assertEquals(20, TagRules.immunityTicks(4, 2));
        assertEquals(0, TagRules.immunityTicks(4, 0));
    }

    @Test
    void clutchPaysOncePerRound() {
        assertEquals(0, TagRules.clutchBonus(4, 3, 10, 25));
        assertEquals(10, TagRules.clutchBonus(3, 3, 10, 25));
        assertEquals(25, TagRules.clutchBonus(1, 3, 10, 25));
        PlayerState a = p("a");
        assertTrue(a.payClutch());
        assertFalse(a.payClutch());
        a.newRound();
        assertTrue(a.payClutch());
    }

    @Test
    void theClosestOneIsTagged() {
        assertEquals(1.0, TagRules.nearest(List.of(1.5, 1.0, 1.2, 3.0), d -> d, 1.6));
        assertNull(TagRules.nearest(List.of(2.0), d -> d, 1.6));
    }
}
