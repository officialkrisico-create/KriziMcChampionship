package nl.kmc.bomberman;

import nl.kmc.bomberman.BombGrid.Cell;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class BombGridTest {

    private static BombGrid open(int w, int d) { return BombGrid.generate(w, d, 0, List.of(), new Random(1)); }

    private static boolean has(List<int[]> cells, int x, int z) {
        for (int[] c : cells) if (c[0] == x && c[1] == z) return true;
        return false;
    }

    @Test
    void theSizeIsMadeOddAndAtLeastFive() {
        BombGrid g = BombGrid.generate(14, 12, 0.5, List.of(), new Random(1));
        assertEquals(13, g.width());
        assertEquals(11, g.depth());
        assertEquals(5, BombGrid.generate(2, 2, 0, List.of(), new Random(1)).width());
    }

    @Test
    void pillarsStandOnTheOddOddCellsOnly() {
        BombGrid g = BombGrid.generate(15, 13, 0.6, List.of(), new Random(2));
        for (int x = 0; x < g.width(); x++)
            for (int z = 0; z < g.depth(); z++)
                assertEquals(x % 2 == 1 && z % 2 == 1, g.at(x, z) == Cell.PILLAR, x + "," + z);
    }

    @Test
    void theSpawnCornersAreKeptFreeOfCrates() {
        BombGrid probe = open(15, 13);
        List<int[]> spawns = probe.spawnCells(8);
        for (int seed = 0; seed < 30; seed++) {
            BombGrid g = BombGrid.generate(15, 13, 1.0, spawns, new Random(seed));
            for (int[] s : spawns) {
                assertEquals(Cell.EMPTY, g.at(s[0], s[1]), "the spawn itself");
                if (g.inside(s[0] + 1, s[1])) assertNotEquals(Cell.CRATE, g.at(s[0] + 1, s[1]));
                if (g.inside(s[0] - 1, s[1])) assertNotEquals(Cell.CRATE, g.at(s[0] - 1, s[1]));
                if (g.inside(s[0], s[1] + 1)) assertNotEquals(Cell.CRATE, g.at(s[0], s[1] + 1));
                if (g.inside(s[0], s[1] - 1)) assertNotEquals(Cell.CRATE, g.at(s[0], s[1] - 1));
            }
        }
    }

    @Test
    void spawnCellsAreDistinctEvenCellsStartingInTheCorners() {
        BombGrid g = open(15, 13);
        List<int[]> s = g.spawnCells(8);
        assertEquals(8, s.size());
        assertTrue(has(s, 0, 0) && has(s, 14, 12) && has(s, 14, 0) && has(s, 0, 12));
        for (int i = 0; i < s.size(); i++) {
            assertEquals(0, s.get(i)[0] % 2);
            assertEquals(0, s.get(i)[1] % 2);
            for (int j = i + 1; j < s.size(); j++) assertFalse(s.get(i)[0] == s.get(j)[0] && s.get(i)[1] == s.get(j)[1]);
        }
        assertEquals(2, g.spawnCells(2).size());
        List<int[]> many = g.spawnCells(30);
        assertEquals(30, many.size(), "more players than preferred spots: the other even cells are used");
        for (int i = 0; i < many.size(); i++) for (int j = i + 1; j < many.size(); j++) assertFalse(many.get(i)[0] == many.get(j)[0] && many.get(i)[1] == many.get(j)[1]);
    }

    @Test
    void aBlastGoesInACrossAndStopsAtPillars() {
        BombGrid g = open(11, 11);
        var b = g.blast(0, 0, 3);              // the corner: only right and down are inside
        assertTrue(has(b.flames(), 0, 0) && has(b.flames(), 3, 0) && has(b.flames(), 0, 3));
        assertFalse(has(b.flames(), 4, 0));
        assertEquals(7, b.flames().size());
        var mid = g.blast(2, 1, 5);            // (2,1) lies between the pillars (1,1) and (3,1)
        assertFalse(has(mid.flames(), 1, 1), "the pillar at (1,1) stops the flame");
        assertFalse(has(mid.flames(), 3, 1), "the pillar at (3,1) stops the flame");
        assertTrue(has(mid.flames(), 2, 0) && has(mid.flames(), 2, 2) && has(mid.flames(), 2, 5));
    }

    @Test
    void aCrateStopsTheFlameButIsDestroyed() {
        BombGrid g = BombGrid.generate(11, 11, 1.0, List.of(), new Random(3));
        // cell (2,0) is a crate (even/even is never a pillar and the chance is 1)
        var b = g.blast(0, 0, 4);
        assertTrue(has(b.flames(), 1, 0), "the cell next to the bomb is a crate and burns");
        assertEquals(2, b.crates().size());
        assertFalse(has(b.flames(), 2, 0), "behind the crate nothing burns");
        g.apply(b);
        assertEquals(Cell.EMPTY, g.at(1, 0));
        assertEquals(Cell.EMPTY, g.at(0, 1));
    }

    @Test
    void blastingDoesNotChangeTheGridUntilItIsApplied() {
        BombGrid g = BombGrid.generate(9, 9, 1.0, List.of(), new Random(4));
        int before = g.count(Cell.CRATE);
        var b = g.blast(0, 0, 3);
        assertEquals(before, g.count(Cell.CRATE));
        g.apply(b);
        assertEquals(before - b.crates().size(), g.count(Cell.CRATE));
    }

    @Test
    void outsideTheFieldCountsAsAPillar() {
        BombGrid g = open(7, 7);
        assertEquals(Cell.PILLAR, g.at(-1, 0));
        assertEquals(Cell.PILLAR, g.at(7, 3));
    }

    @Test
    void powerupsRollWithTheGivenChanceFromTheEnabledKinds() {
        Random r = new Random(5);
        assertNull(BombGrid.rollPowerup(0, List.of("bomb_up"), r));
        assertNull(BombGrid.rollPowerup(1, List.of(), r));
        assertNull(BombGrid.rollPowerup(1, List.of("nonsense"), r));
        for (int i = 0; i < 100; i++) assertEquals(BombGrid.Powerup.FIRE_UP, BombGrid.rollPowerup(1, List.of("fire_up", "nope"), r));
        int hits = 0;
        for (int i = 0; i < 2000; i++) if (BombGrid.rollPowerup(0.3, List.of("speed_up"), r) != null) hits++;
        assertTrue(hits > 450 && hits < 750, "hits " + hits);
    }

    @Test
    void aPiercingBlastDestroysCratesAndKeepsGoing() {
        BombGrid g = BombGrid.generate(11, 11, 1.0, List.of(), new java.util.Random(7));
        var normal = g.blast(0, 0, 4, false);
        var pierce = g.blast(0, 0, 4, true);
        assertEquals(2, normal.crates().size(), "a normal blast stops at the first crate in each direction");
        assertTrue(pierce.crates().size() > normal.crates().size());
        assertTrue(has(pierce.flames(), 2, 0), "the flame goes on behind the first crate");
        assertFalse(has(normal.flames(), 2, 0));
        assertFalse(has(pierce.flames(), 5, 0), "the range still holds");
    }

    @Test
    void shieldAndPierceAreRollablePowerups() {
        java.util.Random r = new java.util.Random(1);
        assertEquals(BombGrid.Powerup.SHIELD, BombGrid.rollPowerup(1, List.of("shield"), r));
        assertEquals(BombGrid.Powerup.PIERCE, BombGrid.rollPowerup(1, List.of("pierce"), r));
    }

    @Test
    void aCrateWithoutPowerupsForAWhileAlwaysDropsOne() {
        assertEquals(0.4, BombGrid.chanceWithPity(0.4, 0, 4), 1e-9);
        assertEquals(0.4, BombGrid.chanceWithPity(0.4, 3, 4), 1e-9);
        assertEquals(1.0, BombGrid.chanceWithPity(0.4, 4, 4), 1e-9);
        assertEquals(0.4, BombGrid.chanceWithPity(0.4, 99, 0), 1e-9, "pity off");
        assertEquals(1.0, BombGrid.chanceWithPity(7, 0, 0), 1e-9);
    }

    @Test
    void weightedRollsFavourBombAndFireUpgrades() {
        java.util.Random r = new java.util.Random(11);
        java.util.Map<BombGrid.Powerup, Integer> seen = new java.util.EnumMap<>(BombGrid.Powerup.class);
        for (int i = 0; i < 9000; i++) seen.merge(BombGrid.rollWeighted(1.0, null, r), 1, Integer::sum);
        assertEquals(5, seen.size(), "every kind appears with the default weights");
        assertTrue(seen.get(BombGrid.Powerup.BOMB_UP) > seen.get(BombGrid.Powerup.SHIELD) * 2);
        assertTrue(seen.get(BombGrid.Powerup.FIRE_UP) > seen.get(BombGrid.Powerup.PIERCE) * 2);
    }

    @Test
    void aConfigWithoutUsableKindsStillGivesPowerups() {
        java.util.Random r = new java.util.Random(2);
        assertNotNull(BombGrid.rollWeighted(1.0, java.util.Map.of(), r));
        assertNotNull(BombGrid.rollWeighted(1.0, java.util.Map.of("nonsense", 5, "shield", 0), r));
        assertEquals(BombGrid.Powerup.SHIELD, BombGrid.rollWeighted(1.0, java.util.Map.of("shield", 1), r));
        assertNull(BombGrid.rollWeighted(0, null, r));
    }
}
