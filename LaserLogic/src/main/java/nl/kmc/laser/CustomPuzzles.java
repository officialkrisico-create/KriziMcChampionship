package nl.kmc.laser;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The puzzles made in the editor, kept in {@code plugins/LaserLogic/puzzles-custom.yml} next to the ones in config.yml (a config update never touches them). */
public final class CustomPuzzles {

    private CustomPuzzles() { }

    public static File file(File dataFolder) { return new File(dataFolder, "puzzles-custom.yml"); }

    /** The saved puzzles as maps; an empty list when there is no file. */
    public static List<Map<?, ?>> load(File file) {
        List<Map<?, ?>> out = new ArrayList<>();
        if (file == null || !file.isFile()) return out;
        for (Map<?, ?> m : YamlConfiguration.loadConfiguration(file).getMapList("puzzles")) out.add(m);
        return out;
    }

    /** Adds the puzzle, or replaces the one with the same id. */
    public static void save(File file, Map<String, Object> puzzle) throws IOException {
        Map<String, Map<?, ?>> byId = new LinkedHashMap<>();
        for (Map<?, ?> m : load(file)) byId.put(String.valueOf(m.get("id")), m);
        byId.put(String.valueOf(puzzle.get("id")), puzzle);
        write(file, byId);
    }

    /** Removes a puzzle; false when there was none with that id. */
    public static boolean delete(File file, String id) throws IOException {
        Map<String, Map<?, ?>> byId = new LinkedHashMap<>();
        for (Map<?, ?> m : load(file)) byId.put(String.valueOf(m.get("id")), m);
        if (byId.remove(id) == null) return false;
        write(file, byId);
        return true;
    }

    private static void write(File file, Map<String, Map<?, ?>> byId) throws IOException {
        YamlConfiguration y = new YamlConfiguration();
        y.set("puzzles", new ArrayList<>(byId.values()));
        File parent = file.getParentFile();
        if (parent != null) parent.mkdirs();
        y.save(file);
    }
}
