package nl.kmc.pyropanic;

import nl.kmc.pyropanic.Director.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class PanicTest {

    private static YamlConfiguration yml() { return YamlConfiguration.loadConfiguration(new File("src/main/resources/config.yml")); }
    private static PanicConfig config(String level) { YamlConfiguration y = yml(); y.set("game.difficulty", level); return new PanicConfig(y); }

    @Test void theConfigIsGoodAndUsesEveryPatternAndType() {
        PanicConfig c = config("normal");
        assertEquals(List.of(), c.problems);
        Set<Pattern> p = EnumSet.noneOf(Pattern.class);
        Set<Type> t = EnumSet.noneOf(Type.class);
        for (Template w : c.waves) { p.addAll(w.patterns()); t.add(w.type()); }
        assertEquals(Pattern.values().length, p.size());
        assertEquals(Type.values().length, t.size());
    }

    @Test void patternsAlwaysFitAndNeverHitEverything() {
        Random r = new Random(4);
        for (Pattern p : Pattern.values()) for (int half = 2; half <= 15; half++) for (int i = 0; i < 40; i++) {
            BitSet b = p.make(half, r.nextInt(4), 1, r).tiles;
            assertFalse(b.isEmpty(), p + " " + half);
            BitSet outside = Roof.minus(b, Roof.all(half));
            assertTrue(outside.isEmpty(), p + " " + half);
        }
    }

    @Test void aRingIsRoundAndAFanStartsAtItsLauncher() {
        Pattern.Shape s = Pattern.RING.make(12, 0, 1, new Random(1));
        assertFalse(s.tiles.get(Roof.index((int) s.cx, (int) s.cz)));
        for (int side = 0; side < 4; side++) {
            BitSet b = Pattern.FAN.make(12, side, 1, new Random(1)).tiles;
            double a = Math.PI / 2 * side;
            int near = 0, far = 0;                        // the rows next to the launcher are hit over a smaller width
            for (int k = -12; k <= 12; k++) {
                int nx = (int) Math.round(-Math.sin(a) * 12 + Math.cos(a) * k), nz = (int) Math.round(Math.cos(a) * 12 + Math.sin(a) * k);
                if (b.get(Roof.index(nx, nz)) && Math.abs(k) > 5) near++;
                if (b.get(Roof.index((int) Math.round(Math.sin(a) * 12 + Math.cos(a) * k), (int) Math.round(-Math.cos(a) * 12 + Math.sin(a) * k))) && Math.abs(k) > 5) far++;
            }
            assertTrue(far > near, "side " + side);
        }
    }

    /**
     * Checks the promise again in another way: walks a player from every tile, who starts late, always goes to the best
     * tile, and must live through every wave of a thousand rounds on every level.
     */
    @Test void everyWaveCanBeSurvivedFromEveryTile() {
        java.util.stream.IntStream.range(0, 80).parallel().forEach(run -> {
            String level = List.of("easy", "normal", "hard", "expert").get(run % 4);
            long seed = run / 4;
            PanicConfig c = config(level);
            Director d = new Director(c.settings, c.waves, seed);
            int half = 12;
            for (int n = 1; n <= 14; n++) {
                Round r = d.plan(n, half, Math.max(2, 26 - 2 * n));
                for (Wave w : r.waves()) {
                    assertTrue(walk(w, half, c.settings.fairness()), level + " seed " + seed + " round " + n + " " + w.name());
                    for (Impact i : w.impacts()) assertTrue(i.hit() - i.show() >= c.settings.minWarning());
                }
                half = Math.max(2, half - 1);
            }
        });
    }

    private static boolean walk(Wave w, int half, Fairness.Rules f) {
        TreeMap<Integer, BitSet> hits = new TreeMap<>();
        Map<Integer, Integer> show = new HashMap<>();
        for (Impact i : w.impacts()) { hits.computeIfAbsent(i.hit(), k -> new BitSet()).or(i.tiles()); show.merge(i.hit(), i.show() + i.shape().gust, Math::max); }
        BitSet all = Roof.all(half);
        for (int start = all.nextSetBit(0); start >= 0; start = all.nextSetBit(start + 1)) if (!lives(start, 0, hits, show, all, f, new HashMap<>())) return false;
        return true;
    }

    /** Can somebody on this tile live through everything after this moment? */
    private static boolean lives(int from, int before, TreeMap<Integer, BitSet> hits, Map<Integer, Integer> show, BitSet all, Fairness.Rules f, Map<Long, Boolean> known) {
        var e = hits.higherEntry(before);
        if (e == null) return true;
        Boolean b = known.get(before * 10000L + from);
        if (b != null) return b;
        double reach = Math.max(0, (e.getKey() - Math.max(before, show.get(e.getKey()) + f.reaction())) * f.perTick());
        boolean ok = false;
        for (int to = all.nextSetBit(0); to >= 0 && !ok; to = all.nextSetBit(to + 1))
            if (!e.getValue().get(to) && Math.hypot(Roof.x(to) - Roof.x(from), Roof.z(to) - Roof.z(from)) <= reach) ok = lives(to, e.getKey(), hits, show, all, f, known);
        known.put(before * 10000L + from, ok);
        return ok;
    }

    @Test void midnightStrikesTwelveAndWindAndDarkComeOnce() {
        int good = 0;
        for (long seed = 0; seed < 40; seed++) {
            PanicConfig c = config("normal");
            Director d = new Director(c.settings, c.waves, seed);
            Map<Special, Integer> seen = new HashMap<>();
            for (int n = 1; n <= 7; n++) {
                Round r = d.plan(n, 16 - n, 16);
                if (r.special() != null) seen.merge(r.special(), 1, Integer::sum);
                if (r.special() == Special.MIDNIGHT) { assertEquals(12, r.waves().get(0).impacts().size()); good++; }
                if (r.special() == Special.WIND) for (Wave w : r.waves()) for (Impact i : w.impacts()) { assertNotNull(i.shape().before, w.name()); assertNotEquals(i.shape().before, i.tiles()); }
            }
            assertEquals(1, seen.get(Special.WIND));
            assertEquals(1, seen.get(Special.DARK));
        }
        assertTrue(good >= 38, good + " of 40 midnights");
    }

    @Test void anAttackThatRunsIsWholeAndInOrder() {
        Random r = new Random(9);
        for (Pattern p : Pattern.values()) for (int half = 2; half <= 15; half++) {
            if (!p.runs()) continue;
            Pattern.Shape s = p.make(half, r.nextInt(4), 1, r);
            BitSet all = new BitSet();
            for (Pattern.Shape k : s.parts(8)) { assertFalse(all.intersects(k.tiles)); all.or(k.tiles); assertSame(s, k.whole); }
            assertEquals(s.tiles, all);
            double before = -1;
            for (double[] k : s.path) { if (p != Pattern.CART) assertTrue(k[2] >= before); before = k[2]; }
        }
    }

    @Test void everyNewWaveWorksOnEveryRoofWhereItCanCome() {
        for (String name : List.of("dragon", "screamer", "crackers", "ground-bloom", "long-cracker", "tipping-cart", "team-logo")) {
            PanicConfig c = config("normal");
            Template t = c.waves.stream().filter(w -> w.name().equals(name)).findFirst().orElseThrow();
            StringBuilder b = new StringBuilder(name);
            for (int half = 15; half >= 5; half -= 2) {
                int ok = 0;
                for (int seed = 0; seed < 20; seed++) { Director d = new Director(c.settings, c.waves, seed); if (d.make(t, half, 16, d.warning(16 - half + 1, null)) != null) ok++; }
                b.append("  ").append(half).append(':').append(ok);
                assertTrue(ok >= 12, b.toString());
            }
            System.out.println(b);
        }
    }

    @Test void everyLetterMakesALogoThatIsFairToDodge() {
        for (char c = 'A'; c <= 'Z'; c++) {
            boolean[] m = PyroPanicManager.mask(nl.kmc.kmccore.style.Logo.letter(c, false));
            int n = 0;
            for (boolean b : m) if (b) n++;
            assertTrue(n >= 10 && n <= 29, c + " hits " + n + " of 35");
        }
    }

    @Test void theSameSeedGivesTheSameGameAndOtherSeedsDoNot() {
        assertEquals(story(5), story(5));
        Set<String> all = new HashSet<>();
        for (long s = 0; s < 30; s++) all.add(story(s));
        assertEquals(30, all.size());
    }

    private static String story(long seed) {
        PanicConfig c = config("normal");
        Director d = new Director(c.settings, c.waves, seed);
        StringBuilder b = new StringBuilder();
        for (int n = 1; n <= 12; n++) for (Wave w : d.plan(n, Math.max(2, 13 - n), 16).waves()) { b.append(w.name()); for (Impact i : w.impacts()) b.append(i.pattern()).append(i.tiles().hashCode()); }
        return b.toString();
    }

    @Test void neverTwiceTheSameAndRareIsRareAndFallbackIsRare() {
        int waves = 0, fallback = 0;
        for (long seed = 0; seed < 60; seed++) {
            PanicConfig c = config("normal");
            Set<String> rare = new HashSet<>();
            for (Template t : c.waves) if (t.rare()) rare.add(t.name());
            Director d = new Director(c.settings, c.waves, seed);
            String last = "";
            int lastRare = -9;
            for (int n = 1; n <= 14; n++) for (Wave w : d.plan(n, Math.max(2, 13 - n), 16).waves()) {
                waves++;
                if (w.name().equals("half")) { fallback++; continue; }
                assertNotEquals(last, w.name());
                last = w.name();
                if (rare.contains(w.name())) { assertTrue(n - lastRare >= 5); lastRare = n; }
            }
        }
        assertTrue(fallback < waves / 50, fallback + " of " + waves);
    }

    @Test void itGetsFasterAndAGameTakesTwoToThreeMinutes() {
        PanicConfig c = config("normal");
        Director d = new Director(c.settings, c.waves, 3);
        assertTrue(d.warning(1, null) > d.warning(6, null) && d.warning(6, null) > d.warning(12, null));
        assertEquals(c.settings.minWarning(), d.warning(60, null));
        YamlConfiguration y = yml();
        int ticks = 40;
        for (int n = 1; n <= 11; n++) {                                      // until the roof is as small as it gets
            for (Wave w : d.plan(n, 13 - n, 16).waves()) ticks += w.length() + c.settings.rest();
            ticks += y.getInt("roof.shrink-warning") + c.settings.rest();
        }
        assertTrue(ticks / 20 > 95 && ticks / 20 < 180, ticks / 20 + " s");
        System.out.println("a full game until the smallest roof: " + ticks / 20 + " s");
    }

    @Test void anUnfairWaveIsRefused() {
        PanicConfig c = config("normal");
        Pattern.Shape s = new Pattern.Shape(12, 0);
        for (int x = -12; x <= 9; x++) for (int z = -12; z <= 12; z++) s.tile(x, z);
        assertFalse(Fairness.fair(List.of(new Impact(0, 40, Pattern.CURTAIN, s, false)), 12, 2, c.settings.fairness()));
        assertFalse(Fairness.fair(List.of(new Impact(0, 40, Pattern.CURTAIN, s, true)), 12, 2, c.settings.fairness()));
        assertFalse(Fairness.fair(List.of(new Impact(0, 400, Pattern.CURTAIN, s, false)), 12, 2, c.settings.fairness()), "only 12% is safe");
        Pattern.Shape most = new Pattern.Shape(2, 0);
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 1; z++) most.tile(x, z);
        assertTrue(Fairness.fair(List.of(new Impact(0, 60, Pattern.CURTAIN, most, false)), 2, 2, c.settings.fairness()));
        assertFalse(Fairness.fair(List.of(new Impact(0, 60, Pattern.CURTAIN, most, false)), 2, 32, c.settings.fairness()), "no room for 32");
    }
}
