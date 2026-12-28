package nl.kmc.pyro.plugin;

import nl.kmc.pyro.show.Show;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.representer.Representer;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;

/** The shows in plugins/PyroEngine/shows. The last version is always kept as .bak. */
final class ShowFiles {

    private static final String HEAD = """
            # Show van de Pyro Engine. Uitleg van alle regels: voorbeeld.yml.
            # Tijden: 40 = ticks, 2s = seconden, 1:30 = minuten, 16b = tellen van de muziek (offset + 16 * 60 / bpm seconden).
            """;

    private final PyroEngine plugin;
    private final File dir;

    ShowFiles(PyroEngine plugin) { this.plugin = plugin; this.dir = new File(plugin.getDataFolder(), "shows"); }

    static boolean goodName(String n) { return n != null && n.matches("[a-z0-9_-]{1,40}"); }
    private File file(String name) { return new File(dir, name + ".yml"); }
    boolean exists(String name) { return goodName(name) && file(name).isFile(); }

    List<String> names() {
        String[] f = dir.list((d, n) -> n.endsWith(".yml"));
        return f == null ? List.of() : Arrays.stream(f).map(n -> n.substring(0, n.length() - 4)).sorted().toList();
    }

    /** Null when there is no such show, or when the file is not YAML (then that is in {@code problems}). */
    Show load(String name, List<String> problems) {
        if (!exists(name)) { problems.add("show '" + name + "' bestaat niet"); return null; }
        try {
            Object o = new Yaml(new SafeConstructor(new LoaderOptions())).load(Files.readString(file(name).toPath()));
            if (o != null && !(o instanceof Map)) { problems.add(name + ".yml is geen show"); return null; }
            return Show.read(name, o == null ? null : Show.copy((Map<?, ?>) o), problems);
        } catch (Exception e) {
            problems.add(name + ".yml kan niet gelezen worden: " + String.valueOf(e.getMessage()).lines().limit(3).reduce("", (a, b) -> a + " " + b.trim()));
            return null;
        }
    }

    /** @return an error message, or null when it worked */
    String save(Show s) {
        if (!goodName(s.name)) return "naam mag alleen a-z, 0-9, - en _ hebben";
        DumperOptions o = new DumperOptions();
        o.setDefaultFlowStyle(DumperOptions.FlowStyle.AUTO);
        o.setWidth(400);
        try {
            Files.createDirectories(dir.toPath());
            if (file(s.name).isFile()) backup(s.name);
            Files.writeString(file(s.name).toPath(), HEAD + new Yaml(new Representer(o), o).dump(s.write()), StandardCharsets.UTF_8);
            return null;
        } catch (IOException e) {
            plugin.getLogger().warning("show " + s.name + " opslaan: " + e);
            return "opslaan mislukt: " + e.getMessage();
        }
    }

    private void backup(String name) throws IOException { Files.copy(file(name).toPath(), new File(dir, name + ".yml.bak").toPath(), StandardCopyOption.REPLACE_EXISTING); }

    /** The file goes, the backup stays. */
    String delete(String name) {
        if (!exists(name)) return "show '" + name + "' bestaat niet";
        try { backup(name); Files.delete(file(name).toPath()); return null; }
        catch (IOException e) { return "verwijderen mislukt: " + e.getMessage(); }
    }
}
