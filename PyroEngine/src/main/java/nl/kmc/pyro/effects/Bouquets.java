package nl.kmc.pyro.effects;

import nl.kmc.pyro.engine.*;

import static nl.kmc.pyro.effects.Make.*;
import static nl.kmc.pyro.engine.EffectInfo.Group.BOUQUET;

/** A. The classic round shells. */
final class Bouquets {

    private Bouquets() { }

    static void register(EffectLibrary lib) {
        lib.register(shell(info("peony", "Peony", BOUQUET)
                .real("De bekendste bol: sterren vliegen gelijk alle kanten op en laten geen spoor achter.")
                .how("Sterren gelijkmatig over een bol (Fibonacci-rooster), alleen de gloeiende koppen.")
                .with(SHELL).def("stars", 90, "colors", "red"), b -> {
            b.bang();
            for (double[] d : b.sphere(b.count("stars"))) b.star(d, 1);
        }));
        lib.register(shell(info("chrysanthemum", "Chrysanthemum", BOUQUET)
                .real("Een bol zoals de peony, maar elke ster trekt een zichtbaar spoor van vonken.")
                .how("Zelfde gelijkmatige bol, minder sterren, met een spoor dat 14 ticks nagloeit.")
                .with(SHELL).def("stars", 64, "life", 34, "trail", 14, "colors", "gold>red"), b -> {
            b.bang();
            for (double[] d : b.sphere(b.count("stars"))) b.star(d, 1);
        }));
        lib.register(shell(info("dahlia", "Dahlia", BOUQUET)
                .real("Een peony met weinig, maar grote en langer brandende sterren.")
                .how("Een kwart van de sterren van een peony; elke ster bestaat uit vier stippen en vliegt verder.")
                .with(SHELL).def("stars", 26, "size", 11, "life", 46, "drag", 0.92, "colors", "magenta"), b -> {
            b.bang();
            for (double[] d : b.sphere(b.count("stars"))) { Star s = b.star(d, 1); s.mass = 4; s.thickness = 0.2; }
        }));
        lib.register(shell(info("pistil", "Pistil", BOUQUET)
                .real("Een bol met een tweede, kleinere bol in een andere kleur als hart.")
                .how("Buitenbol in de eerste kleur, binnenbol op 40% van de straal in de tweede kleur.")
                .with(SHELL).with(ParamSpec.num("core", 0.4, 0.1, 0.9, "grootte van het hart (deel van de straal)"))
                .def("stars", 100, "colors", "blue,yellow"), b -> {
            b.bang();
            int n = b.count("stars");
            for (double[] d : b.sphere(n * 7 / 10)) b.star(d, 1).color = b.params.colors().pick(0);
            for (double[] d : b.sphere(n * 3 / 10)) b.star(d, b.params.num("core")).color = b.params.colors().pick(1);
        }));
        lib.register(shell(info("diadem", "Diadem", BOUQUET)
                .real("Een bol met in het midden een groepje sterren dat stil blijft hangen, vaak in een andere kleur.")
                .how("Buitenbol met korte sporen; in het hart stilstaande, knipperende sterren die langer branden.")
                .with(SHELL).def("stars", 72, "life", 38, "trail", 6, "colors", "purple,silver"), b -> {
            b.bang();
            int n = b.count("stars");
            for (double[] d : b.sphere(n * 3 / 4)) b.star(d, 1).color = b.params.colors().pick(0);
            for (double[] d : b.sphere(n / 4)) {
                Star s = b.star(d, 0.18);
                s.color = b.params.colors().pick(1);
                s.tail = null;
                s.gravity = 0.001;
                s.life = (int) (s.life * 1.5);
                s.phase = b.sky.rnd.nextInt(6);
                s.twinkle = t -> (t.age + (int) t.phase) % 6 < 4;
            }
        }));
        lib.register(shell(info("spider", "Spider", BOUQUET)
                .real("Een harde, snelle klap: weinig sterren schieten in rechte, vlakke lijnen weg, als de poten van een spin.")
                .how("Weinig sterren met hoge beginsnelheid en veel luchtweerstand; bijna geen zwaartekracht, dichte rechte sporen.")
                .with(SHELL).def("stars", 26, "size", 13, "life", 24, "drag", 0.82, "gravity", 0.002, "trail", 18, "tail-spacing", 0.3, "colors", "gold"), b -> {
            b.bang();
            for (double[] d : b.sphere(b.count("stars"))) b.star(new double[]{d[0], d[1] * 0.6, d[2]}, 1);
        }));
        lib.register(shell(info("crown", "Crown", BOUQUET)
                .real("Een grote gouden bol waarvan de lange sporen omkrullen en zo een kroon vormen; de punten eindigen in kleur.")
                .how("Alleen de bovenste twee derde van de bol; lange sporen, en in het laatste kwart krijgen de koppen de tweede kleur.")
                .with(SHELL).def("stars", 48, "size", 11, "life", 64, "drag", 0.93, "gravity", 0.016, "trail", 24, "colors", "gold,red"), b -> {
            b.bang();
            for (double[] d : b.sphere(b.count("stars") * 3 / 2)) {
                if (d[1] < -0.33) continue;
                Star s = b.star(d, 1);
                ColorRun gold = b.params.colors().pick(0), tip = b.params.colors().pick(1);
                s.color = new ColorRun(gold.first(), gold.first(), gold.first(), tip.first());
                s.tail = s.tail == null ? null : new Star.Tail(s.tail.spacing(), s.tail.ticks(), 0.5, 0.04, gold);
                s.fadeFrom = 0.95;
            }
        }));
        lib.register(shell(info("half", "Half-and-half / Split", BOUQUET)
                .real("Een bol die precies in tweeën is gedeeld: de ene helft heeft een andere kleur dan de andere.")
                .how("De bol wordt gedeeld door een vlak dat schuin naar het publiek staat; elke kant een kleur.")
                .with(SHELL).with(ParamSpec.num("tilt", 25, -90, 90, "hoek van de scheiding (graden)"))
                .def("stars", 96, "colors", "red,blue"), b -> {
            b.bang();
            double a = Math.toRadians(b.params.num("tilt"));
            for (double[] d : b.sphere(b.count("stars"))) {
                double right = d[0] * b.launch.sideX() + d[2] * b.launch.sideZ();
                b.star(d, 1).color = b.params.colors().pick(right * Math.cos(a) + d[1] * Math.sin(a) >= 0 ? 0 : 1);
            }
        }));
        lib.register(shell(info("ghost", "Color-changing / Ghost", BOUQUET)
                .real("De sterren veranderen tijdens het vliegen van kleur; bij een ghost gaan ze tussendoor uit, als een golf door de bol.")
                .how("Kleurverloop met een donker stuk; het moment verschuift met de plaats in de bol, dus de wisseling loopt van links naar rechts.")
                .with(SHELL).with(ParamSpec.num("wave", 0.35, 0, 0.8, "hoe ver de golf uit elkaar ligt (0 = alles tegelijk)"))
                .def("stars", 100, "life", 54, "drag", 0.92, "colors", "red>red>dark>blue>dark>green"), b -> {
            b.bang();
            double w = b.params.num("wave");
            for (double[] d : b.sphere(b.count("stars"))) {
                Star s = b.star(d, 1);
                s.colorShift = -w * (0.5 + 0.5 * (d[0] * b.launch.sideX() + d[2] * b.launch.sideZ()));
                s.fadeFrom = 0.9;
            }
        }));
    }
}
