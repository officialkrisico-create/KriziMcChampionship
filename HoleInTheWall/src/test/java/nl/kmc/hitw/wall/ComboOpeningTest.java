package nl.kmc.hitw.wall;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** The combination walls of config.yml: at every moment of the approach there is a way at least one block wide straight through all parts. */
class ComboOpeningTest {

    private static WallTypes types;

    @BeforeAll
    static void load() {
        var cfg = YamlConfiguration.loadConfiguration(new InputStreamReader(
                ComboOpeningTest.class.getResourceAsStream("/config.yml"), StandardCharsets.UTF_8));
        types = new WallTypes();
        ConfigurationSection sec = cfg.getConfigurationSection("wall-types");
        for (String id : sec.getKeys(false)) {
            ConfigurationSection t = sec.getConfigurationSection(id);
            types.register(new WallTypeDef(id.toUpperCase(), t.getString("shape", "HOLES"), t.getString("display-name", id), t.getString("material", "ORANGE_CONCRETE"),
                    t.getInt("holes", 1), t.getDouble("gap-width", 3.0), t.getDouble("height", 5.0), t.getDouble("y-min", 0.0), t.getDouble("y-max", 1.0),
                    t.getDouble("thickness", 1.0), t.getDouble("speed-mult", 1.0), t.getValues(false)));
        }
    }

    /** The widest open stretch (blocks) between -maxAbs and +maxAbs for a player standing (y 0 to 1.8) given the solids. */
    private static double widestOpening(List<Rect> solids, double maxAbs) {
        List<double[]> blocked = new ArrayList<>();
        for (Rect r : solids) if (r.y0() < 1.8 && r.y1() > 0.05 && r.gate() == null) blocked.add(new double[]{r.u0(), r.u1()});
        blocked.sort(Comparator.comparingDouble(a -> a[0]));
        double cursor = -maxAbs, best = 0;
        for (double[] b : blocked) {
            if (b[0] > cursor) best = Math.max(best, Math.min(b[0], maxAbs) - cursor);
            cursor = Math.max(cursor, b[1]);
        }
        if (cursor < maxAbs) best = Math.max(best, maxAbs - cursor);
        return best;
    }

    @Test
    void archAndSliderAlwaysLeaveAtLeastOneBlockOpen() {
        for (int seed = 0; seed < 300; seed++) {
            WallBuildContext ctx = new WallBuildContext(22, (seed % 11) - 5, 8, 17, 1.0 + (seed % 3) * 0.4, new Random(seed), 40, 18, List.of(), Map.of());
            WallShape w = types.build("COMBO_ARCH_SLIDER", ctx);
            for (double s = 40; s >= -20; s -= 0.5) {
                // the parts of a series wall sit behind each other: all of them have to be open at the same sideways spot, so look at the union
                double open = widestOpening(w.solidsAt(s), 17);
                assertTrue(open >= 1.0 - 1e-6, "seed " + seed + " s=" + s + " widest opening " + open);
            }
        }
    }
}
