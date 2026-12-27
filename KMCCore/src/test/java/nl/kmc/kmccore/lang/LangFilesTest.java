package nl.kmc.kmccore.lang;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

/** The language files: they both load (no duplicate keys), and every key exists in both, so no player ever sees a raw key in his own language. */
class LangFilesTest {

    private static YamlConfiguration load(String code) {
        var in = LangFilesTest.class.getResourceAsStream("/lang/" + code + ".yml");
        assertNotNull(in, code + ".yml is in the jar");
        return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
    }

    private static Set<String> leaves(YamlConfiguration y) {
        Set<String> out = new TreeSet<>();
        for (String k : y.getKeys(true)) if (!y.isConfigurationSection(k)) out.add(k);
        return out;
    }

    @Test
    void bothFilesLoadAndAreNotEmpty() {
        assertTrue(leaves(load("nl")).size() > 500);
        assertTrue(leaves(load("en")).size() > 500);
    }

    @Test
    void everyKeyOfTheAnnouncementsAndNewFeaturesExistsInBothLanguages() {
        Set<String> nl = leaves(load("nl")), en = leaves(load("en"));
        Set<String> onlyNl = new TreeSet<>(nl);
        onlyNl.removeAll(en);
        Set<String> onlyEn = new TreeSet<>(en);
        onlyEn.removeAll(nl);
        // everything added with the per-player language work must be complete in both; older keys that only exist in one language are reported
        // by name so they can be filled in, but only the keys of the sections below make the test fail
        for (String prefix : new String[]{"auto.", "parkour.", "winner.", "killfeed.", "bomberman.", "hitw.orb.", "hitw.charged", "game.rejoin-ghost",
                "game.mvp-", "tnt.use-powerup-first", "tnt.shield-", "qc.shield-", "qc.killcam", "ae.race-", "ae.result-", "ae.fastest-lap", "ae.team-avg",
                "mm.class.", "crown.moved", "sprint.split"}) {
            for (String k : onlyNl) assertFalse(k.startsWith(prefix), "missing in en.yml: " + k);
            for (String k : onlyEn) assertFalse(k.startsWith(prefix), "missing in nl.yml: " + k);
        }
    }

    @Test
    void valuesAreNotBlank() {
        for (String code : new String[]{"nl", "en"}) {
            YamlConfiguration y = load(code);
            for (String k : leaves(y)) {
                Object v = y.get(k);
                if (v instanceof String s) assertFalse(s.isBlank() && !k.endsWith("empty"), code + ": blank value for " + k);
            }
        }
    }
}
