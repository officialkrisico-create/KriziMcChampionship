package nl.kmc.pyro.show;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Patterns over several launchers. In a timeline: {@code choreo: crossfire} with the launchers it may use, and if you
 * like another {@code effect}, {@code shots}, {@code gap}, {@code angle} and settings of that effect.
 */
public final class Choreography {

    /** What one step of a pattern fires: delay in ticks, index of the launcher (left to right), lean, effect, own settings. */
    public record Step(int delay, int launcher, double lean, String effect, Map<String, Object> params) { }

    /** Number of launchers, shots per launcher or rounds, ticks between, angle, the chosen effect, height and colours. */
    public record Ask(int n, int shots, int gap, double angle, String effect, double height, String[] colors) { }

    interface Maker { void make(Ask a, List<Step> out); }

    /** @param choosable whether another effect makes sense */
    public record Kind(String id, String name, String help, boolean choosable, String effect, int shots, int gap, double angle, double height, String colors, int minLaunchers, Maker maker) { }

    private static final Map<String, Kind> KINDS = new LinkedHashMap<>();

    private Choreography() { }

    public static Map<String, Kind> all() { return java.util.Collections.unmodifiableMap(KINDS); }

    private static void add(String id, String name, String help, boolean choosable, String effect, int shots, int gap, double angle, double height, String colors, int min, Maker m) {
        KINDS.put(id, new Kind(id, name, help, choosable, effect, shots, gap, angle, height, colors, min, m));
    }

    private static Map<String, Object> with(Object... p) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < p.length; i += 2) m.put((String) p[i], p[i + 1]);
        return m;
    }

    private static String color(Ask a, int i) { return a.colors[Math.floorMod(i, a.colors.length)].trim(); }

    /** −1 for the left launcher, +1 for the right one, 0 in the middle. */
    private static double side(Ask a, int l) { return a.n == 1 ? 0 : 2.0 * l / (a.n - 1) - 1; }

    static {
        add("symmetrical-volley", "Symmetrical Volley", "links en rechts steeds tegelijk en gespiegeld, van buiten naar binnen", true, "comet", 3, 12, 20, 26, "gold", 2, (a, out) -> {
            int pairs = (a.n + 1) / 2;
            for (int r = 0; r < a.shots; r++) for (int p = 0; p < pairs; p++) {
                int d = (r * pairs + p) * a.gap, right = a.n - 1 - p;
                out.add(new Step(d, p, p == right ? 0 : -a.angle, a.effect, with("height", a.height, "colors", color(a, r))));
                if (right != p) out.add(new Step(d, right, a.angle, a.effect, with("height", a.height, "colors", color(a, r))));
            }
        });
        add("sequential-volley", "Sequential Volley", "de launchers vuren een voor een van links naar rechts", true, "peony", 1, 6, 0, 28, "red,orange,yellow,green,blue", 2, (a, out) -> {
            for (int r = 0; r < a.shots; r++) for (int l = 0; l < a.n; l++) out.add(new Step((r * a.n + l) * a.gap, l, 0, a.effect, with("height", a.height, "colors", color(a, l))));
        });
        add("alternating-volley", "Alternating Volley", "de even en de oneven launchers om en om", true, "chrysanthemum", 4, 14, 0, 28, "gold,cyan", 2, (a, out) -> {
            for (int r = 0; r < a.shots; r++) for (int l = r % 2; l < a.n; l += 2) out.add(new Step(r * a.gap, l, 0, a.effect, with("height", a.height, "colors", color(a, r))));
        });
        add("fan-sequence", "Fan Sequence", "op elke launcher een waaier, een voor een, met van links naar rechts opengaande schoten", true, "comet", 7, 2, 40, 24, "silver,gold", 1, (a, out) -> {
            for (int l = 0; l < a.n; l++) for (int i = 0; i < a.shots; i++)
                out.add(new Step((l * a.shots + i) * a.gap, l, a.shots == 1 ? 0 : (2.0 * i / (a.shots - 1) - 1) * a.angle, a.effect, with("height", a.height, "colors", color(a, l))));
        });
        add("multi-height-burst", "Multi-Height Burst", "lagen boven elkaar die op hetzelfde moment openen", true, "peony", 3, 0, 0, 38, "red,white,blue", 1, (a, out) -> {
            int longest = nl.kmc.pyro.engine.Launch.riseTicks(a.height, 1);
            for (int i = 0; i < a.shots; i++) {
                double h = Math.max(3, a.height * (0.45 + 0.55 * (i + 1) / a.shots));
                for (int l = 0; l < a.n; l++) out.add(new Step(longest - nl.kmc.pyro.engine.Launch.riseTicks(h, 1) + i * a.gap, l, 0, a.effect, with("height", h, "colors", color(a, i))));
            }
        });
        add("double-ring-sequence", "Double Ring Sequence", "dubbele ringen na elkaar van buiten naar het midden, elke ronde een andere kleur", false, "double-ring", 2, 12, 0, 28, "red,cyan,magenta,gold", 1, (a, out) -> {
            int pairs = (a.n + 1) / 2;
            for (int r = 0; r < a.shots; r++) for (int p = 0; p < pairs; p++) {
                int d = (r * pairs + p) * a.gap;
                String c = color(a, 2 * (r * pairs + p)) + "," + color(a, 2 * (r * pairs + p) + 1);
                out.add(new Step(d, p, 0, a.effect, with("height", a.height, "colors", c)));
                if (a.n - 1 - p != p) out.add(new Step(d, a.n - 1 - p, 0, a.effect, with("height", a.height, "colors", c)));
            }
        });
        add("crossfire", "Crossfire", "de linker launchers schieten naar rechts en omgekeerd, zodat de schoten elkaar kruisen", true, "comet", 5, 8, 35, 28, "red,blue", 2, (a, out) -> {
            for (int r = 0; r < a.shots; r++) for (int l = 0; l < a.n; l++) {
                double s = side(a, l);
                if (s == 0) continue;
                out.add(new Step(r * a.gap, l, -Math.signum(s) * a.angle, a.effect, with("height", a.height, "colors", color(a, s < 0 ? 0 : 1))));
            }
        });
        add("golden-waterfall", "Golden Waterfall", "een gouden waterval over de hele breedte, met een wilg erboven", false, "waterfall", 1, 0, 0, 22, "gold>charcoal", 1, (a, out) -> {
            for (int l = 0; l < a.n; l++) {
                out.add(new Step(0, l, 0, a.effect, with("height", a.height, "colors", color(a, 0))));
                if (l % 2 == 0) out.add(new Step(50 + l * 6, l, 0, "willow", with("height", Math.min(120, a.height + 12), "colors", color(a, 0))));
            }
        });
        add("finale-barrage", "Finale Barrage", "alle launchers steeds sneller door elkaar, met kometen eronder en harde klappen aan het eind", true, "brocade", 6, 24, 25, 32, "gold,red,white,blue", 1, (a, out) -> {
            int total = Math.max(10, a.shots * a.gap);
            for (int r = 0; r < a.shots; r++) for (int l = 0; l < a.n; l++) {
                double part = (r + (l * 7 % a.n) / (double) a.n) / a.shots;
                int d = (int) (total * Math.sqrt(part));
                out.add(new Step(d, l, a.angle * Math.sin(r * 2.4 + l * 1.7), a.effect, with("height", Math.max(3, Math.min(120, a.height * (0.8 + 0.35 * ((r * 3 + l) % 4) / 3))), "colors", color(a, r + l))));
                if (r % 2 == 0) out.add(new Step(d + 5, l, -a.angle * side(a, l), "comet", with("height", a.height * 0.6, "colors", "silver")));
            }
            for (int l = 0; l < a.n; l++) out.add(new Step(total + 10 + l * 3, l, 0, "titanium-salute", with("height", a.height)));
        });
        add("multi-color-finale", "Multi-Color Finale", "golven over alle launchers, elke golf een andere kleur en hoger, en als slot alles in regenboog", true, "peony", 5, 18, 12, 24, "red,orange,yellow,green,cyan,purple", 1, (a, out) -> {
            for (int r = 0; r < a.shots; r++) for (int l = 0; l < a.n; l++)
                out.add(new Step(r * a.gap, l, a.angle * side(a, l), a.effect, with("height", Math.min(120, a.height + 3 * r), "colors", color(a, r))));
            for (int l = 0; l < a.n; l++) out.add(new Step(a.shots * a.gap + 10, l, 0, "chrysanthemum", with("height", Math.min(120, a.height + 3 * a.shots), "size", 13, "colors", "rainbow", "detail", "crackling")));
        });
    }
}
