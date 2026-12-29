package nl.kmc.hitw.wall;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** The wall types and patterns that ship in config.yml: every one builds, is tall enough for its shape, and every pattern names real types. */
class ShippedWallTypesTest {

    private static YamlConfiguration cfg;
    private static WallTypes types;

    @BeforeAll
    static void load() {
        cfg = YamlConfiguration.loadConfiguration(new InputStreamReader(
                ShippedWallTypesTest.class.getResourceAsStream("/config.yml"), StandardCharsets.UTF_8));
        types = new WallTypes();
        ConfigurationSection sec = cfg.getConfigurationSection("wall-types");
        for (String id : sec.getKeys(false)) {
            ConfigurationSection t = sec.getConfigurationSection(id);
            types.register(new WallTypeDef(id.toUpperCase(), t.getString("shape", "HOLES"), t.getString("display-name", id), t.getString("material", "ORANGE_CONCRETE"),
                    t.getInt("holes", 1), t.getDouble("gap-width", 3.0), t.getDouble("height", 5.0), t.getDouble("y-min", 0.0), t.getDouble("y-max", 1.0),
                    t.getDouble("thickness", 1.0), t.getDouble("speed-mult", 1.0), t.getValues(false)));
        }
    }

    private static WallBuildContext ctx(long seed, List<String> teams) {
        return new WallBuildContext(22, (seed % 11) - 5, 8, 17, 1.0 + (seed % 3) * 0.4, new Random(seed), 40, 18, teams,
                Map.of("RED", "RED_CONCRETE", "BLUE", "BLUE_CONCRETE", "GREEN", "LIME_CONCRETE", "YELLOW", "YELLOW_CONCRETE"));
    }

    @Test
    void everyShippedTypeBuildsAndIsConcrete() {
        assertTrue(types.ids().size() > 70, "a lot of types: " + types.ids().size());
        for (String id : types.ids()) {
            for (int seed = 0; seed < 40; seed++) {
                WallShape w = types.build(id, ctx(seed, List.of("RED", "BLUE", "GREEN", "YELLOW")));
                assertFalse(w.solidsAt(40).isEmpty(), id + " seed " + seed);
                assertTrue(w.material().endsWith("_CONCRETE"), id + " is concrete: " + w.material());
            }
        }
    }

    @Test
    void someWallsAreHardButNotMost() {
        int hard = 0, all = 0;
        for (String id : types.ids()) for (int seed = 0; seed < 10; seed++) {
            WallShape w = types.build(id, ctx(seed, List.of("RED", "BLUE")));
            all++;
            if (w.openings(0, 18) == 1 && types.hard(w)) hard++;
        }
        assertTrue(hard > all / 10 && hard < all / 2, hard + " of " + all);
    }

    @Test
    void wallsAreTenToFifteenBlocksHighSoTheShapesShow() {
        for (String id : types.ids()) {
            WallTypeDef d = types.get(id);
            String shape = d.shape().toUpperCase();
            if (shape.equals("COMBO") || shape.equals("BAR") || shape.equals("MOTIF") && d.height() < 10) continue;
            for (int seed = 0; seed < 20; seed++) {
                WallShape w = types.build(id, ctx(seed, List.of("RED", "BLUE", "GREEN", "YELLOW")));
                double top = w.solidsAt(40).stream().mapToDouble(Rect::y1).max().orElse(0);
                assertTrue(top >= 10 && top <= 15.01, id + " is " + top + " high");
            }
        }
    }

    @Test
    void everyPatternUsesRealTypes() {
        ConfigurationSection pats = cfg.getConfigurationSection("patterns");
        assertTrue(pats.getKeys(false).size() > 40);
        for (String p : pats.getKeys(false))
            for (Map<?, ?> step : pats.getConfigurationSection(p).getMapList("steps"))
                assertNotNull(types.get(String.valueOf(step.get("type"))), p + " uses an unknown type " + step.get("type"));
    }

    @Test
    void everyComboNamesRealParts() {
        for (String id : types.ids()) {
            WallTypeDef d = types.get(id);
            if (!d.shape().equalsIgnoreCase("COMBO")) continue;
            for (String part : d.list("parts")) assertNotNull(types.get(part), id + " part " + part);
            for (String part : d.list("pool")) assertNotNull(types.get(part), id + " pool " + part);
        }
    }
}
