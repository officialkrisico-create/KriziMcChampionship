package nl.kmc.kmccore.scoring;

import nl.kmc.core.points.PointActions;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** The list of actions, points.yml, both language files and the games themselves say the same. */
class PointActionsTest {

    /** Where the code of a game is, when the folder is not simply the game id without underscores. */
    private static final Map<String, String> FOLDER = Map.of("spleef_teams", "Spleef", "team_skywars", "SkyWars", "bingo_teams", "bingo");

    private static YamlConfiguration yaml(String name) {
        return YamlConfiguration.loadConfiguration(new InputStreamReader(PointActionsTest.class.getResourceAsStream(name), StandardCharsets.UTF_8));
    }

    private static Set<String> leaves(YamlConfiguration y, String section) {
        var s = y.getConfigurationSection(section);
        assertNotNull(s, section);
        return s.getKeys(true).stream().filter(k -> !s.isConfigurationSection(k)).collect(Collectors.toCollection(TreeSet::new));
    }

    @Test
    void theFilesHaveExactlyTheseActions() {
        Set<String> ids = PointActions.all().stream().map(PointActions.Action::id).collect(Collectors.toCollection(TreeSet::new));
        var points = yaml("/points.yml");
        assertEquals(ids, leaves(points, "actions"));
        for (var a : PointActions.all()) assertEquals(a.points(), points.getInt("actions." + a.id()), a.id());
        assertEquals(ids, leaves(yaml("/lang/nl.yml"), "act"));
        assertEquals(ids, leaves(yaml("/lang/en.yml"), "act"));
        assertEquals(18, PointActions.all().stream().map(PointActions.Action::game).distinct().count());
    }

    /** An action nobody can ever get, or an action in the code that does not exist, would be a silent mistake. */
    @Test
    void everyGameUsesAllItsActions() throws IOException {
        List<Path> modules;
        try (Stream<Path> s = Files.list(Path.of("..").toAbsolutePath().normalize())) { modules = s.filter(Files::isDirectory).toList(); }
        Set<String> unused = new TreeSet<>();
        for (String game : PointActions.all().stream().map(PointActions.Action::game).distinct().toList()) {
            String folder = FOLDER.getOrDefault(game, game.replace("_", ""));
            Path dir = modules.stream().filter(p -> p.getFileName().toString().equalsIgnoreCase(folder)).findFirst().orElseThrow(() -> new AssertionError("no folder for " + game));
            StringBuilder code = new StringBuilder();
            try (Stream<Path> files = Files.walk(dir.resolve("src/main/java"))) {
                for (Path f : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".java") && !p.toString().endsWith("Plugin.java"))::iterator) code.append(Files.readString(f));
            }
            for (var a : PointActions.all()) {
                if (!a.game().equals(game)) continue;
                String key = a.key(), numbered = key.replaceFirst("\\d+$", "");
                boolean built = !numbered.equals(key) && code.indexOf("\"" + numbered + "\" + ") >= 0;       // "top" + place
                boolean difficulty = game.equals("laser_logic") && Set.of("easy", "medium", "hard", "expert").contains(key);      // the name of the difficulty
                if (!built && !difficulty && code.indexOf("\"" + key + "\"") < 0) unused.add(a.id());
            }
        }
        assertTrue(unused.isEmpty(), "never paid: " + unused);
    }
}
