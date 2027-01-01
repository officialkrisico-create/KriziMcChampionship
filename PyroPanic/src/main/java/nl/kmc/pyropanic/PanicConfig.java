package nl.kmc.pyropanic;

import nl.kmc.pyropanic.Director.*;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.*;

/** Reads the config; a mistake is reported and that part is skipped. */
final class PanicConfig {

    record Look(Material block, String color, String effect) { }

    final Settings settings;
    final List<Template> waves = new ArrayList<>();
    final Map<Pattern, Look> looks = new EnumMap<>(Pattern.class);
    final List<String> problems = new ArrayList<>();

    PanicConfig(FileConfiguration c) {
        String level = c.getString("game.difficulty", "normal");
        if (!c.isConfigurationSection("difficulties." + level)) problems.add("game.difficulty '" + level + "' bestaat niet");
        List<Special> specials = new ArrayList<>();
        for (String s : c.getStringList("special-rounds.kinds")) { Special k = of(Special.class, s); if (k == null) problems.add("special-rounds.kinds: '" + s + "' bestaat niet"); else specials.add(k); }
        settings = new Settings(range(c, "timing.warning", 60, 20, 200), range(c, "timing.warning-per-round", 0.94, 0.5, 1), (int) range(c, "timing.min-warning", 26, 14, 200), (int) range(c, "timing.rest", 16, 0, 200),
                c.getIntegerList("timing.extra-wave-at"), range(c, "difficulties." + level + ".warning", 1, 0.5, 3), range(c, "difficulties." + level + ".density", 1, 0.3, 2),
                new Fairness.Rules(range(c, "fairness.blocks-per-tick", 0.2, 0.05, 0.28), (int) range(c, "fairness.reaction-ticks", 10, 0, 40), range(c, "fairness.min-safe-share", 0.15, 0.02, 0.9), range(c, "fairness.min-danger-share", 0.25, 0, 0.8)),
                c.getInt("special-rounds.every", 4), specials, fixed(c));
        for (Pattern p : Pattern.values()) {
            String at = "patterns." + p.name().toLowerCase(Locale.ROOT) + ".";
            Material m = Material.matchMaterial(c.getString(at + "block", ""));
            if (m == null) { problems.add(at + "block bestaat niet"); m = Material.RED_CONCRETE; }
            looks.put(p, new Look(m, c.getString(at + "color", "white"), c.getString(at + "effect", "peony")));
        }
        Map<String, ConfigurationSection> found = new LinkedHashMap<>();                         // a config from before a new wave existed gets it too
        for (var in : new org.bukkit.configuration.Configuration[]{c, c.getDefaults()}) {
            ConfigurationSection w = in == null ? null : in.getConfigurationSection("waves");
            if (w != null) for (String name : w.getKeys(false)) found.putIfAbsent(name, w.getConfigurationSection(name));
        }
        for (String name : found.keySet()) {
            ConfigurationSection s = found.get(name);
            if (s != null && s.getInt("weight", 10) <= 0) continue;
            Type type = s == null ? null : of(Type.class, s.getString("type", ""));
            if (type == null) { problems.add("waves." + name + ": type klopt niet"); continue; }
            List<Pattern> patterns = new ArrayList<>();
            for (String p : s.getStringList("patterns")) { Pattern k = of(Pattern.class, p); if (k == null) problems.add("waves." + name + ": patroon '" + p + "' bestaat niet"); else patterns.add(k); }
            if (patterns.isEmpty()) { problems.add("waves." + name + ": geen patronen"); continue; }
            waves.add(new Template(name, type, patterns, s.getInt("from", 1), s.getInt("to", 999), s.getInt("weight", 1), Math.min(8, s.getInt("hits", 2)), Math.max(10, s.getInt("gap", 24)), s.getBoolean("rare")));
        }
        if (waves.isEmpty()) problems.add("waves: er is geen enkele goede golf");
    }

    private double range(FileConfiguration c, String key, double def, double min, double max) {
        double v = c.getDouble(key, def);
        if (v >= min && v <= max) return v;
        problems.add(key + " moet tussen " + min + " en " + max + " liggen");
        return def;
    }

    /** Rounds that are always special. */
    private static Map<Integer, Special> fixed(FileConfiguration c) {
        Map<Integer, Special> m = new HashMap<>();
        for (Special s : List.of(Special.WIND, Special.DARK, Special.MIDNIGHT)) { int r = c.getInt("special-rounds." + s.name().toLowerCase(Locale.ROOT) + "-round", 0); if (r > 0) m.put(r, s); }
        return m;
    }

    static <E extends Enum<E>> E of(Class<E> type, String name) {
        try { return Enum.valueOf(type, name.trim().toUpperCase(Locale.ROOT).replace('-', '_')); } catch (IllegalArgumentException e) { return null; }
    }
}
