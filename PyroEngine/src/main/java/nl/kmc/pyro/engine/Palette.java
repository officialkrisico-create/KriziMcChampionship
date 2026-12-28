package nl.kmc.pyro.engine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The colours of an effect, written as text:
 * <pre>
 *   red               every star red
 *   red,blue          half of the stars red, half blue
 *   red&gt;gold&gt;white    every star goes from red over gold to white during its life
 *   red&gt;dark&gt;blue     a ghost: red, then invisible, then blue
 *   #ff8800           any RGB colour
 * </pre>
 * Instead of a colour you can write the name of a palette (built in, or from {@code palettes} in config.yml).
 */
public final class Palette {

    private static final Map<String, Integer> COLORS = new LinkedHashMap<>();
    private static final Map<String, String> BUILT_IN = new LinkedHashMap<>();
    private static final Map<String, String> CUSTOM = new ConcurrentHashMap<>();

    static {
        Object[] c = {"red", 0xFF2A1E, "orange", 0xFF8A1E, "amber", 0xFFB02E, "yellow", 0xFFE93B, "lemon", 0xFFFF7A, "lime", 0xA8FF3B, "green", 0x35E04A,
                "aqua", 0x35F0E0, "cyan", 0x2AC8FF, "blue", 0x3A5BFF, "purple", 0x9A3BFF, "magenta", 0xFF3BE0, "pink", 0xFF86C0, "white", 0xFFFFFF,
                "gold", 0xFFC24A, "brocade", 0xFFA63A, "silver", 0xE4ECF5, "charcoal", 0xC8641E, "dark", ColorRun.DARK};
        for (int i = 0; i < c.length; i += 2) COLORS.put((String) c[i], (Integer) c[i + 1]);
        BUILT_IN.put("rainbow", "red,orange,yellow,green,cyan,blue,purple");
        BUILT_IN.put("kamuro", "gold>gold>charcoal");
        BUILT_IN.put("fire", "yellow>orange>red");
        BUILT_IN.put("ice", "white>cyan>blue");
        BUILT_IN.put("autumn", "orange,amber,red,yellow");
        BUILT_IN.put("ghost", "red>dark>blue");
        BUILT_IN.put("royal", "purple,gold");
    }

    private final List<ColorRun> runs;

    public Palette(List<ColorRun> runs) { this.runs = List.copyOf(runs); }

    public ColorRun pick(int i) { return runs.get(Math.floorMod(i, runs.size())); }
    public int size() { return runs.size(); }

    /** @throws IllegalArgumentException with a clear Dutch message when the text is not a colour */
    public static Palette parse(String text) { return new Palette(runs(text, 0)); }

    private static List<ColorRun> runs(String text, int depth) {
        if (text == null || text.isBlank()) throw new IllegalArgumentException("geen kleur opgegeven");
        if (depth > 4) throw new IllegalArgumentException("palet verwijst naar zichzelf: " + text);
        List<ColorRun> out = new ArrayList<>();
        for (String part : text.toLowerCase(Locale.ROOT).split(",")) {
            String p = part.trim();
            String named = CUSTOM.containsKey(p) ? CUSTOM.get(p) : BUILT_IN.get(p);
            if (named != null) { out.addAll(runs(named, depth + 1)); continue; }
            String[] stops = p.split(">");
            int[] rgb = new int[stops.length];
            for (int i = 0; i < stops.length; i++) rgb[i] = color(stops[i].trim());
            if (stops.length == 0 || java.util.Arrays.stream(rgb).allMatch(x -> x == ColorRun.DARK)) throw new IllegalArgumentException("'" + p + "' is nooit zichtbaar");
            out.add(new ColorRun(rgb));
        }
        return out;
    }

    private static int color(String s) {
        if (s.matches("#[0-9a-f]{6}")) return Integer.parseInt(s.substring(1), 16);
        Integer c = COLORS.get(s);
        if (c == null) throw new IllegalArgumentException("onbekende kleur '" + s + "'");
        return c;
    }

    /** Adds the palettes of the config; a wrong one is refused with a message. */
    public static List<String> setCustom(Map<String, String> palettes) {
        List<String> problems = new ArrayList<>();
        CUSTOM.clear();
        palettes.forEach((k, v) -> CUSTOM.put(k.toLowerCase(Locale.ROOT), v));
        for (var e : palettes.entrySet()) {
            try { parse(e.getKey()); }
            catch (IllegalArgumentException ex) { problems.add("palet " + e.getKey() + ": " + ex.getMessage()); }
        }
        return problems;
    }

    public static List<String> names() {
        List<String> out = new ArrayList<>(COLORS.keySet());
        out.addAll(BUILT_IN.keySet());
        out.addAll(CUSTOM.keySet());
        return out;
    }
}
