package nl.kmc.pyro.effects;

import nl.kmc.pyro.engine.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleFunction;

import static nl.kmc.pyro.effects.Make.*;
import static nl.kmc.pyro.engine.EffectInfo.Group.SHAPE;

/** E. Shells that draw a figure. Flat figures stand upright and face the audience. */
final class Shapes {

    private Shapes() { }

    private static final ParamSpec TILT = ParamSpec.num("tilt", 70, -90, 90, "stand van de ring (0 = plat, 90 = rechtop)");

    static void register(EffectLibrary lib) {
        lib.register(shell(info("ring", "Ring", SHAPE)
                .real("Eén zuivere cirkel van sterren die steeds groter wordt.")
                .how("Sterren op gelijke hoeken in een vlak dat naar het publiek kantelt; alle sterren even snel.")
                .with(SHELL).with(TILT).def("stars", 40, "colors", "cyan"), b -> {
            b.bang();
            ring(b, b.count("stars"), 1, b.params.num("tilt"), 0, 0);
        }));
        lib.register(shell(info("double-ring", "Double Ring", SHAPE)
                .real("Twee cirkels tegelijk, vaak gekruist en in twee kleuren.")
                .how("Twee even grote ringen die elkaar kruisen onder 'cross-angle' graden, elk een eigen kleur.")
                .with(SHELL).with(TILT.withDefault(18), ParamSpec.num("cross-angle", 80, 5, 90, "hoek tussen de ringen")).def("stars", 72, "colors", "red,white"), b -> {
            b.bang();
            int n = b.count("stars") / 2;
            double half = b.params.num("cross-angle") / 2;
            ring(b, n, 1, b.params.num("tilt"), half, 0);
            ring(b, n, 1, b.params.num("tilt"), -half, 1);
        }));
        flat(lib, "heart", "Heart", "Een hart dat rechtop in de lucht staat.", "De bekende hartkromme (sin³), gelijkmatig langs de lijn verdeeld.", 44, "red",
                line(t -> { double a = t * 2 * Math.PI, s = Math.sin(a); return p(s * s * s, (13 * Math.cos(a) - 5 * Math.cos(2 * a) - 2 * Math.cos(3 * a) - Math.cos(4 * a) + 2.5) / 16); }));
        lib.register(shell(info("smiley", "Smiley", SHAPE)
                .real("Een lachend gezicht: een ring met twee ogen en een mond.")
                .how("Een rechtopstaande ring plus twee ogen (dikke sterren) en een boog; ogen en mond in de tweede kleur.")
                .with(SHELL).def("stars", 60, "colors", "yellow,white"), b -> {
            b.bang();
            int n = b.count("stars");
            draw(b, spread(line(t -> p(Math.cos(t * 2 * Math.PI), Math.sin(t * 2 * Math.PI))), n * 3 / 5, true), 0, 1);
            draw(b, spread(line(t -> { double a = Math.PI * (1.18 + 0.64 * t); return p(0.62 * Math.cos(a), 0.62 * Math.sin(a)); }), n * 3 / 10, false), 1, 1);
            draw(b, List.of(p(-0.33, 0.32), p(0.33, 0.32)), 1, 4);
        }));
        flat(lib, "star", "Star", "Een vijfpuntige ster.", "Tien hoekpunten (buiten 1, binnen 0,4), sterren gelijk over de lijnen verdeeld.", 60, "gold", corners(star(5, 0.4)));
        lib.register(shell(info("saturn", "Saturn", SHAPE)
                .real("Een bol met een ring eromheen, zoals de planeet.")
                .how("Een kleine bol (helft van de straal) en een schuine ring op de volle straal in de tweede kleur.")
                .with(SHELL).with(TILT.withDefault(12)).def("stars", 96, "colors", "gold,cyan"), b -> {
            b.bang();
            int n = b.count("stars");
            for (double[] d : b.sphere(n * 3 / 5)) b.star(d, 0.5).color = b.params.colors().pick(0);
            ring(b, n * 2 / 5, 1.1, b.params.num("tilt"), 20, 1);
        }));
        lib.register(shell(info("bowtie", "Bowtie", SHAPE)
                .real("Een strik: twee driehoeken met de punten tegen elkaar en een knoop in het midden.")
                .how("Twee gesloten driehoeken die elkaar in het midden raken; de knoop is een klein groepje in de tweede kleur.")
                .with(SHELL).def("stars", 60, "colors", "magenta,white"), b -> {
            b.bang();
            int n = b.count("stars");
            draw(b, spread(corners(List.of(p(0, 0), p(1, 0.6), p(1, -0.6))), n * 2 / 5, true), 0, 1);
            draw(b, spread(corners(List.of(p(0, 0), p(-1, 0.6), p(-1, -0.6))), n * 2 / 5, true), 0, 1);
            draw(b, spread(line(t -> p(0.12 * Math.cos(t * 2 * Math.PI), 0.16 * Math.sin(t * 2 * Math.PI))), Math.max(4, n / 5), true), 1, 2);
        }));
        lib.register(shell(info("butterfly", "Butterfly", SHAPE)
                .real("Een vlinder met vier vleugels; mooie vlinders klappen een beetje met hun vleugels.")
                .how("De vlinderkromme van Fay; de vleugels staan elk schuin naar voren, zodat het van opzij ook diepte heeft. Het lijf is een lijn in de tweede kleur.")
                .with(SHELL).def("stars", 84, "colors", "orange,white"), b -> {
            b.bang();
            int n = b.count("stars");
            for (double[] q : spread(line(t -> { double a = t * 2 * Math.PI, r = (Math.exp(Math.sin(a)) - 2 * Math.cos(4 * a)) / 4.2; return p(r * Math.cos(a) * 1.15, r * Math.sin(a)); }), n * 5 / 6, true))
                b.star(b.turn(q[0], q[1], Math.abs(q[0]) * 0.35), 1).color = b.params.colors().pick(0);
            draw(b, spread(line(t -> p(0, -0.35 + 0.75 * t)), n / 6, false), 1, 2);
        }));
        lib.register(shell(info("clover", "Clover", SHAPE)
                .real("Een klavertjevier: vier hartvormige blaadjes en een steeltje.")
                .how("Vier blaadjes (r = |sin 2a|, met een deukje in de top) en een gebogen steel in de tweede kleur.")
                .with(SHELL).def("stars", 72, "colors", "green,lime"), b -> {
            b.bang();
            int n = b.count("stars");
            draw(b, spread(line(t -> { double a = t * 2 * Math.PI, s = Math.abs(Math.sin(2 * a)), r = s * (1.12 - 0.3 * Math.pow(s, 14)); return p(r * Math.cos(a), r * Math.sin(a)); }), n * 5 / 6, true), 0, 1);
            draw(b, spread(line(t -> p(0.3 * t * t, -1.15 * t)), n / 6, false), 1, 1);
        }));
        lib.register(shell(info("cube", "3D Cube", SHAPE)
                .real("Een ruimtelijke kubus van sterren (komt vrijwel alleen in ontwerpen en computershows voor).")
                .how("Sterren gelijk verdeeld over de twaalf ribben van een kubus die een kwart gedraaid en licht gekanteld is.")
                .limits("Alleen herkenbaar terwijl hij groeit; de zwaartekracht trekt hem daarna scheef.")
                .interpretation()
                .with(SHELL).def("stars", 96, "gravity", 0.004, "colors", "cyan"), b -> {
            b.bang();
            int per = Math.max(2, b.count("stars") / 12);
            for (int axis = 0; axis < 3; axis++) for (int k = 0; k < 4; k++) for (int i = 0; i < per; i++) {
                double[] q = new double[3];
                q[axis] = 2.0 * i / per - 1;
                q[(axis + 1) % 3] = (k & 1) == 0 ? -1 : 1;
                q[(axis + 2) % 3] = (k & 2) == 0 ? -1 : 1;
                solid(b, q);
            }
        }));
        lib.register(shell(info("cylinder", "3D Cylinder", SHAPE)
                .real("Een ruimtelijke koker van sterren, net als de kubus vooral een ontwerpvorm.")
                .how("Twee ringen boven elkaar, verbonden door acht rechte lijnen.")
                .limits("Zie 3D Cube.")
                .interpretation()
                .with(SHELL).def("stars", 96, "gravity", 0.004, "colors", "purple,white"), b -> {
            b.bang();
            int n = b.count("stars"), rim = n * 3 / 8, side = Math.max(1, n / 4 / 8);
            for (int e = -1; e <= 1; e += 2) for (int i = 0; i < rim; i++) { double a = 2 * Math.PI * i / rim; solid(b, new double[]{Math.cos(a), e * 1.1, Math.sin(a)}).color = b.params.colors().pick(0); }
            for (int l = 0; l < 8; l++) for (int i = 1; i <= side; i++) { double a = Math.PI * l / 4; solid(b, new double[]{Math.cos(a), 1.1 * (2.0 * i / (side + 1) - 1), Math.sin(a)}).color = b.params.colors().pick(1); }
        }));
    }

    private static void ring(Burst b, int n, double reach, double tilt, double roll, int color) {
        for (double[] d : b.circle(n, tilt, roll)) { Star s = b.star(d, reach); s.color = b.params.colors().pick(color); s.life = b.params.whole("life"); }
    }

    /** A point of a solid figure, turned and tipped so that you can see it has depth. */
    private static Star solid(Burst b, double[] q) {
        double c = Math.cos(0.6), s = Math.sin(0.6), x = q[0] * c - q[2] * s, z = q[0] * s + q[2] * c, ct = Math.cos(0.4), st = Math.sin(0.4);
        Star star = b.star(b.turn(x * 0.65, (q[1] * ct - z * st) * 0.65, (q[1] * st + z * ct) * 0.65), 1);
        star.life = b.params.whole("life");
        return star;
    }

    private static void flat(EffectLibrary lib, String id, String name, String real, String how, int stars, String colors, DoubleFunction<double[]> line) {
        lib.register(shell(info(id, name, SHAPE).real(real).how(how).with(SHELL).def("stars", stars, "colors", colors), b -> {
            b.bang();
            draw(b, spread(line, b.count("stars"), true), -1, 1);
        }));
    }

    private static void draw(Burst b, List<double[]> points, int color, int mass) {
        for (double[] q : points) {
            Star s = b.star(b.turn(q[0], q[1], 0), 1);
            if (color >= 0) s.color = b.params.colors().pick(color);
            s.mass = mass;
            s.life = b.params.whole("life");
        }
    }

    private static double[] p(double right, double up) { return new double[]{right, up}; }
    private static DoubleFunction<double[]> line(DoubleFunction<double[]> f) { return f; }

    static List<double[]> star(int points, double inner) {
        List<double[]> out = new ArrayList<>();
        for (int i = 0; i < points * 2; i++) { double a = Math.PI / 2 + Math.PI * i / points, r = i % 2 == 0 ? 1 : inner; out.add(p(r * Math.cos(a), r * Math.sin(a))); }
        return out;
    }

    /** A closed line past these corners. */
    static DoubleFunction<double[]> corners(List<double[]> c) {
        return t -> {
            double at = Math.min(0.999999, Math.max(0, t)) * c.size();
            int i = (int) at;
            double[] a = c.get(i), b = c.get((i + 1) % c.size());
            return p(a[0] + (b[0] - a[0]) * (at - i), a[1] + (b[1] - a[1]) * (at - i));
        };
    }

    /** {@code n} points at equal distances along a line, however fast the formula runs through it. */
    static List<double[]> spread(DoubleFunction<double[]> line, int n, boolean closed) {
        int fine = 720;
        double[] len = new double[fine + 1];
        double[] was = line.apply(0);
        for (int i = 1; i <= fine; i++) { double[] q = line.apply((double) i / fine); len[i] = len[i - 1] + Math.hypot(q[0] - was[0], q[1] - was[1]); was = q; }
        List<double[]> out = new ArrayList<>();
        int k = 0;
        for (int i = 0; i < n; i++) {
            double want = len[fine] * i / (closed ? n : Math.max(1, n - 1));
            while (k < fine && len[k + 1] < want) k++;
            out.add(line.apply((double) k / fine));
        }
        return out;
    }
}
