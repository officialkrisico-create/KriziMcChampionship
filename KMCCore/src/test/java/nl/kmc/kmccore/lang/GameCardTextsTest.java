package nl.kmc.kmccore.lang;

import nl.kmc.core.points.PointActions;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** What every game says about itself on its card (what it is, the goal, the points) exists in English too. */
class GameCardTextsTest {

    /** description(), objective(), scoringLines() and the builder calls: everything up to the end of the method or the call. */
    private static final Pattern PART = Pattern.compile("(?:String\\s+(?:description|objective)\\(\\)|scoringLines\\(\\))\\s*\\{(.*?)}|\\.(?:description|objective)\\((\"[^\"]*\")\\)", Pattern.DOTALL);
    private static final Pattern TEXT = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"");

    private static Map<String, String> table() throws Exception {
        return new HashMap<>(Texts.parse(Files.newBufferedReader(Path.of("src/main/resources/lang/menus.en.txt"))));
    }

    @AfterEach void reset() { Texts.use(Map.of()); }

    @Test
    void theDescriptionAndTheGoalOfEveryGameAreTranslated() throws Exception {
        var en = table();
        Set<String> missing = new TreeSet<>();
        int seen = 0;
        try (var files = Files.walk(Path.of(".."), 8)) {
            for (Path f : (Iterable<Path>) files.filter(p -> p.toString().endsWith("Plugin.java") && p.toString().contains("main") && !p.toString().contains("kmc-game-api"))::iterator) {
                var m = PART.matcher(Files.readString(f));
                while (m.find()) {
                    var s = TEXT.matcher(m.group(1) != null ? m.group(1) : m.group(2));
                    while (s.find()) {
                        String x = s.group(1);
                        if (!x.contains(" ") || x.startsWith(" ") || x.endsWith(" ")) continue;       // a key, or a part around a number
                        seen++;
                        if (!en.containsKey(x)) missing.add(f.getFileName() + ": " + x);
                    }
                }
            }
        }
        assertTrue(seen >= 34, "found " + seen);
        assertEquals(Set.of(), missing);
    }

    @Test
    void theLineOfEveryActionIsTranslated() throws Exception {
        var nl = YamlConfiguration.loadConfiguration(new File("src/main/resources/lang/nl.yml"));
        var en = YamlConfiguration.loadConfiguration(new File("src/main/resources/lang/en.yml"));
        Texts.use(table());
        for (var a : PointActions.all()) Texts.action(nl.getString("act." + a.id()), en.getString("act." + a.id()));
        Texts.as(true, () -> {
            for (var a : PointActions.all())
                assertTrue(Texts.known("+7 ptn — " + nl.getString("act." + a.id())).startsWith("+7 pts — "), a.id());
            assertEquals("+270 / +230 / +190 pts — for team 1 / 2 / 3", Texts.known("+270 / +230 / +190 ptn — voor het 1e / 2e / 3e team"));
        });
    }
}
