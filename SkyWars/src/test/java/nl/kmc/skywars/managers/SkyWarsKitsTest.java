package nl.kmc.skywars.managers;

import nl.kmc.skywars.managers.SkyWarsKits.Kit;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SkyWarsKitsTest {

    @Test
    void kitsParseByIdIgnoringCase() {
        assertEquals(Kit.ARCHER, Kit.parse(" Archer "));
        assertNull(Kit.parse("wizard"));
        assertNull(Kit.parse(null));
    }

    @Test
    void aRandomKitComesFromTheEnabledOnes() {
        Random r = new Random(1);
        Set<Kit> seen = new HashSet<>();
        for (int i = 0; i < 100; i++) seen.add(SkyWarsKits.randomKit(List.of("knight", "scout", "nonsense"), r));
        assertEquals(Set.of(Kit.KNIGHT, Kit.SCOUT), seen);
    }

    @Test
    void noEnabledKitMeansNoRandomKit() {
        assertNull(SkyWarsKits.randomKit(List.of(), new Random(1)));
        assertNull(SkyWarsKits.randomKit(List.of("nonsense"), new Random(1)));
    }
}
