package nl.kmc.dungeon;

import nl.kmc.dungeon.Relics.Relic;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RelicsTest {

    @Test
    void anOfferHasDifferentRelicsTheTeamDoesNotHave() {
        Random rnd = new Random(5);
        Set<Relic> owned = EnumSet.of(Relic.THICK_SKIN, Relic.FEATHER);
        for (int i = 0; i < 50; i++) {
            List<Relic> o = Relics.offer(owned, 3, rnd);
            assertEquals(3, o.size());
            assertEquals(3, new HashSet<>(o).size());
            for (Relic r : o) assertFalse(owned.contains(r));
        }
    }

    @Test
    void theOfferShrinksWhenFewRelicsAreLeft() {
        Set<Relic> owned = EnumSet.allOf(Relic.class);
        assertTrue(Relics.offer(owned, 3, new Random(1)).isEmpty());
        owned.remove(Relic.LUCKY_COIN);
        assertEquals(List.of(Relic.LUCKY_COIN), Relics.offer(owned, 3, new Random(1)));
        assertTrue(Relics.offer(EnumSet.noneOf(Relic.class), 0, new Random(1)).isEmpty());
    }

    @Test
    void everyRelicIsOfferedSometime() {
        Random rnd = new Random(9);
        Set<Relic> seen = EnumSet.noneOf(Relic.class);
        for (int i = 0; i < 200; i++) seen.addAll(Relics.offer(EnumSet.noneOf(Relic.class), 3, rnd));
        assertEquals(EnumSet.allOf(Relic.class), seen);
    }

    @Test
    void relicsAreOfferedFromTheSecondDraftOn() {
        assertFalse(Relics.offersAt(1, 2));
        assertTrue(Relics.offersAt(2, 2));
        assertFalse(Relics.offersAt(2, 3));
        assertFalse(Relics.offersAt(1, 0), "never before a room has been cleared");
        assertTrue(Relics.offersAt(5, 1));
    }

    @Test
    void theFactorsOnlyApplyWithTheirRelic() {
        Set<Relic> none = EnumSet.noneOf(Relic.class);
        assertEquals(1.0, Relics.damageFactor(none), 1e-9);
        assertEquals(1.0, Relics.rewardFactor(none), 1e-9);
        assertEquals(1.0, Relics.timeFactor(none), 1e-9);
        assertEquals(1.0, Relics.fallFactor(none), 1e-9);
        assertEquals(1.0, Relics.coinFactor(none), 1e-9);
        Set<Relic> all = EnumSet.allOf(Relic.class);
        assertEquals(0.85, Relics.damageFactor(all), 1e-9);
        assertEquals(1.15, Relics.rewardFactor(all), 1e-9);
        assertEquals(1.2, Relics.timeFactor(all), 1e-9);
        assertEquals(0.5, Relics.fallFactor(all), 1e-9);
        assertEquals(2.0, Relics.coinFactor(all), 1e-9);
    }

    @Test
    void takingARelicGivesItsOneTimeBonus() {
        assertEquals(1, Relics.extraRevives(Relic.SECOND_WIND));
        assertEquals(0, Relics.extraRevives(Relic.IRON_HEART));
        assertEquals(25, Relics.extraHealth(Relic.IRON_HEART), 1e-9);
        assertEquals(0, Relics.extraHealth(Relic.FEATHER), 1e-9);
    }

    @Test
    void idsParseAndPrettyPrint() {
        assertEquals(Relic.GREEDY_HANDS, Relic.parse(" Greedy_Hands "));
        assertNull(Relic.parse("nope"));
        assertEquals("Iron Heart", Relics.pretty(Relic.IRON_HEART));
        assertEquals("Hourglass", Relics.pretty(Relic.HOURGLASS));
    }
}
