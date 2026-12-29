package nl.kmc.chaos;

import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ChaosTest {

    // ── Rules ──

    @Test void rulesOfOneCycleAlwaysGoTogether() {
        Set<Rule> seen = EnumSet.noneOf(Rule.class);
        for (int seed = 0; seed < 400; seed++) {
            RulePicker p = new RulePicker(new Random(seed), List.of());
            for (int i = 0; i < 20; i++) {
                int phase = 1 + i / 5, n = Math.min(3, phase);
                List<RulePicker.Pick> l = p.pick(n, phase, List.of());
                assertEquals(n, l.size());
                for (int a = 0; a < n; a++) {
                    seen.add(l.get(a).rule());
                    if (l.get(a).secret()) seen.add(Rule.SECRET);
                    assertTrue(l.get(a).rule().from <= phase);
                    for (int b = a + 1; b < n; b++) assertTrue(l.get(a).rule().fitsWith(l.get(b).rule()), l + "");
                }
                assertTrue(l.stream().filter(RulePicker.Pick::secret).count() <= 1);
            }
        }
        assertEquals(EnumSet.allOf(Rule.class), seen);                       // every rule really comes by
    }

    @Test void impossiblePairsAreKeptApart() {
        Rule[][] never = {{Rule.NO_JUMP, Rule.ARMS}, {Rule.NO_JUMP, Rule.BOUNCY}, {Rule.HEAVY, Rule.ARMS}, {Rule.TINY, Rule.GIANT}, {Rule.LOW_GRAVITY, Rule.HEAVY},
                {Rule.REVERSED, Rule.ICE}, {Rule.SAFE_COLOR, Rule.REVERSED}, {Rule.SAFE_COLOR, Rule.SWAP}, {Rule.SAFE_COLOR, Rule.WIND}, {Rule.APART, Rule.CHAINED}, {Rule.LIAR, Rule.METEORS}, {Rule.SAFE_COLOR, Rule.EYE}, {Rule.HOLE, Rule.SWAP}, {Rule.BLACK_HOLE, Rule.ICE}};
        for (Rule[] r : never) { assertFalse(r[0].fitsWith(r[1]), r[0] + "+" + r[1]); assertFalse(r[1].fitsWith(r[0])); }
        assertTrue(Rule.LOW_GRAVITY.fitsWith(Rule.WIND));
    }

    @Test void theSameRuleDoesNotComeBackSoon() {
        RulePicker p = new RulePicker(new Random(1), List.of());
        Rule last = null;
        for (int i = 0; i < 300; i++) { Rule r = p.pick(1, 3, List.of()).get(0).rule(); assertNotEquals(last, r); last = r; }
    }

    @Test void aVoteComesFirstUnlessItDoesNotFit() {
        RulePicker p = new RulePicker(new Random(2), List.of());
        List<RulePicker.Pick> l = p.pick(2, 3, List.of(Rule.WIND, Rule.MAGNET));
        assertEquals(Rule.WIND, l.get(0).rule());
        assertNotEquals(Rule.MAGNET, l.get(1).rule());
        assertEquals(3, new HashSet<>(p.options(3, 2)).size());
    }

    @Test void aShortListOfRulesStillWorks() {
        RulePicker p = new RulePicker(new Random(3), List.of(Rule.WIND, Rule.ICE));
        for (int i = 0; i < 20; i++) assertFalse(p.pick(3, 3, List.of()).isEmpty());
    }

    // ── The floor ──

    @Test void theWholeFloorIsSolidAndNothingOutsideIt() {
        Disc d = new Disc(16);
        d.angle[1] = 1; d.angle[2] = 4; d.angle[3] = -2;
        for (double x = -20; x <= 20; x += 0.5) for (double z = -20; z <= 20; z += 0.5) assertEquals(Math.hypot(x, z) < 16, d.solid(x, z));
    }

    @Test void aHoleTurnsWithTheFloor() {
        Disc d = new Disc(16);
        for (int i = 0; i <= 3; i++) d.wanted[i] = d.speed[i] = 0.01;
        int t = Disc.tile(3, 0);
        d.open(t);
        for (int i = 0; i < 700; i++) {
            d.tick();
            double a = d.tileAngle(t), m = d.middle(t);
            assertFalse(d.solid(Math.cos(a) * m, Math.sin(a) * m));
            assertTrue(d.solid(Math.cos(a + 1) * m, Math.sin(a + 1) * m));
        }
        d.close(t);
        assertFalse(d.holds(t));                                             // first it has to come up
        for (int i = 0; i < Disc.FALL; i++) d.tick();
        assertTrue(d.holds(t));
        assertEquals(0, d.gone(t, 0));
    }

    @Test void aLostRingNeverComesBack() {
        Disc d = new Disc(16);
        d.loseRing();
        d.closeAll();
        for (int i = 0; i < 50; i++) d.tick();
        assertEquals(12, d.reach());
        assertFalse(d.solid(14, 0));
        assertTrue(d.solid(11, 0));
        d.loseRing(); d.loseRing(); d.loseRing();
        assertEquals(8, d.reach());                                          // there is always something to stand on
    }

    @Test void aSlidingTileLeavesAGapAndReachesFurther() {
        Disc d = new Disc(16);
        d.slide[Disc.tile(3, 0)] = 3;
        double a = Math.PI / 16;
        assertFalse(d.solid(Math.cos(a) * 13, Math.sin(a) * 13));
        assertTrue(d.solid(Math.cos(a) * 18, Math.sin(a) * 18));
    }

    @Test void theSafeColourIsAlwaysWithinReach() {
        for (int rings = 1; rings <= 3; rings++) for (int c = 0; c < 4; c++) for (int t = 0; t < 1 + rings * 16; t++) {
            Disc d = new Disc(16);
            double r = d.middle(t), a = d.tileAngle(t), best = 99;
            for (int k = 1; k < 1 + rings * 16; k++) if (Laws.colour(k) == c)
                best = Math.min(best, Math.hypot(Math.cos(a) * r - Math.cos(d.tileAngle(k)) * d.middle(k), Math.sin(a) * r - Math.sin(d.tileAngle(k)) * d.middle(k)));
            assertTrue(best / 0.216 + 15 < Laws.COLOUR_TIME, "tile " + t + " colour " + c + ": " + best);
        }
    }

    @Test void trapdoorsNeverOpenNextToEachOther() {
        for (int seed = 0; seed < 300; seed++) for (int rings = 1; rings <= 3; rings++) {
            Set<Integer> l = Laws.trapdoors(new Random(seed), rings);
            assertTrue(l.size() >= 2 && l.size() <= rings * 16 / 3);
            for (int t : l) { assertTrue(Disc.ring(t) >= 1 && Disc.ring(t) <= rings); assertFalse(l.contains(Disc.tile(Disc.ring(t), Disc.sector(t) + 1))); }
        }
    }

    // ── Movement: a copy of what the client does with a push ──

    private static double[] client(double pushX, double walkX, double friction, int ticks) {
        double v = 0, x = 0, last = 0;
        for (int i = 0; i < ticks; i++) { v += pushX + walkX; x += v; last = v; v *= friction; }
        return new double[]{x, last};
    }

    @Test void theFloorCarriesYouAtItsOwnSpeed() {
        for (double f : new double[]{Steps.GROUND, Steps.ICE, Steps.AIR}) assertEquals(0.126, client(Steps.keep(0.126, f), 0, f, 200)[1], 1e-6);
    }

    @Test void walkingOnTheTurningFloorStaysTheSame() {
        double walk = Steps.walk(1, 0, 0, 0.1, true, false, false, false)[1];
        double alone = client(0, walk, Steps.GROUND, 200)[1];
        assertEquals(0.216, alone, 0.001);                                   // the known walking speed
        assertEquals(alone + 0.126, client(Steps.keep(0.126, Steps.GROUND), walk, Steps.GROUND, 200)[1], 1e-6);
    }

    @Test void reversedMeansJustAsFastTheOtherWay() {
        double walk = Steps.walk(1, 0, 0, 0.13, true, false, true, false)[1];
        assertEquals(-client(0, walk, Steps.GROUND, 100)[0], client(-2 * walk, walk, Steps.GROUND, 100)[0], 1e-9);
    }

    @Test void theKeysPointWhereYouLook() {
        double[] south = Steps.walk(1, 0, 0, 0.1, true, false, false, false), west = Steps.walk(1, 0, 90, 0.1, true, false, false, false), left = Steps.walk(0, 1, 0, 0.1, true, false, false, false);
        assertTrue(south[1] > 0.09 && Math.abs(south[0]) < 1e-9);
        assertTrue(west[0] < -0.09 && Math.abs(west[1]) < 1e-9);
        assertTrue(left[0] > 0.09);                                          // looking south, left is east
        double[] both = Steps.walk(1, 1, 30, 0.1, true, false, false, false);
        assertEquals(0.1, Math.hypot(both[0], both[1]), 1e-9);
    }
}
