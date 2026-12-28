package nl.kmc.pyro.show;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A show as it is written in a file: launchers, reusable parts and a timeline. This class only holds and rewrites
 * the text; {@link ShowCompiler} makes shots of it and says what is wrong with it. Everything is a plain map, so a
 * line that nobody understands is kept when the show is saved.
 */
public final class Show {

    /** Where shots come from, relative to the middle of the show: x to the right, y up, z towards the audience. */
    public record Launcher(String name, double x, double y, double z, double lean, double forward) { }

    public String name;
    /** Beats per minute and the second at which beat 0 falls; only needed when times are written in beats. */
    public double bpm, offset;
    /** Sound to play along: "kmc:music.finale" or a name from the resource pack; "" for none. */
    public String music = "";
    public Object musicAt = 0;
    public final Map<String, Map<String, Object>> launchers = new LinkedHashMap<>();
    public final Map<String, List<Map<String, Object>>> parts = new LinkedHashMap<>();
    public final List<Map<String, Object>> timeline = new ArrayList<>();

    public Show(String name) { this.name = name; }

    @SuppressWarnings("unchecked")
    public static Show read(String name, Map<String, Object> m, List<String> problems) {
        Show s = new Show(name);
        if (m == null) return s;
        s.bpm = number(m.get("bpm"), 0, "bpm", problems);
        s.offset = number(m.get("offset"), 0, "offset", problems);
        s.music = m.get("music") == null ? "" : String.valueOf(m.get("music"));
        s.musicAt = m.getOrDefault("music-at", 0);
        if (m.get("launchers") instanceof Map<?, ?> l) l.forEach((k, v) -> {
            if (v instanceof Map<?, ?> one) s.launchers.put(String.valueOf(k), copy(one));
            else problems.add("launcher '" + k + "': verwacht x, y, z");
        });
        if (m.get("parts") instanceof Map<?, ?> p) p.forEach((k, v) -> s.parts.put(String.valueOf(k), lines(v, "deel '" + k + "'", problems)));
        s.timeline.addAll(lines(m.get("timeline"), "timeline", problems));
        return s;
    }

    private static double number(Object o, double def, String what, List<String> problems) {
        if (o == null) return def;
        try { return Double.parseDouble(String.valueOf(o)); }
        catch (NumberFormatException e) { problems.add(what + ": '" + o + "' is geen getal"); return def; }
    }

    private static List<Map<String, Object>> lines(Object o, String where, List<String> problems) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (o == null) return out;
        if (!(o instanceof List<?> l)) { problems.add(where + ": verwacht een lijst met regels"); return out; }
        int nr = 0;
        for (Object e : l) {
            nr++;
            if (e instanceof Map<?, ?> m) out.add(copy(m));
            else problems.add(where + " regel " + nr + ": verwacht 'at: ..., effect: ...'");
        }
        return out;
    }

    public static Map<String, Object> copy(Map<?, ?> m) {
        Map<String, Object> out = new LinkedHashMap<>();
        m.forEach((k, v) -> out.put(String.valueOf(k), v));
        return out;
    }

    public Map<String, Object> write() {
        Map<String, Object> m = new LinkedHashMap<>();
        if (bpm > 0) { m.put("bpm", bpm); m.put("offset", offset); }
        if (!music.isBlank()) { m.put("music", music); m.put("music-at", musicAt); }
        m.put("launchers", new LinkedHashMap<>(launchers));
        if (!parts.isEmpty()) m.put("parts", new LinkedHashMap<>(parts));
        m.put("timeline", new ArrayList<>(timeline));
        return m;
    }

    public Show copy(String as) { return read(as, deep(write()), new ArrayList<>()); }

    @SuppressWarnings("unchecked")
    private static <T> T deep(T o) {
        if (o instanceof Map<?, ?> m) { Map<String, Object> c = new LinkedHashMap<>(); m.forEach((k, v) -> c.put(String.valueOf(k), deep(v))); return (T) c; }
        if (o instanceof List<?> l) { List<Object> c = new ArrayList<>(); for (Object e : l) c.add(deep(e)); return (T) c; }
        return o;
    }

    /**
     * A moment or duration in ticks. {@code 40} = 40 ticks, {@code 2s} = 2 seconds, {@code 1:30} = 1 minute 30,
     * {@code 16b} = beat 16 of the music (needs bpm).
     *
     * @param moment true for a moment (beats then count from {@code offset}), false for a duration
     */
    public int ticks(Object raw, boolean moment) {
        String s = String.valueOf(raw).trim().toLowerCase(Locale.ROOT).replace(" ", "");
        double sec;
        try {
            if (s.contains(":")) {
                String[] p = s.split(":", 2);
                sec = Integer.parseInt(p[0]) * 60 + Double.parseDouble(p[1]);
            } else if (s.endsWith("b")) {
                if (bpm <= 0) throw new IllegalArgumentException("'" + raw + "' is in tellen, maar de show heeft geen bpm");
                sec = Double.parseDouble(s.substring(0, s.length() - 1)) * 60 / bpm + (moment ? offset : 0);
            } else if (s.endsWith("s")) sec = Double.parseDouble(s.substring(0, s.length() - 1));
            else sec = Double.parseDouble(s.endsWith("t") ? s.substring(0, s.length() - 1) : s) / 20;
        } catch (NumberFormatException e) { throw new IllegalArgumentException("tijd '" + raw + "' klopt niet (goed: 40, 2s, 1:30 of 16b)"); }
        if (!(sec >= 0 && sec <= 3600)) throw new IllegalArgumentException("tijd '" + raw + "' moet tussen 0 en 1 uur liggen");
        return (int) Math.round(sec * 20);
    }
}
