package nl.kmc.pyro.show;

import nl.kmc.pyro.effects.Make;
import nl.kmc.pyro.engine.*;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ShowTest {

    private static final EffectLibrary LIB = Make.library();

    private static ShowCompiler.Result compile(String yaml) {
        List<String> wrong = new ArrayList<>();
        Show s = Show.read("t", new Yaml().load(yaml), wrong);
        return new ShowCompiler(LIB, k -> k.equals("kmc:music.goed")).compile(s, wrong);
    }

    private static final String TWO = "launchers: {l: {x: -10}, r: {x: 10}, m: {x: 0}}\n";

    @Test void timesInTicksSecondsMinutesAndBeats() {
        Show s = new Show("t");
        s.bpm = 120;
        s.offset = 1;
        assertEquals(40, s.ticks(40, true));
        assertEquals(50, s.ticks("2.5s", true));
        assertEquals(1800, s.ticks("1:30", true));
        assertEquals(20 + 160, s.ticks("16b", true));
        assertEquals(40, s.ticks("4b", false));
        assertThrows(IllegalArgumentException.class, () -> s.ticks("straks", true));
        assertThrows(IllegalArgumentException.class, () -> s.ticks(-1, true));
        s.bpm = 0;
        assertThrows(IllegalArgumentException.class, () -> s.ticks("4b", true));
    }

    @Test void theExampleShowHasNoMistakesAndPlaysToTheEnd() throws Exception {
        List<String> wrong = new ArrayList<>();
        Show s = Show.read("voorbeeld", new Yaml().load(Files.readString(Path.of("src/main/resources/shows/voorbeeld.yml"))), wrong);
        ShowCompiler.Result r = new ShowCompiler(LIB, k -> false).compile(s, wrong);
        assertEquals(List.of(), r.errors());
        assertEquals(List.of(), r.warnings());
        List<String> log = new ArrayList<>();
        Budget b = new Budget(420, 1, 2500);
        Performance p = new Performance("t", r.shots(), LIB, b, 1, 0, 64, 0, 90, log::add);
        Recorder rec = new Recorder();
        int t = 0;
        while (!p.done() && t++ < 3000) { b.nextTick(); p.tick(rec); }
        assertTrue(p.done());
        assertEquals(List.of(), log);
        assertTrue(b.peak() <= 420);
    }

    @Test void everyChoreographyWorksOnOneToSevenLaunchers() {
        assertEquals(10, Choreography.all().size());
        for (Choreography.Kind k : Choreography.all().values()) for (int n = k.minLaunchers(); n <= 7; n++) {
            StringBuilder l = new StringBuilder("launchers:\n");
            for (int i = 0; i < n; i++) l.append("  l").append(i).append(": {x: ").append(i * 5).append("}\n");
            ShowCompiler.Result r = compile(l + "timeline: [{at: 0, choreo: " + k.id() + "}]");
            assertEquals(List.of(), r.errors(), k.id() + " " + n);
            assertTrue(r.shots().size() >= n / 2, k.id());
        }
    }

    @Test void aWrongLineIsLeftOutAndTheRestPlays() {
        ShowCompiler.Result r = compile(TWO + """
                timeline:
                  - {at: 0, effect: ring}
                  - {at: 0, effect: bestaat-niet}
                  - {at: 0, effect: ring, launcher: x}
                  - {at: 0, effect: ring, colors: paars}
                  - {at: 0, effect: ring, size: 900}
                  - {effect: ring}
                  - {at: 0}
                  - {at: 0, part: weg}
                  - {at: 0, choreo: crossfire, launchers: [l]}
                  - zomaar tekst
                """);
        assertEquals(9, r.errors().size(), r.errors().toString());
        assertEquals(3, r.shots().size());
        assertTrue(r.errors().stream().anyMatch(e -> e.contains("paars")));
    }

    @Test void partsRepeatAndMirror() {
        ShowCompiler.Result r = compile(TWO + """
                parts:
                  p: [{at: 5, effect: comet, launcher: l, lean: 20}]
                  lus: [{at: 0, part: lus}]
                timeline:
                  - {at: 10, part: p, repeat: 2, every: 1s}
                  - {at: 100, part: p, mirror: true}
                  - {at: 0, part: lus}
                """);
        assertEquals(List.of(15, 35, 105), r.shots().stream().map(Shot::tick).toList());
        assertEquals("r", r.shots().get(2).launcher().name());
        assertEquals(-20, r.shots().get(2).lean());
        assertEquals(1, r.errors().size(), r.errors().toString());
    }

    @Test void musicAndConflictsAreChecked() {
        assertEquals("kmc:music.goed", compile(TWO + "music: goed\ntimeline: [{at: 0, effect: ring}]").music());
        ShowCompiler.Result r = compile(TWO + "music: weg\ntimeline: [{at: 0, effect: ring}, {at: 0, effect: ring}]");
        assertEquals("", r.music());
        assertEquals(1, r.errors().size());
        assertEquals(1, r.warnings().size());
    }

    @Test void savingAndReadingGivesTheSameShow() {
        List<String> wrong = new ArrayList<>();
        Show s = Show.read("a", new Yaml().load(TWO + "bpm: 100\ntimeline: [{at: 4b, effect: fan, effect2: x}]"), wrong);
        assertEquals(s.write(), Show.read("b", new Yaml().load(new Yaml().dump(s.write())), wrong).write());
        Show c = s.copy("c");
        c.timeline.get(0).put("at", 9);
        assertEquals("4b", s.timeline.get(0).get("at"));
    }

    @Test void stoppingLeavesNothing() {
        ShowCompiler.Result r = compile(TWO + "timeline: [{at: 0, choreo: finale-barrage}]");
        Performance p = new Performance("t", r.shots(), LIB, new Budget(400, 1, 2000), 1, 0, 0, 0, 0, x -> fail(x));
        for (int i = 0; i < 60; i++) p.tick(new Recorder());
        assertTrue(p.sky.stars() > 0);
        p.stop();
        assertTrue(p.done() && p.sky.idle());
    }

    /** The audience is at the side the show looks at, and "right" is right for them. */
    @Test void launchersTurnWithTheShow() {
        ShowCompiler.Result r = compile("launchers: {r: {x: 10, z: 2}}\ntimeline: [{at: 0, effect: gerb}]");
        Performance p = new Performance("t", r.shots(), LIB, new Budget(400, 1, 2000), 1, 100, 0, 100, 90, x -> fail(x));       // looks at -x
        Recorder rec = new Recorder();
        p.tick(rec);
        assertEquals(98, rec.dots.get(0).x(), 0.01);
        assertEquals(110, rec.dots.get(0).z(), 0.01);
    }
}
