package nl.kmc.pyro.show;

import nl.kmc.pyro.effects.Make;
import nl.kmc.pyro.engine.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.yaml.snakeyaml.Yaml;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** The shows that come with the plugin for the opening and the winners. */
class CeremonyShowsTest {

    private static final EffectLibrary LIB = Make.library();

    @AfterEach void reset() { Palette.setCustom(Map.of()); }

    private static ShowCompiler.Result compile(String name) throws Exception {
        Palette.setCustom(Map.of("teams", "red,gold,cyan,green"));
        List<String> wrong = new ArrayList<>();
        Show s = Show.read(name, new Yaml().load(Files.readString(Path.of("src/main/resources/shows/" + name + ".yml"))), wrong);
        ShowCompiler.Result r = new ShowCompiler(LIB, k -> false).compile(s, wrong);
        assertEquals(List.of(), r.errors(), name);
        assertEquals(List.of(), r.warnings(), name);
        return r;
    }

    @ParameterizedTest
    @ValueSource(strings = {"kmc-opening", "kmc-teams", "kmc-games", "kmc-kaart", "kmc-start", "kmc-winnaar", "kmc-slot", "kmc-derde", "kmc-tweede", "kmc-mvp", "kmc-finale"})
    void playsToTheEndWithinTheBudgetWithoutMistakes(String name) throws Exception {
        List<String> log = new ArrayList<>();
        Budget b = new Budget(420, 1, 2500);
        Performance p = new Performance(name, compile(name).shots(), LIB, b, 1, 0, 64, 0, 0, log::add);
        Recorder rec = new Recorder();
        int t = 0;
        while (!p.done() && t++ < (name.equals("kmc-start") ? 1800 : 1200)) { b.nextTick(); p.tick(rec); }
        assertTrue(p.done(), name + " is too long for the ceremony");
        assertEquals(List.of(), log);
        assertTrue(rec.dots.size() > 100, name);
        assertTrue(b.peak() <= 420);
    }

    /** The countdown and the show run side by side: at "0" (200 ticks) the sky opens, and not before. */
    @Test void theStartOpensExactlyAtZero() throws Exception {
        List<Integer> open = new ArrayList<>();
        for (Shot s : compile("kmc-start").shots())
            if (s.effect() instanceof Effect.Shell) open.add(s.tick() + Launch.riseTicks(s.params().num("height"), s.params().num("speed")));
        Collections.sort(open);
        assertTrue(Math.abs(open.get(0) - 200) <= 2, "first shell opens at tick " + open.get(0));
        assertTrue(Math.abs(open.get(2) - 200) <= 2, "all three together: " + open);
    }

    /** Bar 27 of the music is dark: a heartbeat and nothing else, until the finale opens at 66 seconds. */
    @Test void itIsDarkBeforeTheFinale() throws Exception {
        Budget b = new Budget(420, 1, 2500);
        Performance p = new Performance("kmc-start", compile("kmc-start").shots(), LIB, b, 1, 0, 64, 0, 0, s -> { });
        int[] dots = new int[1800];
        for (int t = 0; t < dots.length && !p.done(); t++) { Recorder rec = new Recorder(); b.nextTick(); p.tick(rec); dots[t] = rec.dots.size(); }
        int dark = 0, finale = 0;
        for (int t = 1290; t < 1320; t++) dark = Math.max(dark, dots[t]);
        for (int t = 1320; t < 1350; t++) finale = Math.max(finale, dots[t]);
        assertTrue(dark <= 40, "dots in the silence: " + dark);
        assertTrue(finale > 150, "dots when the finale opens: " + finale);
    }
}
