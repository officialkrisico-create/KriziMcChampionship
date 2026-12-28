package nl.kmc.pyro.effects;

import nl.kmc.pyro.engine.*;

import static nl.kmc.pyro.effects.Make.*;
import static nl.kmc.pyro.engine.EffectInfo.Group.MOTION;

/** C. Stars that split, swim, spin or fly by themselves. */
final class Movers {

    private Movers() { }

    static void register(EffectLibrary lib) {
        lib.register(mover(info("crossette", "Crossette", MOTION)
                .real("Elke ster breekt onderweg met een tikje in vier stukken, die een kruis vormen.")
                .how("Op 'split' van de brandduur vervangt elke ster zichzelf door vier sterren haaks op zijn vliegrichting.")
                .sounds("knal en een tik per splitsing")
                .with(SHELL).with(ParamSpec.num("split", 0.5, 0.15, 0.9, "moment van splitsen (deel van de brandduur)"), ParamSpec.num("pieces", 4, 2, 8, "aantal stukken"),
                        ParamSpec.num("cross", 3.5, 0.5, 10, "hoe ver de stukken vliegen (blokken)"))
                .def("stars", 16, "size", 9, "life", 34, "trail", 10, "tail-spacing", 0.3, "colors", "silver"), b -> {
            b.bang();
            int pieces = b.params.whole("pieces");
            double cross = b.params.num("cross");
            for (double[] d : b.sphere(b.count("stars"))) {
                Star s = b.star(d, 1);
                int rest = s.life;
                s.life = Math.max(3, (int) (s.life * b.params.num("split")));
                s.fadeFrom = 1;
                s.mass = 2;
                Burst.atEnd(s, e -> {
                    b.sky.canvas().sound(Canvas.Cue.CRACKLE, e.x, e.y, e.z, 0.35 * b.params.num("volume"), 1.6);
                    double[] u = perpendicular(d), w = cross(d, u);
                    double turn = b.sky.rnd.nextDouble() * Math.PI;
                    for (int i = 0; i < pieces; i++) {
                        double a = turn + Math.PI * 2 * i / pieces, c = Math.cos(a), q = Math.sin(a);
                        Star p = new Star();
                        p.x = e.x; p.y = e.y; p.z = e.z;
                        p.drag = 0.88; p.gravity = e.gravity;
                        p.life = Math.max(8, rest - e.life);
                        double v = cross * (1 - p.drag) / p.drag;
                        p.vx = (u[0] * c + w[0] * q) * v + e.vx * 0.3; p.vy = (u[1] * c + w[1] * q) * v + e.vy * 0.3; p.vz = (u[2] * c + w[2] * q) * v + e.vz * 0.3;
                        p.color = e.color; p.colorShift = 0; p.tail = e.tail;
                        b.sky.add(p);
                    }
                });
            }
        }));
        lib.register(mover(info("flying-fish", "Flying Fish", MOTION)
                .real("Kleine buisjes die na de klap elk een eigen kant op zwemmen, als een school geschrokken visjes.")
                .how("Na 6 ticks houdt elke ster een vaste snelheid en draait hij in kleine willekeurige bochten.")
                .with(SHELL).def("stars", 34, "size", 6, "life", 52, "gravity", 0, "trail", 7, "tail-spacing", 0.35, "colors", "white,aqua"), b -> {
            b.bang();
            for (double[] d : b.sphere(b.count("stars"))) {
                Star s = b.star(d, 1);
                s.phase = b.sky.rnd.nextDouble() * 6.28;
                s.spin = (b.sky.rnd.nextBoolean() ? 1 : -1) * (0.15 + 0.2 * b.sky.rnd.nextDouble());
                s.motion = (f, r) -> {
                    if (f.age < 6) return;
                    f.drag = 1;
                    if (r.nextInt(9) == 0) f.spin = -f.spin * (0.6 + r.nextDouble() * 0.8);
                    f.phase += f.spin;
                    double v = 0.34;
                    f.vx = Math.cos(f.phase) * v; f.vz = Math.sin(f.phase) * v;
                    f.vy = 0.12 * Math.sin(f.age * 0.5 + f.spin * 20);
                };
            }
        }));
        lib.register(mover(info("tourbillon", "Tourbillon / Spinner", MOTION)
                .real("Buisjes die om hun as tollen en daarbij draaiend opstijgen, met een kurkentrekker van vonken.")
                .how("Elke ster draait een steeds iets wijdere cirkel om een as die langzaam omhoog en naar buiten gaat.")
                .sounds("knal en gezoem")
                .with(SHELL).with(ParamSpec.num("turns", 5, 1, 20, "omwentelingen per ster")).def("stars", 7, "size", 7, "life", 60, "gravity", 0, "trail", 12, "tail-spacing", 0.22, "colors", "gold,silver"), b -> {
            b.bang();
            b.sound(Canvas.Cue.HUM, 0.7, 1.4);
            double turns = b.params.num("turns"), size = b.params.num("size");
            for (double[] d : b.circle(Math.max(1, b.params.whole("stars")), 0)) {
                Star s = b.star(new double[]{0, 0, 0}, 1);
                double phase = b.sky.rnd.nextDouble() * 6.28;
                s.drag = 1;
                double bx = b.x, by = b.y, bz = b.z;
                s.motion = (t, r) -> {
                    double p = (t.age + 1.0) / t.life, a = phase + p * turns * 2 * Math.PI, w = 0.5 + 0.9 * p;
                    double out = size * (1 - Math.pow(1 - p, 2));
                    t.vx = bx + d[0] * out + Math.cos(a) * w - t.x; t.vz = bz + d[2] * out + Math.sin(a) * w - t.z; t.vy = by + size * 0.55 * p - t.y;
                };
            }
        }));
        lib.register(mover(info("farfalle", "Farfalle", MOTION)
                .real("Vlinderdasjes: buisjes die aan twee kanten tegelijk vonken spuiten en daardoor als een propeller rondtollen.")
                .how("Langzaam vliegende sterren die elke tick aan twee tegenover elkaar liggende kanten een korte straal uitsturen, die ronddraait.")
                .sounds("knal en gezoem")
                .with(SHELL).with(ParamSpec.num("blade", 1.6, 0.4, 5, "lengte van een straal (blokken)")).def("stars", 10, "size", 8, "life", 56, "drag", 0.92, "gravity", 0.004, "colors", "silver,gold"), b -> {
            b.bang();
            b.sound(Canvas.Cue.HUM, 0.6, 1.7);
            double blade = b.params.num("blade");
            for (double[] d : b.sphere(Math.max(3, b.count("stars")))) {
                Star s = b.star(d, 1);
                s.phase = b.sky.rnd.nextDouble() * 6.28;
                s.spin = 0.55 * (b.sky.rnd.nextBoolean() ? 1 : -1);
                Burst.eachTick(s, t -> {
                    t.phase += t.spin;
                    double[] a = b.turn(Math.cos(t.phase), Math.sin(t.phase), 0);
                    for (int side = -1; side <= 1; side += 2) for (int k = 1; k <= 2; k++) if (b.sky.budget.allow(true)) {
                        double from = blade * 0.25 * k * side, to = blade * (0.5 + 0.25 * k) * side;
                        b.sky.canvas().ember(t.x + a[0] * from, t.y + a[1] * from, t.z + a[2] * from, t.x + a[0] * to, t.y + a[1] * to, t.z + a[2] * to, t.rgb(), 5);
                    }
                });
            }
        }));
        lib.register(mover(info("serpent", "Serpent", MOTION)
                .real("Sterren die als slangen kronkelend naar buiten schieten en een golvend spoor achterlaten.")
                .how("Elke ster vliegt recht, met een zijwaartse golf die steeds breder wordt.")
                .with(SHELL).with(ParamSpec.num("wiggle", 1.1, 0.2, 4, "breedte van de golf (blokken)")).def("stars", 14, "size", 12, "life", 50, "drag", 0.94, "gravity", 0.006, "trail", 20, "tail-spacing", 0.25, "colors", "green>yellow"), b -> {
            b.bang();
            double wiggle = b.params.num("wiggle");
            for (double[] d : b.sphere(b.count("stars"))) {
                Star s = b.star(d, 1);
                double[] u = perpendicular(d);
                s.phase = b.sky.rnd.nextDouble() * 6.28;
                double[] was = {0};
                s.motion = (t, r) -> {
                    double now = Math.sin(t.phase + t.age * 0.5) * wiggle * Math.min(1, t.age / 18.0), step = now - was[0];
                    was[0] = now;
                    t.x += u[0] * step; t.y += u[1] * step; t.z += u[2] * step;
                };
            }
        }));
        lib.register(mover(info("go-getter", "Go-getter", MOTION)
                .real("Sterren met eigen voortstuwing: ze vallen eerst even, ontsteken dan en schieten er steeds sneller vandoor.")
                .how("Zwakke uitstoot, 10 ticks later versnelt elke ster in zijn eigen richting; het spoor begint dan pas.")
                .sounds("knal en gefluit")
                .with(SHELL).with(ParamSpec.num("thrust", 0.028, 0.005, 0.1, "versnelling per tick")).def("stars", 16, "size", 2.5, "life", 48, "drag", 0.96, "gravity", 0.01, "trail", 14, "tail-spacing", 0.3, "colors", "orange,cyan"), b -> {
            b.bang();
            b.sky.after(10, () -> b.sound(Canvas.Cue.WHISTLE, 0.6, 0.9));
            double thrust = b.params.num("thrust");
            for (double[] d : b.sphere(b.count("stars"))) {
                Star s = b.star(d, 1);
                Star.Tail tail = s.tail;
                s.tail = null;
                double[] to = {d[0], d[1] * 0.7 + 0.15, d[2]};
                s.motion = (t, r) -> {
                    if (t.age < 10) return;
                    if (t.age == 10) { t.tail = tail; t.mass = 2; t.gravity = 0.002; }
                    t.vx += to[0] * thrust; t.vy += to[1] * thrust; t.vz += to[2] * thrust;
                };
            }
        }));
        lib.register(mover(info("bee", "Bee / Hornet", MOTION)
                .real("Een zwerm zoemende sterren die in korte, felle bochten door elkaar blijven vliegen.")
                .how("Elke ster wordt naar een punt getrokken dat om het midden van de zwerm zwerft, met plotselinge rukken; zoemend geluid.")
                .sounds("knal en luid gezoem")
                .with(SHELL).def("stars", 30, "size", 5, "life", 80, "drag", 0.86, "gravity", 0, "trail", 4, "tail-spacing", 0.4, "colors", "yellow,amber"), b -> {
            b.bang();
            for (int i = 0; i < 3; i++) { int k = i; b.sky.after(4 + i * 24, () -> b.sound(Canvas.Cue.HUM, 1.1, 1.1 + 0.15 * k)); }
            double size = b.params.num("size");
            for (double[] d : b.sphere(b.count("stars"))) {
                Star s = b.star(d, 1);
                double[] goal = {d[0], d[1], d[2]};
                s.motion = (t, r) -> {
                    if (r.nextInt(6) == 0) { goal[0] = r.nextGaussian() * 0.6; goal[1] = r.nextGaussian() * 0.4; goal[2] = r.nextGaussian() * 0.6; }
                    t.vx += (b.x + goal[0] * size - t.x) * 0.03; t.vy += (b.y + goal[1] * size - t.y) * 0.03; t.vz += (b.z + goal[2] * size - t.z) * 0.03;
                };
            }
        }));
        lib.register(mover(info("whirlwind", "Whirlwind / Tornado", MOTION)
                .real("Een kolom van vonken die ronddraaiend omhoog gaat en naar boven toe wijder wordt.")
                .how("Sterren starten na elkaar onderaan en klimmen in een spiraal waarvan de straal toeneemt met de hoogte.")
                .sounds("knal en gezoem")
                .with(SHELL).with(DURATION.withDefault(70), ParamSpec.num("turns", 3, 0.5, 12, "omwentelingen tot boven")).def("height", 14, "stars", 90, "size", 5, "life", 60, "gravity", 0, "trail", 6, "tail-spacing", 0.6, "colors", "aqua>white"), b -> {
            b.sound(Canvas.Cue.HUM, 1, 0.7);
            int n = b.count("stars"), ticks = b.params.whole("duration");
            double size = b.params.num("size"), turns = b.params.num("turns");
            for (int i = 0; i < n; i++) {
                double phase = 2 * Math.PI * (i % 3) / 3 + i * 0.05;
                b.sky.after(i * ticks / n, () -> {
                    Star s = b.star(new double[]{0, 0, 0}, 1);
                    s.drag = 1;
                    s.motion = (t, r) -> {
                        double p = (t.age + 1.0) / t.life, a = phase + p * turns * 2 * Math.PI, w = size * (0.12 + 0.88 * Math.pow(p, 1.4));
                        t.vx = b.x + Math.cos(a) * w - t.x; t.vz = b.z + Math.sin(a) * w - t.z; t.vy = b.y + p * size * 2.6 - t.y;
                    };
                });
            }
        }));
    }

    static double[] perpendicular(double[] d) {
        double[] u = Math.abs(d[1]) < 0.9 ? new double[]{-d[2], 0, d[0]} : new double[]{1, 0, 0};
        double l = Math.sqrt(u[0] * u[0] + u[1] * u[1] + u[2] * u[2]);
        return new double[]{u[0] / l, u[1] / l, u[2] / l};
    }

    static double[] cross(double[] a, double[] b) { return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}; }
}
