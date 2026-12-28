package nl.kmc.pyro.effects;

import nl.kmc.pyro.engine.*;

import static nl.kmc.pyro.effects.Make.*;
import static nl.kmc.pyro.engine.EffectInfo.Group.HANGING;

/** B. Shells that hang and fall. */
final class Hanging {

    private Hanging() { }

    static void register(EffectLibrary lib) {
        lib.register(shell(info("willow", "Willow", HANGING)
                .real("Zachte bol waarvan de sterren heel lang branden en in lange, dunne slierten naar beneden hangen als een treurwilg.")
                .how("Weinig sterren, zachte klap, lange levensduur; het spoor gloeit 45 ticks na en zakt mee.")
                .with(SHELL).def("stars", 34, "size", 9, "life", 96, "drag", 0.93, "gravity", 0.013, "trail", 45, "tail-spacing", 0.45, "colors", "gold>charcoal"), b -> {
            b.bang();
            for (double[] d : b.sphere(b.count("stars"))) b.star(new double[]{d[0], Math.abs(d[1]) * 0.8 + 0.1, d[2]}, 1).fadeFrom = 0.5;
        }));
        lib.register(shell(info("kamuro", "Kamuro", HANGING)
                .real("Japanse 'jongenskapsel'-bom: een heel dichte bol goud- of zilverglitter die lang blijft staan en langzaam uitzakt.")
                .how("Veel sterren op een volle bol, fonkelend spoor dat lang blijft; de vorm blijft rond tot het eind.")
                .with(SHELL).def("stars", 84, "size", 12, "life", 72, "drag", 0.92, "gravity", 0.009, "trail", 34, "tail-spacing", 0.7, "colors", "kamuro"), b -> {
            b.bang();
            for (double[] d : b.sphere(b.count("stars"))) { Star s = b.star(d, 1); glint(s, b, 0.05); s.fadeFrom = 0.6; }
        }));
        lib.register(shell(info("brocade", "Brocade", HANGING)
                .real("Een bol met grove, wijd uitwaaierende sporen van helder goud, voller en ruwer dan een chrysanthemum.")
                .how("Sporen met veel spreiding (0,16 blok) en losse witte vonken, middellange brandduur.")
                .with(SHELL).def("stars", 56, "size", 11, "life", 52, "drag", 0.91, "gravity", 0.014, "trail", 24, "tail-spacing", 0.4, "colors", "brocade"), b -> {
            b.bang();
            for (double[] d : b.sphere(b.count("stars"))) { Star s = b.star(d, 1); rough(s, 0.16); glint(s, b, 0.08); }
        }));
        lib.register(shell(info("brocade-crown", "Brocade Crown", HANGING)
                .real("Een brocade die groter opent en lang doorhangt, zodat er een gouden koepel ontstaat, vaak met gekleurde punten.")
                .how("Brocade-sporen op alleen de bovenste helft, langere brandduur; aan het eind strobe-punten in de tweede kleur.")
                .with(SHELL).def("stars", 52, "size", 14, "life", 84, "drag", 0.93, "gravity", 0.015, "trail", 32, "tail-spacing", 0.55, "colors", "brocade,white"), b -> {
            b.bang();
            for (double[] d : b.sphere(b.count("stars") * 2)) {
                if (d[1] < 0) continue;
                Star s = b.star(d, 1);
                s.color = b.params.colors().pick(0);
                rough(s, 0.13);
                glint(s, b, 0.05);
                int tip = b.params.colors().pick(1).first();
                Burst.atEnd(s, e -> strobes(b, e, tip));
            }
        }));
        lib.register(shell(info("palm", "Palm", HANGING)
                .real("Een dikke stam omhoog en dan een paar grote, dikke takken die omkrullen als palmbladeren.")
                .how("8 dikke sterren in een kring schuin omhoog, met zware sporen; onder het hart een stam van vonken.")
                .with(SHELL).def("stars", 8, "size", 11, "life", 58, "drag", 0.93, "gravity", 0.02, "trail", 30, "tail-spacing", 0.16, "colors", "gold"), b -> {
            b.bang();
            trunk(b);
            int n = Math.max(5, b.params.whole("stars"));
            for (double[] d : b.circle(n, 0)) { Star s = b.star(new double[]{d[0], 0.75, d[2]}, 1); s.mass = 4; s.thickness = 0.16; rough(s, 0.14); }
        }));
        lib.register(shell(info("coconut", "Coconut", HANGING)
                .real("Een palm met nog minder en nog dikkere takken, die aan het eind elk in een klein boeketje openspringen.")
                .how("5 heel dikke takken; aan het eind van elke tak een kleine tweede explosie met gekraak.")
                .with(SHELL).def("stars", 5, "size", 12, "life", 44, "drag", 0.93, "gravity", 0.018, "trail", 26, "tail-spacing", 0.12, "colors", "silver,green"), b -> {
            b.bang();
            trunk(b);
            int nut = b.params.colors().pick(1).first();
            for (double[] d : b.circle(Math.max(4, b.params.whole("stars")), 0)) {
                Star s = b.star(new double[]{d[0], 0.7, d[2]}, 1);
                s.color = b.params.colors().pick(0);
                s.mass = 6; s.thickness = 0.22;
                rough(s, 0.18);
                Burst.atEnd(s, e -> {
                    b.sky.canvas().sound(Canvas.Cue.CRACKLE, e.x, e.y, e.z, 0.6 * b.params.num("volume"), 1.2);
                    small(b, e, 12, 2.6, 16, nut);
                });
            }
        }));
        lib.register(shell(info("horsetail", "Horsetail", HANGING)
                .real("Zware sterren die nauwelijks openspatten en meteen als een paardenstaart naar beneden vallen.")
                .how("Smalle, korte sprong omhoog en dan bijna recht vallende sterren met lange sporen.")
                .with(SHELL).def("stars", 40, "size", 4, "life", 80, "drag", 0.95, "gravity", 0.026, "trail", 34, "tail-spacing", 0.5, "colors", "gold>charcoal"), b -> {
            b.bang();
            for (double[] d : b.sphere(b.count("stars"))) b.star(new double[]{d[0] * 0.8, 0.9 + 0.5 * d[1], d[2] * 0.8}, 1).life *= 0.8 + 0.4 * b.sky.rnd.nextDouble();
        }));
        lib.register(shell(info("waterfall", "Waterfall", HANGING)
                .real("Een gordijn van zilveren of gouden vonken dat van een rechte lijn naar beneden stroomt (Niagara).")
                .how("Een rij van twee keer 'size' breed op 'height' hoogte laat een tijd lang doorlopend vonken vallen; geen explosie.")
                .sounds("sissen")
                .with(SHELL).with(DURATION.withDefault(110)).def("stars", 26, "size", 11, "life", 46, "drag", 0.97, "gravity", 0.02, "trail", 12, "tail-spacing", 0.7, "colors", "silver>white>charcoal"), b -> {
            int n = b.count("stars"), ticks = b.params.whole("duration");
            double wide = b.params.num("size");
            b.sky.during(ticks, t -> {
                if (t % 30 == 0) b.sound(Canvas.Cue.SIZZLE, 0.7, 0.9);
                for (int i = t % 5; i < n; i += 5) {
                    Star s = b.star(new double[]{0, 0, 0}, 1);
                    double at = (2.0 * i / (n - 1) - 1) * wide + (b.sky.rnd.nextDouble() - 0.5) * 0.4;
                    s.x += b.launch.sideX() * at; s.z += b.launch.sideZ() * at;
                    s.vx = (b.sky.rnd.nextDouble() - 0.5) * 0.04; s.vz = (b.sky.rnd.nextDouble() - 0.5) * 0.04; s.vy = -0.05;
                    s.fadeFrom = 0.4;
                }
            });
        }));
        lib.register(mover(info("falling-leaves", "Falling Leaves", HANGING)
                .real("Sterren die langzaam naar beneden dwarrelen, heen en weer zwevend als herfstbladeren.")
                .how("Lage eindsnelheid; elke ster zwaait op zijn eigen maat heen en weer en gloeit daarbij op en neer.")
                .with(SHELL).def("stars", 44, "size", 8, "life", 130, "drag", 0.88, "gravity", 0.011, "colors", "autumn"), b -> {
            b.bang();
            for (double[] d : b.sphere(b.count("stars"))) {
                Star s = b.star(d, 1);
                s.phase = b.sky.rnd.nextDouble() * 6.28;
                s.spin = 0.12 + 0.08 * b.sky.rnd.nextDouble();
                double a = b.sky.rnd.nextDouble() * 6.28, cx = Math.cos(a), cz = Math.sin(a);
                s.motion = (l, r) -> { if (l.age < 14) return; double w = Math.cos(l.phase + l.age * l.spin) * 0.03; l.vx += cx * w; l.vz += cz * w; l.vy += Math.abs(w) * 0.12; };
                s.twinkle = t -> Math.sin(t.phase + t.age * t.spin) > -0.75;
                s.fadeFrom = 0.8;
            }
        }));
        lib.register(shell(info("time-rain", "Time Rain", HANGING)
                .real("Sterren met een langzaam brandend, sissend spoor: na de klap regent het met vertraging fonkelende vonken.")
                .how("Langzaam vallende sterren strooien vonken die pas na 10 tot 30 ticks opflitsen, met gesis.")
                .sounds("knal, daarna sissen")
                .with(SHELL).def("stars", 40, "size", 10, "life", 80, "drag", 0.92, "gravity", 0.012, "trail", 10, "tail-spacing", 1.1, "colors", "gold>charcoal"), b -> {
            b.bang();
            for (int i = 1; i <= 3; i++) b.sky.after(i * 18, () -> b.sound(Canvas.Cue.SIZZLE, 0.8, 1.2));
            for (double[] d : b.sphere(b.count("stars"))) Burst.eachTick(b.star(d, 1), s -> {
                if (s.age < 8 || b.sky.rnd.nextInt(5) != 0) return;
                double x = s.x, y = s.y, z = s.z;
                b.sky.after(10 + b.sky.rnd.nextInt(21), () -> { if (b.sky.budget.allow(true)) b.sky.canvas().ember(x, y - 0.3, z, x, y - 0.6, z, 0xFFF3C0, 3); });
            });
        }));
        lib.register(shell(info("drizzle", "Weeping / Drizzle", HANGING)
                .real("Fijne druppels die na elkaar loslaten en in dunne lijntjes naar beneden 'huilen'.")
                .how("Uit een kleine wolk laten sterren een voor een los; ze vallen recht met een dun, kort spoor.")
                .with(SHELL).def("stars", 60, "size", 6, "life", 60, "drag", 0.97, "gravity", 0.014, "trail", 9, "tail-spacing", 0.5, "colors", "cyan>blue"), b -> {
            b.bang();
            int n = b.count("stars");
            for (int i = 0; i < n; i++) b.sky.after(i * 40 / n, () -> {
                Star s = b.star(new double[]{0, 0, 0}, 1);
                double r = b.params.num("size") * Math.sqrt(b.sky.rnd.nextDouble()), a = b.sky.rnd.nextDouble() * 6.28;
                s.x += Math.cos(a) * r; s.z += Math.sin(a) * r; s.y += b.sky.rnd.nextDouble() * 1.5;
                s.vy = 0.02;
            });
        }));
    }

    static void rough(Star s, double jitter) {
        if (s.tail != null) s.tail = new Star.Tail(s.tail.spacing(), s.tail.ticks(), 0.6, jitter, s.tail.color());
    }

    /** Now and then a white glint in the trail. */
    static void glint(Star s, Burst b, double chance) {
        Burst.eachTick(s, t -> { if (b.sky.rnd.nextDouble() < chance && b.sky.budget.allow(true)) b.sky.canvas().spark(Canvas.Spark.WHITE, t.x, t.y, t.z, 1, 0.1); });
    }

    private static void strobes(Burst b, Star e, int rgb) {
        Star t = new Star();
        t.x = e.x; t.y = e.y; t.z = e.z; t.vy = e.vy * 0.5; t.gravity = 0.002;
        t.color = new ColorRun(rgb);
        t.life = 26;
        t.phase = b.sky.rnd.nextInt(5);
        t.twinkle = q -> (q.age + (int) q.phase) % 5 < 2;
        b.sky.add(t);
    }

    private static void trunk(Burst b) {
        double h = Math.max(1, b.y - b.launch.y);
        for (int i = 0; i < 26; i++) {
            double y = b.y - h * 0.55 * i / 26;
            if (b.sky.budget.allow(true)) b.sky.canvas().ember(b.x + b.sky.rnd.nextGaussian() * 0.1, y, b.z + b.sky.rnd.nextGaussian() * 0.1, b.x, y - 0.7, b.z, b.params.colors().pick(0).first(), 26);
        }
    }

    /** A little ball of short stars where a star ended. */
    static void small(Burst b, Star e, int n, double size, int life, int rgb) {
        for (double[] d : b.sphere(b.count(n))) {
            Star s = new Star();
            s.x = e.x; s.y = e.y; s.z = e.z;
            s.drag = 0.85;
            s.life = life;
            double v = size * (1 - s.drag) / s.drag;
            s.vx = d[0] * v; s.vy = d[1] * v; s.vz = d[2] * v;
            s.color = new ColorRun(rgb);
            b.sky.add(s);
        }
    }
}
