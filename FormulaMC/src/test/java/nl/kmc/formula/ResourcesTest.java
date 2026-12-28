package nl.kmc.formula;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** Every text the race uses exists in both languages, and every setting it reads is in the config. */
class ResourcesTest {

    private static String sources() throws Exception {
        StringBuilder sb = new StringBuilder();
        try (var files = Files.walk(Path.of("src/main/java"))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) sb.append(Files.readString(p));
        }
        return sb.toString();
    }

    @Test void everyTextExistsInBothLanguages() throws Exception {
        for (String lang : new String[]{"nl", "en"}) {
            var yml = YamlConfiguration.loadConfiguration(new File("../KMCCore/src/main/resources/lang/" + lang + ".yml"));
            Matcher m = Pattern.compile("\"@?(fmc\\.[a-z0-9.-]*[a-z0-9])[\"|]").matcher(sources());
            int n = 0;
            while (m.find()) { n++; assertNotNull(yml.get(m.group(1)), lang + " " + m.group(1)); }
            assertTrue(n > 30);
            for (var pu : nl.kmc.formula.managers.RacePowerups.PowerUp.values())
                assertTrue(yml.isString("fmc.pu." + pu.name().toLowerCase()), lang + " " + pu);
        }
    }

    @Test void everySettingIsInTheConfig() throws Exception {
        var yml = YamlConfiguration.loadConfiguration(new File("src/main/resources/config.yml"));
        Matcher m = Pattern.compile("get(?:Boolean|Int|Double|String|StringList|IntegerList)\\(\"([a-z-]+\\.[a-zA-Z0-9.-]*[a-z0-9])\"").matcher(sources());
        int n = 0;
        while (m.find()) { n++; assertTrue(yml.contains(m.group(1)), m.group(1)); }
        assertTrue(n > 30);
    }
}
