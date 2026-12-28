package nl.kmc.pyro.effects;

import nl.kmc.pyro.engine.*;
import nl.kmc.pyro.engine.Effect.Pattern.Shot;

import java.util.ArrayList;
import java.util.List;

import static nl.kmc.pyro.effects.Make.*;
import static nl.kmc.pyro.engine.EffectInfo.Group.PATTERN;

/** H. How the shots of one launcher are laid out, and shells that open more than once. */
final class Patterns {

    private Patterns() { }

    private static final ParamSpec EFFECT = ParamSpec.text("effect", ParamSpec.Type.EFFECT, "comet", "wat er wordt afgeschoten; de parameters van dat effect mogen er gewoon bij");
    private static ParamSpec angle(double a) { return ParamSpec.num("angle", a, 0, 80, "hoek van de buitenste schoten (graden)"); }
    private static ParamSpec gap(int t) { return ParamSpec.num("gap", t, 0, 60, "ticks tussen twee schoten"); }
    private static ParamSpec shots(int n) { return ParamSpec.num("shots", n, 1, 60, "aantal schoten"); }
    private static ParamSpec repeat(int n) { return ParamSpec.num("repeat", n, 1, 30, "aantal keer"); }
    private static EffectInfo pat(String id, String name) { return info(id, name, PATTERN).particles("die van het gekozen effect").sounds("die van het gekozen effect"); }

    static void register(EffectLibrary lib) {
        lib.register(pattern(pat("i-shape", "I-shape").real("Alle schoten recht omhoog, na elkaar.").how("'shots' schoten zonder hoek, 'gap' ticks uit elkaar.").with(EFFECT, shots(5), gap(8)), p -> {
            List<Shot> out = new ArrayList<>();
            for (int i = 0; i < p.whole("shots"); i++) out.add(new Shot(i * p.whole("gap"), 0, 0));
            return out;
        }));
        lib.register(pattern(pat("v-shape", "V-shape").real("Steeds twee schoten tegelijk, schuin naar links en rechts.").how("Paren op -angle en +angle, 'repeat' keer.").with(EFFECT, angle(25), repeat(3), gap(12)),
                p -> rows(p, new double[]{-1, 1})));
        lib.register(pattern(pat("w-shape", "W-shape").real("Vier schoten tegelijk: twee V's in elkaar.").how("Vier hoeken: -angle, -angle/3, angle/3 en angle.").with(EFFECT, angle(33), repeat(3), gap(14)),
                p -> rows(p, new double[]{-1, -1 / 3.0, 1 / 3.0, 1})));
        lib.register(pattern(pat("fan", "Fan").real("Een waaier: veel schoten tegelijk onder verschillende hoeken.").how("'shots' schoten gelijk verdeeld van -angle tot +angle; met 'gap' groter dan 0 gaat de waaier van links naar rechts open.")
                .with(EFFECT, shots(9), angle(45), gap(0), repeat(1), ParamSpec.num("rest", 24, 1, 200, "ticks tussen twee waaiers")), p -> {
            List<Shot> out = new ArrayList<>();
            int n = p.whole("shots"), row = n * p.whole("gap") + p.whole("rest");
            for (int r = 0; r < p.whole("repeat"); r++) for (int i = 0; i < n; i++) out.add(new Shot(r * row + i * p.whole("gap"), lean(i, n, p.num("angle")), 0));
            return out;
        }));
        lib.register(pattern(pat("z-shape", "Z-shape").real("De schoten vegen heen en weer: van links naar rechts, terug, en weer heen.").how("Rijen van 'shots' schoten na elkaar, elke rij in de andere richting.").with(EFFECT, shots(7), angle(35), repeat(3), gap(3)), p -> {
            List<Shot> out = new ArrayList<>();
            int n = p.whole("shots");
            for (int r = 0; r < p.whole("repeat"); r++) for (int i = 0; i < n; i++) out.add(new Shot((r * n + i) * p.whole("gap"), lean(r % 2 == 0 ? i : n - 1 - i, n, p.num("angle")), 0));
            return out;
        }));
        lib.register(combo(info("multi-break", "Multi-break", PATTERN)
                .real("Eén bom die meerdere keren achter elkaar opengaat, elke keer een stuk verder.")
                .how("De bom opent op 'height' en vliegt door: 'breaks' keer het gekozen effect, telkens 'step' blokken hoger en in de volgende kleur uit 'colors'.")
                .particles("die van het gekozen effect")
                .with(HEIGHT.withDefault(22), SPEED, EFFECT.withDefault("peony"), ParamSpec.num("breaks", 3, 2, 10, "aantal explosies"), gap(9), ParamSpec.num("step", 5, 0, 20, "blokken tussen twee explosies"), COLORS.withDefault("red,white,blue"), VOLUME), l -> {
            Effect what = l.other("effect");
            if (!(what instanceof Effect.Shell)) throw new IllegalArgumentException("multi-break: '" + what.info().id + "' gaat niet open in de lucht");
            String[] colors = l.params.text("colors").split(",");
            double[] d = l.direction();
            l.shell(b -> {
                for (int i = 0; i < l.params.whole("breaks"); i++) {
                    int n = i;
                    double far = i * l.params.num("step");
                    l.sky.after(i * l.params.whole("gap"), () -> l.openAt(what, b.x + d[0] * far, b.y + d[1] * far, b.z + d[2] * far, "colors", colors[n % colors.length].trim()));
                }
            });
        }));
        lib.register(combo(info("salvo", "Salvo / Finale", PATTERN)
                .real("De finale: steeds sneller en voller, tot de hele lucht vol is, en dan een paar harde klappen.")
                .how("'shots' keer het gekozen effect met willekeurige hoek en hoogte; de tussentijd wordt steeds korter. Daarna 'final-shots' keer 'finish'.")
                .particles("die van het gekozen effect")
                .with(EFFECT.withDefault("brocade"), shots(18), angle(30), ParamSpec.num("over", 100, 10, 1200, "ticks van het eerste tot het laatste schot"), HEIGHT, COLORS.withDefault("gold,red,white,blue"),
                        ParamSpec.text("finish", ParamSpec.Type.EFFECT, "titanium-salute", "effect van de slotklappen (leeg = geen)"), ParamSpec.num("final-shots", 4, 0, 20, "aantal slotklappen")), l -> {
            Effect what = l.other("effect");
            Effect finish = l.params.text("finish").isEmpty() ? null : l.other("finish");
            String[] colors = l.params.text("colors").split(",");
            int n = l.params.whole("shots"), over = l.params.whole("over");
            double a = l.params.num("angle");
            for (int i = 0; i < n; i++) {
                String color = colors[i % colors.length].trim();
                double lean = (l.sky.rnd.nextDouble() * 2 - 1) * a, h = l.params.num("height") * (0.75 + 0.4 * l.sky.rnd.nextDouble());
                l.sky.after((int) (over * Math.sqrt((double) i / n)), () -> what.fire(l.leaning(what, lean, 0, "colors", color, "height", clampHeight(h))));
            }
            if (finish != null) for (int i = 0; i < l.params.whole("final-shots"); i++) {
                double lean = lean(i, l.params.whole("final-shots"), a * 0.7);
                l.sky.after(over + 8 + i * 3, () -> finish.fire(l.leaning(finish, lean, 0, "height", l.params.num("height"))));
            }
        }));
    }

    private static double clampHeight(double h) { return Math.max(3, Math.min(120, h)); }

    private static double lean(int i, int n, double angle) { return n == 1 ? 0 : (2.0 * i / (n - 1) - 1) * angle; }

    private static List<Shot> rows(Params p, double[] parts) {
        List<Shot> out = new ArrayList<>();
        for (int r = 0; r < p.whole("repeat"); r++) for (double q : parts) out.add(new Shot(r * p.whole("gap"), q * p.num("angle"), 0));
        return out;
    }
}
