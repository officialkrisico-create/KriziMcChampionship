package nl.kmc.kmccore.lang;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** Every fixed menu text has an English translation with the same placeholders, and no menu has a text that skips the translation. */
class MenuTextsTest {

    private static final Pattern USED = Pattern.compile("\\b(?:t|say)\\(\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Path SRC = Path.of("src/main/java/nl/kmc/kmccore");

    private static Map<String, String> table() throws Exception {
        return Texts.parse(Files.newBufferedReader(Path.of("src/main/resources/lang/menus.en.txt")));
    }

    @AfterEach void reset() { Texts.use(Map.of()); }

    @Test
    void everyMenuTextIsTranslated() throws Exception {
        var en = table();
        Set<String> missing = new TreeSet<>();
        int seen = 0;
        try (var files = Files.walk(SRC)) {
            for (Path f : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".java") && !p.endsWith("Texts.java"))::iterator) {
                var m = USED.matcher(Files.readString(f));
                while (m.find()) { seen++; if (!en.containsKey(m.group(1))) missing.add(f.getFileName() + ": " + m.group(1)); }
            }
        }
        assertTrue(seen > 600, "found " + seen);
        assertEquals(Set.of(), missing);
    }

    @Test
    void everyAchievementIsThereInEnglish() throws Exception {
        Texts.use(table());
        var missing = new TreeSet<String>();
        Texts.inEnglish(() -> nl.kmc.kmccore.achievements.AchievementRegistry.getAll().forEach(a -> { if (Texts.known(a.getDescription()).equals(a.getDescription())) missing.add(a.getDescription()); }));
        missing.removeIf(d -> d.matches("Win [A-Z].*"));            // "Win Spleef" is the same in both languages
        assertEquals(new TreeSet<String>(), missing);
    }

    @Test
    void aTranslationKeepsItsValues() throws Exception {
        for (var e : table().entrySet()) assertEquals(slots(e.getKey()), slots(e.getValue()), e.getKey());
    }

    private static String slots(String s) { return Pattern.compile("\\{\\d}").matcher(s).results().map(r -> r.group()).sorted().collect(Collectors.joining()); }

    /** An item name or a line with Dutch words straight in a menu, without t(...). */
    @Test
    void noMenuHasATextOutsideTheTranslation() throws Exception {
        Pattern dutch = Pattern.compile("\"[^\"]*\\b(Klik|Geen|Nog|Punten|Spelers|Jouw|Terug|Sluiten|Huidige|Totaal|niet|voor|wordt|alle)\\b[^\"]*\"");
        Set<String> found = new TreeSet<>();
        try (var files = Files.list(SRC.resolve("gui"))) {
            for (Path f : (Iterable<Path>) files::iterator)
                for (String l : Files.readAllLines(f)) {
                    String s = l.strip();
                    if (s.startsWith("*") || s.startsWith("//") || s.startsWith("/*")) continue;
                    var m = dutch.matcher(s.replaceAll("\\bt\\(\"(?:[^\"\\\\]|\\\\.)*\"", "t("));
                    if (m.find() && !s.startsWith("{\"")) found.add(f.getFileName() + ": " + m.group());
                }
        }
        assertEquals(Set.of(), found);
    }

    @Test
    void theLanguageFollowsWhoeverIsBusy() throws Exception {
        Texts.use(Texts.parse(new StringReader("# comment => no\n&7Ronde {0} van {1} => &7Round {0} of {1}\nHaal {0} kills. => Get {0} kills.\n")));
        assertEquals("&7Ronde 1 van 3", Texts.t("&7Ronde {0} van {1}", 1, 3));
        Texts.as(true, () -> {
            assertEquals("&7Round 1 of 3", Texts.t("&7Ronde {0} van {1}", 1, 3));
            assertEquals("&7Round {1} of 3", Texts.t("&7Ronde {0} van {1}", "{1}", 3), "a value is never read as a slot");
            assertEquals("Onbekend", Texts.t("Onbekend"));
            assertEquals("Get 25 kills.", Texts.known("Haal 25 kills."));
            Texts.as(false, () -> assertEquals("Haal 25 kills.", Texts.known("Haal 25 kills.")));
            assertEquals("&7Round 1 of 3", Texts.t("&7Ronde {0} van {1}", 1, 3), "back to the outer one");
        });
        assertThrows(IllegalStateException.class, () -> Texts.as(true, () -> { throw new IllegalStateException(); }));
        assertEquals("&7Ronde 1 van 3", Texts.t("&7Ronde {0} van {1}", 1, 3), "also after an error");
    }
}
