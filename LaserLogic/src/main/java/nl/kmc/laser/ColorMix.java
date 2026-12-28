package nl.kmc.laser;

import java.util.Collection;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/**
 * Additive light mixing for the mixer: red, green and blue are the primaries; YELLOW = red + green, PURPLE = red + blue,
 * CYAN = green + blue and WHITE = all three. Colours outside this system (ORANGE, ...) cannot be mixed.
 */
public final class ColorMix {

    private ColorMix() { }

    /** The primaries a colour is made of ("R", "G", "B"), or null when it is not part of the mixing system. */
    static Set<Character> parts(String color) {
        if (color == null) return null;
        Set<Character> s = new TreeSet<>();
        switch (color.toUpperCase(Locale.ROOT)) {
            case "RED" -> s.add('R');
            case "GREEN" -> s.add('G');
            case "BLUE" -> s.add('B');
            case "YELLOW" -> { s.add('R'); s.add('G'); }
            case "PURPLE", "MAGENTA" -> { s.add('R'); s.add('B'); }
            case "CYAN" -> { s.add('G'); s.add('B'); }
            case "WHITE" -> { s.add('R'); s.add('G'); s.add('B'); }
            default -> { return null; }
        }
        return s;
    }

    /** The colour name for a set of primaries. */
    static String name(Set<Character> p) {
        boolean r = p.contains('R'), g = p.contains('G'), b = p.contains('B');
        if (r && g && b) return "WHITE";
        if (r && g) return "YELLOW";
        if (r && b) return "PURPLE";
        if (g && b) return "CYAN";
        if (r) return "RED";
        if (g) return "GREEN";
        return "BLUE";
    }

    /** What a mixer makes of the colours that reach it; null when fewer than two beams arrive or one of the colours cannot be mixed. */
    public static String mix(Collection<String> colors) {
        if (colors == null) return null;
        Set<String> distinct = new TreeSet<>();
        for (String c : colors) if (c != null) distinct.add(c.toUpperCase(Locale.ROOT));
        if (distinct.size() < 2) return null;
        Set<Character> all = new TreeSet<>();
        for (String c : distinct) {
            Set<Character> p = parts(c);
            if (p == null) return null;
            all.addAll(p);
        }
        return name(all);
    }
}
