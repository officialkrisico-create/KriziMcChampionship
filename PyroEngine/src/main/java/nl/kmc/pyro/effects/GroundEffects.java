package nl.kmc.pyro.effects;

import nl.kmc.pyro.engine.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static nl.kmc.pyro.effects.Make.*;
import static nl.kmc.pyro.engine.EffectInfo.Group.GROUND;

/** F. What starts at the launcher and does not open like a shell. */
final class GroundEffects {

    private GroundEffects() { }

    static void register(EffectLibrary lib) {
        lib.register(ground(info("comet", "Comet", GROUND)
                .real("Eén grote gloeiende ster die met een dikke staart omhoog gaat en onderweg opbrandt.")
                .how("Een ster van vijf stippen met een breed, lang nagloeiend spoor; geen explosie. Op zijn hoogste punt is hij op.")
                .sounds("lift")
                .with(HEIGHT.withDefault(26), SPEED, COLORS.withDefault("gold"), ParamSpec.num("trail", 22, 1, 80, "hoe lang de staart nagloeit (ticks)"),
                        ParamSpec.num("tail-spacing", 0.22, 0.1, 4, "blokken tussen twee stippen van de staart"), ParamSpec.text("detail", ParamSpec.Type.DETAIL, "", "extra: strobe, glitter, crackling ..."), VOLUME), l -> {
            double[] d = l.direction();
            double h = l.params.num("height"), v = l.params.num("speed");
            int up = Launch.riseTicks(h, v);
            Star s = at(l);
            s.drag = 1;
            s.gravity = 2 * h / ((double) up * up);
            double v0 = s.gravity * (up + 0.5);
            s.vx = d[0] * v0; s.vy = d[1] * v0; s.vz = d[2] * v0;
            s.life = up + 4;
            s.color = l.params.colors().pick(l.sky.rnd.nextInt(l.params.colors().size()));
            s.mass = 5; s.thickness = 0.14;
            s.tail = new Star.Tail(l.params.num("tail-spacing"), l.params.whole("trail"), 0.7, 0.1, null);
            l.sound(Canvas.Cue.LIFT, 1, 0.9);
            l.decorate(s);
            l.sky.add(s);
        }));
        lib.register(ground(info("mine", "Mine", GROUND)
                .real("Alles tegelijk vanaf de grond: een bundel sterren schiet als een omgekeerde kegel omhoog.")
                .how("Alle sterren in één tick uit de buis binnen 'spread' graden, met verschillende snelheid, zodat er een zuil ontstaat.")
                .sounds("doffe klap")
                .with(SIZE.withDefault(16), ParamSpec.num("stars", 60, 1, 400, "aantal sterren"), ParamSpec.num("spread", 16, 0, 80, "halve openingshoek (graden)"),
                        ParamSpec.num("life", 34, 4, 300, "hoe lang een ster brandt (ticks)"), ParamSpec.num("gravity", 0.02, -0.05, 0.2, "zwaartekracht per tick"), ParamSpec.num("drag", 0.91, 0.5, 0.999, "deel van de snelheid dat blijft"),
                        ParamSpec.num("trail", 5, 0, 80, "hoe lang het spoor nagloeit"), COLORS.withDefault("green,white"), ParamSpec.text("detail", ParamSpec.Type.DETAIL, "", "extra op elke ster"), VOLUME), l -> {
            Burst b = new Burst(l, l.x, l.y, l.z);
            b.sound(Canvas.Cue.MINE, 1.2, 0.8);
            l.sky.canvas().flash(l.x, l.y + 0.5, l.z, l.params.colors().pick(0).first());
            double reach = b.againstGravity(l.params.num("life"));
            for (int i = b.count("stars"); i > 0; i--) b.star(cone(l, l.params.num("spread"), l.sky.rnd), reach * (0.45 + 0.55 * Math.sqrt(l.sky.rnd.nextDouble())));
        }));
        lib.register(ground(info("fountain", "Fountain", GROUND)
                .real("Een fontein van vonken die minutenlang kan sproeien; de vonken vallen in een boog terug.")
                .how("Elke tick een paar losse sterren binnen 'spread' graden die door de zwaartekracht terugvallen.")
                .sounds("sissen")
                .with(SIZE.withDefault(6), DURATION, INTENSITY, ParamSpec.num("spread", 18, 0, 80, "halve openingshoek (graden)"), ParamSpec.num("life", 26, 4, 100, "brandduur van een vonk (ticks)"),
                        ParamSpec.num("gravity", 0.035, 0, 0.2, "zwaartekracht per tick"), COLORS.withDefault("gold>charcoal"), ParamSpec.text("detail", ParamSpec.Type.DETAIL, "", "extra op elke vonk"), VOLUME), l -> {
            Burst b = new Burst(l, l.x, l.y, l.z);
            double reach = b.againstGravity(l.params.num("life"));
            double per = 5 * l.params.num("intensity") * l.sky.budget.quality;
            double[] rest = {0};
            l.sky.during(l.params.whole("duration"), t -> {
                if (t % 28 == 0) b.sound(Canvas.Cue.SIZZLE, 0.8, 1);
                for (rest[0] += per * Math.min(1, (t + 4) / 20.0); rest[0] >= 1; rest[0]--) {
                    Star s = b.star(cone(l, l.params.num("spread"), l.sky.rnd), reach * (0.7 + 0.3 * l.sky.rnd.nextDouble()));
                    s.fadeFrom = 0.3;
                }
            });
        }));
        lib.register(ground(info("gerb", "Gerb", GROUND)
                .real("Een strakke, krachtige straal vonken van een paar meter: smal, fel en overal even hoog.")
                .how("Elke vonk is één stip die in 8 ticks van de mond naar de top schiet; geen losse beweging, dus een strakke straal.")
                .sounds("straal")
                .with(SIZE.withDefault(5), DURATION, INTENSITY, ParamSpec.num("spread", 5, 0, 45, "halve openingshoek (graden)"), COLORS.withDefault("silver,white"), VOLUME), l -> {
            double per = 7 * l.params.num("intensity") * l.sky.budget.quality, size = l.params.num("size");
            double[] rest = {0};
            l.sky.during(l.params.whole("duration"), t -> {
                if (t % 20 == 0) l.sound(Canvas.Cue.JET, 0.6, 1.3);
                for (rest[0] += per; rest[0] >= 1; rest[0]--) {
                    double[] d = cone(l, l.params.num("spread"), l.sky.rnd);
                    double reach = size * (0.8 + 0.2 * l.sky.rnd.nextDouble());
                    if (l.sky.budget.allow(true)) l.sky.canvas().ember(l.x, l.y, l.z, l.x + d[0] * reach, l.y + d[1] * reach, l.z + d[2] * reach, l.params.colors().pick(l.sky.rnd.nextInt(64)).at(0), 8);
                }
            });
        }));
        lib.register(ground(info("lancework", "Lancework / Set Piece", GROUND)
                .real("Een frame vol kleine brandende staafjes (lances) dat een tekst of figuur vormt.")
                .how("Een tekst (letters van 5 bij 7) of figuur (heart, star, ring) van vaste gloeiende stippen; van links naar rechts aangestoken, met druppelende vonken.")
                .sounds("sissen")
                .limits("Alleen A-Z, 0-9 en ! ? - + # . & :")
                .with(ParamSpec.text("text", ParamSpec.Type.TEXT, "KMC", "tekst, of heart / star / ring voor een figuur"), ParamSpec.num("scale", 0.5, 0.2, 3, "blokken tussen twee lances"), DURATION.withDefault(140), COLORS.withDefault("white,gold"), VOLUME), l -> {
            List<double[]> dots = figure(l.params.text("text"));
            double scale = l.params.num("scale"), left = dots.stream().mapToDouble(d -> d[0]).min().orElse(0), right = dots.stream().mapToDouble(d -> d[0]).max().orElse(1);
            int ticks = l.params.whole("duration");
            l.sky.during(ticks, t -> {
                if (t % 30 == 0) l.sound(Canvas.Cue.SIZZLE, 0.7, 1.2);
                for (int i = t % 5; i < dots.size(); i += 5) {
                    double[] d = dots.get(i);
                    if (t < 20 * (d[0] - left) / Math.max(1, right - left)) continue;
                    if (t > ticks - 20 && l.sky.rnd.nextInt(20) < t - ticks + 20) continue;       // they go out one by one
                    double x = l.x + l.sideX() * d[0] * scale, y = l.y + 0.5 + d[1] * scale, z = l.z + l.sideZ() * d[0] * scale;
                    if (l.sky.budget.allow(false)) l.sky.canvas().ember(x, y, z, x, y, z, l.params.colors().pick((int) Math.round((d[0] - left) / 6)).first(), 7);
                    if (l.sky.rnd.nextInt(14) == 0 && l.sky.budget.allow(true)) l.sky.canvas().ember(x, y, z, x, y - 1.2, z, 0xFFB050, 10);
                }
            });
        }));
        lib.register(ground(info("catherine-wheel", "Catherine Wheel / Sun", GROUND)
                .real("Een wiel dat door zijn eigen stralen ronddraait en een zon van vonken om zich heen gooit.")
                .how("'arms' stralen op een draaiend wiel dat naar het publiek staat; vonken vliegen langs de rand weg en het wiel komt op gang en loopt uit.")
                .sounds("straal en gezoem")
                .with(SIZE.withDefault(5), DURATION.withDefault(140), INTENSITY, ParamSpec.num("arms", 4, 1, 12, "aantal stralen"), ParamSpec.num("spin", 14, -60, 60, "graden per tick op volle snelheid"),
                        ParamSpec.num("height", 6, 1, 60, "hoogte van de as"), COLORS.withDefault("gold,silver"), VOLUME), l -> {
            int ticks = l.params.whole("duration"), arms = l.params.whole("arms");
            double size = l.params.num("size"), hub = size * 0.3, y = l.y + l.params.num("height");
            double per = Math.max(1, 2 * l.params.num("intensity") * l.sky.budget.quality);
            double[] turn = {0};
            l.sky.during(ticks, t -> {
                if (t % 24 == 0) { l.sound(Canvas.Cue.JET, 0.6, 1); l.sound(Canvas.Cue.HUM, 0.3, 0.8); }
                double pace = Math.min(1, Math.min((t + 5) / 30.0, (ticks - t + 5) / 30.0));
                turn[0] += Math.toRadians(l.params.num("spin")) * pace;
                double way = Math.signum(l.params.num("spin"));
                for (int a = 0; a < arms; a++) {
                    double at = turn[0] + 2 * Math.PI * a / arms, right = Math.cos(at), up = Math.sin(at);
                    for (int k = 0; k < per; k++) if (l.sky.budget.allow(true)) {
                        double out = size * pace * (0.6 + 0.4 * l.sky.rnd.nextDouble()), j = l.sky.rnd.nextGaussian() * 0.12;
                        double tr = right * (0.55 + j) + up * way * 0.8, tu = up * (0.55 + j) - right * way * 0.8;       // backwards along the rim: that is what drives it
                        double fx = l.x + l.sideX() * right * hub, fz = l.z + l.sideZ() * right * hub, fy = y + up * hub;
                        l.sky.canvas().ember(fx, fy, fz, fx + l.sideX() * tr * out, fy + tu * out - 0.4, fz + l.sideZ() * tr * out, l.params.colors().pick(a).at(l.sky.rnd.nextDouble()), 9 + l.sky.rnd.nextInt(5));
                    }
                }
            });
        }));
        lib.register(ground(info("girandola", "Girandola", GROUND)
                .real("Een liggend draaiend wiel dat zichzelf met een krans van vonken de lucht in tilt.")
                .how("Een platte, snel draaiende ring die eerst ter plekke op toeren komt, dan versneld opstijgt en vonken naar beneden en buiten werpt; bovenaan springt hij open.")
                .sounds("gezoem, straal en knal")
                .with(HEIGHT.withDefault(28), SIZE.withDefault(3), DURATION.withDefault(80), INTENSITY, ParamSpec.num("arms", 6, 2, 16, "aantal stralen"), COLORS.withDefault("silver,gold"), VOLUME), l -> {
            int ticks = Math.max(30, l.params.whole("duration")), arms = l.params.whole("arms");
            double h = l.params.num("height"), size = l.params.num("size");
            double[] turn = {0};
            Burst b = new Burst(l, l.x, l.y + h, l.z);
            l.sky.during(ticks, t -> {
                if (t % 16 == 0) l.sky.canvas().sound(Canvas.Cue.HUM, l.x, l.y, l.z, 0.8 * l.params.num("volume"), Math.min(2, 0.7 + 1.1 * t / ticks));
                double p = Math.max(0, (t - ticks * 0.3) / (ticks * 0.7)), y = l.y + 1 + h * p * p;
                turn[0] += 0.12 + 0.4 * Math.min(1, t / (ticks * 0.3));
                for (int a = 0; a < arms; a++) for (int k = 0; k < Math.max(1, 2 * l.params.num("intensity") * l.sky.budget.quality); k++) if (l.sky.budget.allow(true)) {
                    double at = turn[0] + 2 * Math.PI * a / arms + k * 0.2, c = Math.cos(at), s = Math.sin(at), out = size * (1.6 + 0.6 * l.sky.rnd.nextDouble());
                    l.sky.canvas().ember(l.x + c * size * 0.5, y, l.z + s * size * 0.5, l.x + c * out + s * 0.8, y - 1 - 2 * p, l.z + s * out - c * 0.8, l.params.colors().pick(a).first(), 10 + l.sky.rnd.nextInt(6));
                }
                if (t == ticks - 1) { b.sound(Canvas.Cue.BURST, 1, 1); for (double[] d : b.sphere(b.count(40))) { Star s = b.star(d, 2); s.life = 26; } }
            });
        }));
        lib.register(ground(info("aquacarpet", "Aquacarpets / Water Shells", GROUND)
                .real("Bommen die over het water worden geschoten en daar openen als halve bollen, die zich in het water spiegelen.")
                .how("'shots' lage worpen opzij; waar ze het water raken opent een halve bol met waterspetters. Zet de launcher op waterhoogte.")
                .particles("TRAIL en SPLASH").sounds("lift, klap en gespetter")
                .limits("Zoekt zelf geen water en spiegelt niet: Minecraft weerspiegelt deeltjes niet in water.")
                .interpretation()
                .with(SIZE.withDefault(6), ParamSpec.num("shots", 5, 1, 15, "aantal bommen"), ParamSpec.num("width", 14, 2, 60, "hoe ver opzij de buitenste komt (blokken)"), ParamSpec.num("gap", 4, 0, 40, "ticks tussen twee bommen"),
                        ParamSpec.num("stars", 40, 1, 200, "sterren per halve bol"), ParamSpec.num("life", 30, 4, 200, "brandduur (ticks)"), ParamSpec.num("gravity", 0.012, -0.05, 0.2, "zwaartekracht"), ParamSpec.num("trail", 4, 0, 80, "nagloeien van het spoor"),
                        COLORS.withDefault("cyan,white"), VOLUME), l -> {
            int n = l.params.whole("shots");
            for (int i = 0; i < n; i++) {
                int nr = i;
                double to = n == 1 ? 0 : (2.0 * i / (n - 1) - 1) * l.params.num("width");
                l.sky.after(i * l.params.whole("gap"), () -> {
                    Star s = at(l);
                    int fly = 18;
                    s.drag = 1; s.gravity = 0.03; s.life = fly;
                    s.vy = s.gravity * (fly + 1) / 2;
                    s.vx = l.sideX() * to / fly; s.vz = l.sideZ() * to / fly;
                    s.color = new ColorRun(0xFFE0B0);
                    s.tail = new Star.Tail(0.4, 6, 0.1, 0.03, null);
                    s.onEnd = e -> {
                        Burst b = new Burst(l, e.x, l.y, e.z);
                        b.bang();
                        l.sky.canvas().spark(Canvas.Spark.SPLASH, e.x, l.y + 0.2, e.z, 30, 1.2);
                        for (double[] d : b.sphere(b.count("stars"))) b.star(new double[]{d[0], Math.abs(d[1]), d[2]}, 1).color = l.params.colors().pick(nr);
                    };
                    l.sound(Canvas.Cue.LIFT, 0.6, 1.1);
                    l.sky.add(s);
                });
            }
        }));
    }

    static List<double[]> figure(String text) {
        List<double[]> shape = switch (text.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "heart" -> Shapes.spread(t -> { double a = t * 2 * Math.PI, s = Math.sin(a); return new double[]{s * s * s, (13 * Math.cos(a) - 5 * Math.cos(2 * a) - 2 * Math.cos(3 * a) - Math.cos(4 * a) + 2.5) / 16}; }, 60, true);
            case "star" -> Shapes.spread(Shapes.corners(Shapes.star(5, 0.4)), 70, true);
            case "ring" -> Shapes.spread(t -> new double[]{Math.cos(t * 2 * Math.PI), Math.sin(t * 2 * Math.PI)}, 50, true);
            default -> null;
        };
        if (shape == null) return DotFont.dots(text);
        List<double[]> out = new ArrayList<>();
        for (double[] q : shape) out.add(new double[]{q[0] * 8, 8 + q[1] * 8});
        return out;
    }

    static Star at(Launch l) { Star s = new Star(); s.x = l.x; s.y = l.y; s.z = l.z; return s; }

    /** A random direction within so many degrees of where the launcher points. */
    static double[] cone(Launch l, double degrees, Random rnd) {
        double[] d = l.direction(), u = Movers.perpendicular(d), w = Movers.cross(d, u);
        double a = rnd.nextDouble() * 2 * Math.PI, off = Math.toRadians(degrees) * Math.sqrt(rnd.nextDouble()), s = Math.sin(off), c = Math.cos(off);
        double[] out = new double[3];
        for (int i = 0; i < 3; i++) out[i] = d[i] * c + (u[i] * Math.cos(a) + w[i] * Math.sin(a)) * s;
        return out;
    }
}
