package nl.kmc.bingo;

import nl.kmc.bingo.lands.*;
import nl.kmc.bingo.models.BingoCard;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class LandMapTest {

    @Test void thereIsALandForEverySquare() {
        assertEquals(BingoCard.TOTAL, Land.values().length);
        Set<String> items = new HashSet<>();
        for (Land l : Land.values()) for (Land.Find f : l.finds) {
            assertNotNull(Material.matchMaterial(f.item()), f.item());
            assertTrue(items.add(f.item()), f.item() + " belongs to one land only");
            assertTrue(f.amount() <= 64);
            for (String b : f.from()) assertNotNull(Material.matchMaterial(b), b);
        }
    }

    /** Eight teams must be able to collect every item that can be on the card, whatever the seed. */
    @Test void everythingOnTheCardCanBeFound() {
        for (long seed = 1; seed <= 4; seed++) {
            LandMap m = new LandMap(seed * 7919);
            Set<Land> seen = new HashSet<>();
            Map<String, Integer> there = new HashMap<>();
            for (int x = -Canvas.HALF; x < Canvas.HALF; x++) for (int z = -Canvas.HALF; z < Canvas.HALF; z++) {
                int s = LandMap.squareAt(x, z);
                for (int y = LandMap.GROUND - 6; y < LandMap.CAMP - 13; y++) {
                    var f = m.world.empty(x, y, z) ? null : m.land(s).findFrom(m.world.kind(x, y, z));
                    if (f != null) there.merge(f.item(), 1, Integer::sum);
                }
            }
            for (int i = 0; i < 25; i++) {
                assertTrue(seen.add(m.land(i)));
                for (var f : m.land(i).finds) assertTrue(there.getOrDefault(f.item(), 0) >= f.amount() * 2, "seed " + seed + " " + f.item() + ": " + there.get(f.item()));
            }
        }
    }

    @Test void youLandOnAFreeSpot() {
        LandMap m = new LandMap(42);
        for (int i = 0; i < 25; i++) for (int[] p : new int[][]{LandMap.landing(i), LandMap.pad(i)}) {
            assertEquals(i, LandMap.squareAt(p[0], p[1]));
            assertFalse(m.world.empty(p[0], LandMap.GROUND, p[1]));
            for (int y = 1; y < 20; y++) assertTrue(m.world.empty(p[0], LandMap.GROUND + y, p[1]), m.land(i) + " +" + y);
        }
    }

    @Test void theMapInTheCampLiesLikeTheCard() {
        LandMap m = new LandMap(5);
        for (int i = 0; i < 25; i++) {
            int[] p = LandMap.plate(i);
            assertEquals(i, LandMap.plateAt(p[0] + 0.5, p[1] + 0.5));
            assertEquals(Integer.signum(LandMap.centerX(i)), Integer.signum(p[0]));
            assertEquals(Integer.signum(LandMap.centerZ(i)), Integer.signum(p[1]));
            assertFalse(m.world.empty(p[0], LandMap.CAMP - 1, p[1]));
            assertTrue(m.world.empty(p[0], LandMap.CAMP, p[1]));
        }
        assertEquals(-1, LandMap.plateAt(2.5, 0.5));
        assertEquals(-1, LandMap.squareAt(200, 0));
    }

    @Test void theSameSeedGivesTheSameWorld() {
        LandMap a = new LandMap(9), b = new LandMap(9);
        for (int x = -80; x < 80; x += 3) for (int z = -80; z < 80; z += 3) for (int y = 60; y < 90; y += 2) assertEquals(a.world.get(x, y, z), b.world.get(x, y, z));
        assertEquals(25, a.card(new Random(1)).size());
    }

    @Test void linesOfTheCard() {
        Set<Set<Integer>> all = new HashSet<>();
        for (int l = 0; l < BingoCard.LINE_COUNT; l++) { Set<Integer> s = new HashSet<>(); for (int i : BingoCard.lineIndices(l)) s.add(i); assertEquals(5, s.size()); all.add(s); }
        assertEquals(12, all.size());
    }
}
