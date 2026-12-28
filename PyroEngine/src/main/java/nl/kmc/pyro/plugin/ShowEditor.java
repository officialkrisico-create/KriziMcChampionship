package nl.kmc.pyro.plugin;

import nl.kmc.pyro.show.Show;
import nl.kmc.pyro.show.ShowCompiler;

import java.util.*;

/** Changes to a show, for the command and the menus alike. Every change is checked, saved and can be undone. Lines count from 1. */
final class ShowEditor {

    private static final int STEPS = 30;
    private final PyroEngine plugin;
    private final Map<String, Deque<Show>> before = new HashMap<>();

    ShowEditor(PyroEngine plugin) { this.plugin = plugin; }

    Show load(String name) {
        List<String> wrong = new ArrayList<>();
        Show s = plugin.shows().load(name, wrong);
        if (s == null) throw new IllegalArgumentException(String.join("; ", wrong));
        return s;
    }

    Map<String, Object> line(Show s, int nr) {
        if (nr < 1 || nr > s.timeline.size()) throw new IllegalArgumentException("Regel " + nr + " bestaat niet (1 tot " + s.timeline.size() + ").");
        return s.timeline.get(nr - 1);
    }

    private interface Change { String on(Show s); }

    private String change(String name, Change c) {
        Show s = load(name), old = s.copy(name);
        int mistakes = plugin.compile(old, List.of()).errors().size();
        String text = c.on(s);
        ShowCompiler.Result r = plugin.compile(s, List.of());
        if (r.errors().size() > mistakes) throw new IllegalArgumentException("Niet bewaard: " + r.errors().get(r.errors().size() - 1));
        String e = plugin.shows().save(s);
        if (e != null) throw new IllegalArgumentException(e);
        Deque<Show> d = before.computeIfAbsent(name, k -> new ArrayDeque<>());
        d.push(old);
        while (d.size() > STEPS) d.removeLast();
        return text;
    }

    private static Map<String, Object> tidy(Map<String, Object> m) {
        Map<String, Object> out = new LinkedHashMap<>();
        m.forEach((k, v) -> {
            String t = String.valueOf(v);
            if (k.equals("launchers") && t.contains(",")) out.put(k, new ArrayList<>(List.of(t.split(","))));
            else if (t.matches("-?\\d{1,8}")) out.put(k, Integer.parseInt(t));
            else if (t.matches("-?\\d{1,8}\\.\\d+")) out.put(k, Double.parseDouble(t));
            else if (t.equals("true") || t.equals("false")) out.put(k, Boolean.parseBoolean(t));
            else out.put(k, v);
        });
        return out;
    }

    String add(String name, Map<String, Object> l) {
        return change(name, s -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("at", l.getOrDefault("at", end(s)));
            m.putAll(l);
            s.timeline.add(tidy(m));
            return "Regel " + sort(s, s.timeline.get(s.timeline.size() - 1)) + " toegevoegd.";
        });
    }

    /** One second after the last line. */
    private Object end(Show s) {
        int last = s.timeline.stream().mapToInt(m -> at(s, m)).max().orElse(-20);
        return last + 20;
    }

    static int at(Show s, Map<String, Object> m) { try { return s.ticks(m.getOrDefault("at", 0), true); } catch (IllegalArgumentException e) { return 0; } }

    /** Keeps the timeline in order; returns the new number of a line. */
    private static int sort(Show s, Map<String, Object> line) {
        s.timeline.sort(Comparator.comparingInt(m -> at(s, m)));
        for (int i = 0; i < s.timeline.size(); i++) if (s.timeline.get(i) == line) return i + 1;
        return 0;
    }

    /** Setting another effect, choreo or part drops the settings that belonged to the old one. */
    String set(String name, int nr, Map<String, Object> values) {
        return change(name, s -> {
            Map<String, Object> l = line(s, nr);
            for (String kind : List.of("effect", "choreo", "part")) if (values.containsKey(kind) && !String.valueOf(values.get(kind)).equals(String.valueOf(l.get(kind)))
                    && !(kind.equals("effect") && l.containsKey("choreo")))
                l.keySet().removeIf(k -> !Set.of("at", "launcher", "launchers", "lean", "repeat", "every", "mirror", "note").contains(k));
            if (values.containsKey("launchers")) l.remove("launcher");
            if (values.containsKey("launcher")) l.remove("launchers");
            l.putAll(tidy(values));
            return "Regel " + sort(s, l) + " aangepast.";
        });
    }

    String unset(String name, int nr, String key) {
        return change(name, s -> { if (line(s, nr).remove(key) == null) throw new IllegalArgumentException("'" + key + "' staat niet in regel " + nr); return "'" + key + "' weer standaard."; });
    }

    String delete(String name, int nr) { return change(name, s -> { line(s, nr); s.timeline.remove(nr - 1); return "Regel " + nr + " verwijderd."; }); }

    String duplicate(String name, int nr, String at) {
        return change(name, s -> {
            Map<String, Object> c = new LinkedHashMap<>(line(s, nr));
            c.put("at", at != null ? at : at(s, c) + 20);
            c = tidy(c);
            s.timeline.add(nr, c);
            return "Gekopieerd naar regel " + sort(s, c) + ".";
        });
    }

    /** @param values null to delete it */
    String launcher(String name, String which, Map<String, Object> values) {
        return change(name, s -> {
            if (values == null) {
                if (s.launchers.remove(which) == null) throw new IllegalArgumentException("Launcher '" + which + "' bestaat niet.");
                return "Launcher verwijderd.";
            }
            if (!ShowFiles.goodName(which)) throw new IllegalArgumentException("Naam mag alleen a-z, 0-9, - en _ hebben.");
            s.launchers.computeIfAbsent(which, k -> new LinkedHashMap<>()).putAll(tidy(values));
            return "Launcher '" + which + "' bewaard.";
        });
    }

    String head(String name, String what, String value) {
        return change(name, s -> {
            switch (what) {
                case "music" -> s.music = value.equals("none") ? "" : value;
                default -> {
                    double d;
                    try { d = Double.parseDouble(value); } catch (NumberFormatException e) { throw new IllegalArgumentException("'" + value + "' is geen getal"); }
                    if (what.equals("bpm") && !(d >= 0 && d <= 400) || !(Math.abs(d) <= 600)) throw new IllegalArgumentException("'" + value + "' is te groot of te klein");
                    if (what.equals("bpm")) s.bpm = d; else s.offset = d;
                }
            }
            return what + " is nu " + value + ".";
        });
    }

    String undo(String name) {
        Deque<Show> d = before.get(name);
        if (d == null || d.isEmpty()) throw new IllegalArgumentException("Er is niets om ongedaan te maken.");
        String e = plugin.shows().save(d.pop());
        if (e != null) throw new IllegalArgumentException(e);
        return "Laatste wijziging teruggedraaid.";
    }
}
