package nl.kmc.kmccore.lang;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Every language key that the code asks for with a literal ({@code tr(player, "knockout.round.over", ...)}) exists in both language files, in ALL
 * modules: a typo or a forgotten key would show a player the raw key instead of a sentence. Keys built from a prefix ({@code "sx.friend-" + error})
 * only need at least one key with that prefix. The test reads the sources of the sibling modules, so it runs from the KMCCore folder (as Maven does).
 */
class LangKeysUsedTest {

    private static final Pattern KEY = Pattern.compile("\\btr\\(\\s*[^;\"]*?,\\s*\"(@?[a-z][a-z0-9_]*(?:[.\\-][a-z0-9_\\-]+)+)\"");

    private static Set<String> leaves(String code) {
        var in = LangKeysUsedTest.class.getResourceAsStream("/lang/" + code + ".yml");
        assertNotNull(in, code + ".yml is in the jar");
        YamlConfiguration y = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        Set<String> out = new TreeSet<>();
        for (String k : y.getKeys(true)) if (!y.isConfigurationSection(k)) out.add(k);
        return out;
    }

    /** Key -> the first file that uses it. */
    private static Map<String, String> usedKeys() throws IOException {
        Path root = Path.of("..").toAbsolutePath().normalize();
        Map<String, String> used = new TreeMap<>();
        try (Stream<Path> modules = Files.list(root)) {
            for (Path module : (Iterable<Path>) modules.filter(p -> Files.isDirectory(p.resolve("src/main/java")))::iterator) {
                try (Stream<Path> files = Files.walk(module.resolve("src/main/java"))) {
                    for (Path f : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".java"))::iterator) {
                        Matcher m = KEY.matcher(Files.readString(f, StandardCharsets.UTF_8));
                        while (m.find()) used.putIfAbsent(m.group(1).replaceFirst("^@", ""), root.relativize(f).toString());
                    }
                }
            }
        }
        return used;
    }

    private static boolean isPrefix(String key) { return key.endsWith("-") || key.endsWith(".") || key.endsWith("_"); }

    private static void check(String code, Set<String> have, Map<String, String> used) {
        Set<String> missing = new TreeSet<>();
        for (var e : used.entrySet()) {
            String k = e.getKey();
            boolean ok = isPrefix(k) ? have.stream().anyMatch(h -> h.startsWith(k))
                    : have.contains(k) || have.stream().anyMatch(h -> h.startsWith(k + "."));      // a key that is a whole section is built up per part
            if (!ok) missing.add(k + "  (" + e.getValue() + ")");
        }
        assertTrue(missing.isEmpty(), code + ".yml is missing " + missing.size() + " keys the code uses:\n" + String.join("\n", missing));
    }

    @Test
    void theSourcesAreFoundAndUseManyKeys() throws IOException {
        assertTrue(usedKeys().size() > 500, "found " + usedKeys().size() + " keys: is the working directory the KMCCore folder?");
    }

    @Test
    void everyUsedKeyExistsInDutch() throws IOException { check("nl", leaves("nl"), usedKeys()); }

    @Test
    void everyUsedKeyExistsInEnglish() throws IOException { check("en", leaves("en"), usedKeys()); }
}
