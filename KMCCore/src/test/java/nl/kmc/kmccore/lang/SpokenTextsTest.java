package nl.kmc.kmccore.lang;

import nl.kmc.kmccore.presentation.CeremonyFireworks;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.FileReader;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** Everything the host and the ceremony say has an English version with the same placeholders. */
class SpokenTextsTest {

    private static final File RES = new File("src/main/resources");
    /** Keys whose values are settings, not texts. */
    private static final Set<String> SETTINGS = Set.of("sound", "shot", "act", "walk", "fx", "priority", "requires", "cutscene", "match", "material",
            "slot", "audience", "options", "lore-order", "focus", "idle-options", "only-on-start");
    private static final Pattern SLOT = Pattern.compile("\\{\\w+}");

    private static void collect(String key, Object value, Set<String> out) {
        if (SETTINGS.contains(key)) return;
        if (value instanceof org.bukkit.configuration.ConfigurationSection s) s.getValues(false).forEach((k, v) -> collect(k, v, out));
        else if (value instanceof Map<?, ?> m) m.forEach((k, v) -> collect(String.valueOf(k), v, out));
        else if (value instanceof Collection<?> c) c.forEach(v -> collect(key, v, out));
        else if (value instanceof String s && s.contains(" ") && SLOT.matcher(s).replaceAll("").replaceAll("[&§].", "").matches("(?s).*[a-zA-Z]{2}.*")) out.add(s);
    }

    private static Map<String, String> table() throws Exception {
        try (var a = new FileReader(new File(RES, "lang/host.en.txt"), java.nio.charset.StandardCharsets.UTF_8);
             var b = new FileReader(new File(RES, "lang/menus.en.txt"), java.nio.charset.StandardCharsets.UTF_8)) {
            var all = new java.util.HashMap<>(Texts.parse(b));
            all.putAll(Texts.parse(a));
            return all;
        }
    }

    @Test
    void hostAndCeremonyAreTranslated() throws Exception {
        var en = table();
        for (String file : List.of("host.yml", "ceremonies.yml")) {
            Set<String> said = new TreeSet<>();
            collect("", YamlConfiguration.loadConfiguration(new File(RES, file)), said);
            assertTrue(said.size() > 25, file + " " + said.size());
            Set<String> missing = new TreeSet<>(said);
            missing.removeIf(s -> en.containsKey(s) || en.containsKey(s.replaceFirst("\\d+", "{0}")));       // like Texts.known
            assertEquals(Set.of(), missing, file);
        }
    }

    @Test
    void translationsKeepTheirPlaceholders() throws Exception {
        for (var e : table().entrySet()) assertEquals(slots(e.getKey()), slots(e.getValue()), e.getKey());
    }

    private static List<String> slots(String s) { return SLOT.matcher(s).results().map(r -> r.group()).sorted().toList(); }

    /** Every moment of the ceremony points at a show that the Pyro Engine really has. */
    @Test
    void everyMomentHasItsShow() {
        for (var m : CeremonyFireworks.Moment.values())
            assertTrue(new File("../PyroEngine/src/main/resources/shows/" + m.show + ".yml").isFile(), m + " " + m.show);
    }
}
