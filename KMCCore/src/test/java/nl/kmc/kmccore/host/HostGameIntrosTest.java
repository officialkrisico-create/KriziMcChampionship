package nl.kmc.kmccore.host;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every game in the tournament pool (and the Dodgebolt finale) has a full host introduction in the shipped host.yml. */
class HostGameIntrosTest {

    private static YamlConfiguration load(String resource) throws Exception {
        try (Reader r = new InputStreamReader(HostGameIntrosTest.class.getResourceAsStream(resource), "UTF-8")) {
            return YamlConfiguration.loadConfiguration(r);
        }
    }

    @Test
    void everyGameHasAFullHostIntro() throws Exception {
        ConfigurationSection intros = load("/host.yml").getConfigurationSection("games");
        ConfigurationSection pool = load("/config.yml").getConfigurationSection("games.list");
        List<String> ids = new ArrayList<>(pool.getKeys(false));
        ids.add("dodgebolt");
        List<String> problems = new ArrayList<>();
        for (String id : ids) {
            ConfigurationSection g = intros.getConfigurationSection(id);
            if (g == null) { problems.add(id + ": no entry"); continue; }
            for (String key : new String[]{"description", "objective", "lore", "duration", "closing"})
                if (g.getString(key, "").isBlank()) problems.add(id + ": missing " + key);
            if (g.getStringList("rules").size() < 2) problems.add(id + ": fewer than 2 rules");
            if (g.getStringList("controls").isEmpty()) problems.add(id + ": no controls");
        }
        assertTrue(problems.isEmpty(), problems.toString());
    }
}
