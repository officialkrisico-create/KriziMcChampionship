package nl.kmc.kmccore.commands;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** The commands of plugin.yml, the ones the plugin registers, their permissions and docs/COMMANDOS.md all say the same. */
class CommandsTest {

    private static final YamlConfiguration YML = YamlConfiguration.loadConfiguration(new File("src/main/resources/plugin.yml"));

    @Test
    void everyDeclaredCommandIsRegisteredAndTheOtherWayRound() throws Exception {
        String src = Files.readString(Path.of("src/main/java/nl/kmc/kmccore/KMCCore.java"));
        Set<String> registered = new TreeSet<>();
        var m = Pattern.compile("\"(kmc[a-z]*|tc|gg|pause|resume|event|tutorial|teamprofile)\"").matcher(src.substring(src.indexOf("private void registerCommands")));
        while (m.find()) registered.add(m.group(1));
        assertEquals(new TreeSet<>(YML.getConfigurationSection("commands").getKeys(false)), registered);
    }

    @Test
    void everyCommandHasADescriptionAUsageAndAKnownPermission() {
        var perms = YamlConfiguration.loadConfiguration(new File("src/main/resources/plugin.yml"));
        perms.options().pathSeparator('/');
        Set<String> known = new HashSet<>();
        try {
            var y = new YamlConfiguration();
            y.options().pathSeparator('/');
            y.load(new File("src/main/resources/plugin.yml"));
            known.addAll(y.getConfigurationSection("permissions").getKeys(false));
        } catch (Exception e) { fail(e); }
        Map<String, String> names = new HashMap<>();
        for (String c : YML.getConfigurationSection("commands").getKeys(false)) {
            assertFalse(YML.getString("commands." + c + ".description", "").isBlank(), c);
            assertTrue(YML.getString("commands." + c + ".usage", "").startsWith("/" + c), c);
            String p = YML.getString("commands." + c + ".permission");
            if (p != null) assertTrue(known.contains(p), c + ": " + p);
            assertNull(names.put(c, c), "twice: " + c);
            for (String a : YML.getStringList("commands." + c + ".aliases")) assertNull(names.put(a, c), "alias " + a + " is taken twice");
        }
    }

    @Test
    void theCompletionTableOnlyHasRealCommands() {
        Set<String> commands = YML.getConfigurationSection("commands").getKeys(false);
        for (String c : Completions.TABLE.keySet()) assertTrue(commands.contains(c), c);
    }

    @Test
    void completionsIgnoreCase() {
        assertEquals(List.of("Rood", "ROZE"), Completions.match("ro", List.of("Rood", "Blauw", "ROZE")));
        assertEquals(List.of("a", "b"), Completions.match("", List.of("a", "b")));
        assertEquals(List.of(), Completions.match("x", List.of("a")));
    }

    @Test
    void everyCommandOfEveryModuleIsInTheList() throws Exception {
        String doc = Files.readString(Path.of("../docs/COMMANDOS.md"));
        Set<String> missing = new TreeSet<>();
        try (var modules = Files.list(Path.of(".."))) {
            for (Path mod : (Iterable<Path>) modules::iterator) {
                File f = mod.resolve("src/main/resources/plugin.yml").toFile();
                if (!f.isFile()) continue;
                var cs = YamlConfiguration.loadConfiguration(f).getConfigurationSection("commands");
                if (cs != null) for (String c : cs.getKeys(false)) if (!doc.contains("`/" + c)) missing.add(c);
            }
        }
        assertEquals(Set.of(), missing);
    }
}
