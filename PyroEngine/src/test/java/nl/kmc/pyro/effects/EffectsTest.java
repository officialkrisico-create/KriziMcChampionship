package nl.kmc.pyro.effects;

import nl.kmc.pyro.engine.*;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class EffectsTest {

    private static final EffectLibrary LIB = Make.library();
    private static Budget wide() { return new Budget(100000, 1, 100000); }
    private static Recorder play(String id, Object... kv) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return Recorder.play(LIB, LIB.get(id), m, wide(), 5);
    }

    /** The complete list of the assignment. */
    private static final String ALL = "peony chrysanthemum dahlia pistil diadem spider crown half ghost willow kamuro brocade brocade-crown palm coconut horsetail waterfall falling-leaves time-rain drizzle "
            + "crossette flying-fish tourbillon farfalle serpent go-getter bee whirlwind strobe glitter blink firefly flash ring double-ring heart smiley star saturn bowtie butterfly clover cube cylinder "
            + "comet mine fountain gerb lancework catherine-wheel girandola aquacarpet crackling salute titanium-salute whistle hummer sizzle i-shape v-shape w-shape fan z-shape multi-break salvo";

    @Test void everyEffectOfTheListIsThere() {
        Set<String> want = new TreeSet<>(List.of(ALL.split(" "))), have = new TreeSet<>();
        for (Effect e : LIB.all()) have.add(e.info().id);
        assertEquals(want, have);
        assertEquals(65, have.size());
        Set<String> kinds = new TreeSet<>();
        for (Effect e : LIB.all()) kinds.add(e.kind());
        assertEquals(7, kinds.size(), kinds.toString());
    }

    @Test void everyEffectIsDescribedEndsAndShowsSomething() {
        for (Effect e : LIB.all()) {
            EffectInfo i = e.info();
            assertTrue(i.real.length() > 20 && i.how.length() > 20, i.id);
            Recorder r = Recorder.play(LIB, e, Map.of(), wide(), 1);
            assertTrue(r.dots.size() + r.flashes > 10, i.id);
            assertFalse(r.cues.isEmpty(), i.id + " is silent");
            for (Recorder.Dot d : r.dots) assertTrue(Double.isFinite(d.x() + d.toY()) && d.ticks() > 0 && d.rgb() >= 0 && d.rgb() <= 0xFFFFFF, i.id);
        }
    }

    @Test void everyParameterWorksAtItsLimits() {
        for (Effect e : LIB.all()) for (ParamSpec p : e.info().params().values()) if (p.type() == ParamSpec.Type.NUMBER)
            for (double v : new double[]{p.min(), p.max()}) assertDoesNotThrow(() -> Recorder.play(LIB, e, Map.of(p.name(), v), new Budget(1000, 0.3, 1500), 2), e.info().id + " " + p.name() + "=" + v);
    }

    /** No two effects may be the same thing under another name: with equal colours they must still move differently. */
    @Test void noEffectIsACopyOfAnother() {
        Map<String, String> seen = new HashMap<>();
        for (Effect e : LIB.all()) {
            Recorder r = Recorder.play(LIB, e, e.info().params().containsKey("colors") ? Map.of("colors", "white") : Map.of(), wide(), 3);
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < r.dots.size(); i += Math.max(1, r.dots.size() / 50)) b.append(Math.round(r.dots.get(i).x() * 100)).append(',').append(Math.round(r.dots.get(i).y() * 100)).append(';');
            String other = seen.put(b.toString() + r.cues, e.info().id);
            assertNull(other, e.info().id + " is the same as " + other);
        }
    }

    @Test void theSameSeedGivesTheSamePicture() {
        assertEquals(play("salvo").dots, play("salvo").dots);
    }

    private static double radius(Recorder r) { return r.dots.stream().filter(d -> d.y() > 20).mapToDouble(d -> Math.hypot(d.x(), d.z())).max().orElse(0); }

    @Test void sizeAndHeightAreInBlocks() {
        assertEquals(9, radius(play("peony", "size", 9)), 0.6);
        assertEquals(18, radius(play("peony", "size", 18)), 1.2);
        Recorder r = play("salute", "height", 40);
        assertEquals(40, r.dots.stream().mapToDouble(Recorder.Dot::toY).max().orElse(0), 1.5);
        assertEquals(26, play("comet").dots.stream().mapToDouble(Recorder.Dot::y).max().orElse(0), 2);
        assertEquals(16, play("mine").dots.stream().mapToDouble(Recorder.Dot::y).max().orElse(0), 3);
    }

    @Test void aRingIsRoundAndAChrysanthemumHasTails() {
        Recorder ring = play("ring", "tilt", 90, "gravity", 0);
        long last = ring.dots.get(ring.dots.size() - 1).tick();
        double[] d = ring.dots.stream().filter(q -> q.tick() == last).mapToDouble(q -> Math.hypot(q.x(), q.y() - 30)).toArray();
        assertTrue(d.length >= 30);
        assertTrue(Arrays.stream(d).max().orElse(0) - Arrays.stream(d).min().orElse(0) < 0.8);
        assertTrue(play("chrysanthemum", "stars", 60).dots.size() > play("peony", "stars", 60).dots.size() * 1.5);
    }

    @Test void aCrossetteSplitsAndDetailsAndBreaksAdd() {
        long before = play("crossette").dots.stream().filter(q -> q.tick() == 44).count(), after = play("crossette").dots.stream().filter(q -> q.tick() >= 60 && q.tick() < 62).count();
        assertTrue(after > before);
        assertTrue(play("ring", "detail", "crackling").cues.containsKey(Canvas.Cue.CRACKLE));
        assertTrue(play("ring", "break", "peony").dots.size() > play("ring").dots.size() + 50);
        assertTrue(play("peony", "detail", "strobe+crackling").cues.containsKey(Canvas.Cue.CRACKLE));
    }

    @Test void patternsPassOnTheSettingsOfTheirEffect() {
        Recorder r = play("fan", "effect", "ring", "colors", "#010203", "stars", 10, "shots", 3);
        assertTrue(r.dots.stream().anyMatch(d -> d.rgb() == 0x010203));
        List<String> wrong = new ArrayList<>();
        LIB.get("fan").info().read(Map.of("effect", "comet", "stars", 5), LIB, wrong);
        assertEquals(1, wrong.size());
        assertThrows(IllegalStateException.class, () -> play("multi-break", "effect", "comet"));
    }

    @Test void wrongSettingsAreExplainedAndReplaced() {
        List<String> wrong = new ArrayList<>();
        Params p = LIB.get("peony").info().read(Map.of("size", 900, "colors", "paars", "detail", "comet", "bestaat-niet", 1), LIB, wrong);
        assertEquals(4, wrong.size(), wrong.toString());
        assertEquals(9, p.num("size"));
    }

    @Test void theBudgetHoldsForTheBiggestEffect() {
        Budget b = new Budget(300, 1, 2000);
        Recorder.play(LIB, LIB.get("salvo"), Map.of(), b, 1);
        assertTrue(b.peak() <= 300);
        assertTrue(b.dropped() > 0);
    }

    @Test void anEffectCanBeAddedFromOutside() {
        EffectLibrary lib = Make.library();
        lib.register(Make.shell(new EffectInfo("mijn-effect", "Mijn effect", EffectInfo.Group.BOUQUET).with(lib.get("peony").info().params().values().toArray(ParamSpec[]::new)), b -> b.star(new double[]{0, 1, 0}, 1)));
        assertNotNull(lib.get("MIJN-EFFECT"));
        assertThrows(IllegalArgumentException.class, () -> lib.register(lib.get("peony")));
    }

    /** docs/PYRO-EFFECTEN.md is made from the library. After a change: run the tests with -Dpyro.docs=write. */
    @Test void theOverviewInTheDocsIsUpToDate() throws Exception {
        String want = EffectDocs.markdown(LIB);
        Path file = Path.of("../docs/PYRO-EFFECTEN.md");
        if ("write".equals(System.getProperty("pyro.docs"))) Files.writeString(file, want);
        assertEquals(want, Files.readString(file).replace("\r\n", "\n"));
    }
}
