package nl.kmc.pyro.plugin;

import nl.kmc.pyro.engine.Effect;
import nl.kmc.pyro.engine.EffectInfo;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** What the test arena measured, and what you think of each effect. In plugins/PyroEngine/results.yml. */
final class Results {

    enum Status {
        NIET_BEGONNEN("Niet begonnen"), ONDERZOEK_AFGEROND("Onderzoek afgerond"), IN_ONTWIKKELING("In ontwikkeling"), GEIMPLEMENTEERD("Geïmplementeerd"),
        TECHNISCH_GETEST("Technisch getest"), VISUEEL_BEOORDEELD("Visueel beoordeeld"), GOEDGEKEURD("Goedgekeurd"), BEPERKT("Beperkt door Minecraft-techniek");
        final String title;
        Status(String title) { this.title = title; }
        static Status of(String s) {
            for (Status x : values()) if (x.name().equalsIgnoreCase(s.replace('-', '_'))) return x;
            return null;
        }
    }

    private static final int KEEP = 200;
    private final PyroEngine plugin;
    private final File file;
    private final YamlConfiguration yml;

    Results(PyroEngine plugin) {
        this.plugin = plugin;
        file = new File(plugin.getDataFolder(), "results.yml");
        yml = YamlConfiguration.loadConfiguration(file);
    }

    /** Until you judged it yourself: tested by the unit tests only. Nobody but you can say it looks right. */
    Status status(Effect e) {
        Status s = Status.of(yml.getString("status." + e.info().id + ".is", ""));
        return s != null ? s : e.info().likeness == EffectInfo.Likeness.INTERPRETATION ? Status.BEPERKT : Status.TECHNISCH_GETEST;
    }

    String note(Effect e) { return yml.getString("status." + e.info().id + ".note", ""); }

    void rate(Effect e, Status s, String note, String who) {
        String at = "status." + e.info().id + ".";
        yml.set(at + "is", s.name());
        yml.set(at + "note", note);
        yml.set(at + "by", who);
        yml.set(at + "when", now());
        save();
    }

    private static String now() { return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")); }

    Map<String, Object> add(String what, PyroEngine.Run r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("when", now());
        m.put("test", what);
        m.put("ticks", r.ticks);
        if (r.cutShort) m.put("cut-short", true);
        m.put("max-stars", r.maxStars);
        m.put("peak-per-tick", r.peak);
        m.put("drawn", r.drawn);
        m.put("dropped", r.dropped);
        m.put("ms-average", Math.round(r.averageMs() * 1000) / 1000.0);
        m.put("ms-worst", Math.round(r.worstMs() * 1000) / 1000.0);
        m.put("server-ms", Math.round(Bukkit.getAverageTickTime() * 10) / 10.0);
        m.put("viewers", r.viewers);
        m.put("failed-shots", r.show.failedShots());
        m.put("errors", new ArrayList<>(r.problems()));
        List<Map<?, ?>> all = new ArrayList<>(yml.getMapList("tests"));
        all.add(m);
        while (all.size() > KEEP) all.remove(0);
        yml.set("tests", all);
        save();
        return m;
    }

    List<Map<?, ?>> tests() { return yml.getMapList("tests"); }

    void save() {
        try { yml.save(file); } catch (IOException e) { plugin.getLogger().warning("results.yml: " + e.getMessage()); }
    }
}
