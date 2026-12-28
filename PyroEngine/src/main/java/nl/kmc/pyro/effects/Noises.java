package nl.kmc.pyro.effects;

import nl.kmc.pyro.engine.*;

import static nl.kmc.pyro.effects.Make.*;
import static nl.kmc.pyro.engine.EffectInfo.Group.SOUND;

/** G. Effects that are mainly heard. (Crackling is with the details, because it also works on every other shell.) */
final class Noises {

    private Noises() { }

    private static final ParamSpec PITCH = ParamSpec.num("pitch", 1, 0.5, 2, "toonhoogte (1 = normaal)");
    private static final String VANILLA = "Gebruikt gewone Minecraft-geluiden; met een resourcepack kun je per geluid een eigen opname kiezen (sounds in config.yml).";

    static void register(EffectLibrary lib) {
        lib.register(noise(info("salute", "Salute / Report / Maroon", SOUND)
                .real("Een enkele harde knal met een korte witte flits, zonder sterren.")
                .how("Lift, dan op het hoogste punt één flits en een heel harde, droge knal met rook.")
                .particles("FLASH en rook").sounds("harde knal").limits(VANILLA)
                .with(HEIGHT.withDefault(26), SPEED, PITCH, VOLUME), l -> l.shell(b -> {
            b.sound(Canvas.Cue.REPORT, 2, 0.7 * l.params.num("pitch"));
            l.sky.canvas().flash(b.x, b.y, b.z, 0xFFFFFF);
            l.sky.canvas().spark(Canvas.Spark.SMOKE, b.x, b.y, b.z, 6, 0.6);
        })));
        lib.register(noise(info("titanium-salute", "Titanium Salute", SOUND)
                .real("Een salute met titanium: knal én een wolk felle witte vonken die alle kanten op spat.")
                .how("Als de salute, plus een bol van heel snelle, kort brandende witte sterren en elektrische vonken.")
                .particles("FLASH, TRAIL en ELECTRIC_SPARK").sounds("harde knal").limits(VANILLA)
                .with(HEIGHT.withDefault(26), SPEED, PITCH, SIZE.withDefault(6), ParamSpec.num("stars", 70, 1, 300, "aantal vonken"), ParamSpec.num("life", 12, 4, 60, "brandduur (ticks)"),
                        ParamSpec.num("drag", 0.75, 0.5, 0.99, "deel van de snelheid dat blijft"), COLORS.withDefault("white,silver"), VOLUME), l -> l.shell(b -> {
            b.sound(Canvas.Cue.REPORT, 2, 0.8 * l.params.num("pitch"));
            l.sky.canvas().flash(b.x, b.y, b.z, 0xFFFFFF);
            l.sky.canvas().spark(Canvas.Spark.ELECTRIC, b.x, b.y, b.z, 24, l.params.num("size") * 0.4);
            for (double[] d : b.sphere(b.count("stars"))) b.star(d, 0.5 + 0.5 * l.sky.rnd.nextDouble());
        })));
        lib.register(noise(info("whistle", "Whistle / Screamer", SOUND)
                .real("Een gillende fluit die tijdens het stijgen van toon verandert.")
                .how("Een dunne zilveren streep omhoog; elke 3 ticks hetzelfde fluitgeluid op een iets lagere toon.")
                .sounds("fluit").limits(VANILLA)
                .with(HEIGHT.withDefault(30), SPEED, PITCH.withDefault(1.6), COLORS.withDefault("silver"), VOLUME), l -> {
            Star s = rise(l);
            s.tail = new Star.Tail(0.3, 9, 0.3, 0.02, null);
            double from = l.params.num("pitch");
            Burst.eachTick(s, t -> { if (t.age % 3 == 0) l.sky.canvas().sound(Canvas.Cue.WHISTLE, t.x, t.y, t.z, 1.2 * l.params.num("volume"), Math.max(0.5, from * (1 - 0.45 * t.progress()))); });
            l.sky.add(s);
        }));
        lib.register(noise(info("hummer", "Hummer", SOUND)
                .real("Een tollend buisje dat een zware, zoemende bromtoon maakt.")
                .how("Een ster die in een strakke spiraal opstijgt; elke 6 ticks een bromtoon die langzaam hoger wordt.")
                .sounds("gezoem").limits(VANILLA)
                .with(HEIGHT.withDefault(22), SPEED.withDefault(0.7), PITCH, COLORS.withDefault("gold"), VOLUME), l -> {
            Star s = rise(l);
            s.tail = new Star.Tail(0.2, 10, 0.2, 0.03, null);
            double[] was = {0, 0};
            s.motion = (t, r) -> {
                double w = Math.min(0.7, t.age * 0.05), a = t.age * 0.9, cx = Math.cos(a) * w, cz = Math.sin(a) * w;
                t.x += cx - was[0]; t.z += cz - was[1];
                was[0] = cx; was[1] = cz;
            };
            Burst.eachTick(s, t -> { if (t.age % 6 == 0) l.sky.canvas().sound(Canvas.Cue.HUM, t.x, t.y, t.z, 1.3 * l.params.num("volume"), Math.min(2, l.params.num("pitch") * (0.6 + 0.5 * t.progress()))); });
            l.sky.add(s);
        }));
        lib.register(noise(info("sizzle", "Sizzle", SOUND)
                .real("Een langgerekt sissen, als vet in een pan, van een langzaam zakkende wolk vonken.")
                .how("Na een zachte klap zakt een kleine wolk flonkerende puntjes; daarbij klinkt doorlopend gesis dat wegsterft.")
                .sounds("sissen").limits(VANILLA)
                .with(HEIGHT.withDefault(24), SPEED, PITCH, SIZE.withDefault(5), DURATION.withDefault(70), INTENSITY, COLORS.withDefault("silver,gold"), VOLUME), l -> l.shell(b -> {
            b.sound(Canvas.Cue.BURST, 0.3, 1.6);
            int ticks = l.params.whole("duration");
            double size = l.params.num("size"), per = 10 * l.params.num("intensity") * l.sky.budget.quality;
            l.sky.during(ticks, t -> {
                double left = 1 - (double) t / ticks, y = b.y - 0.05 * t;
                if (t % 6 == 0) l.sky.canvas().sound(Canvas.Cue.SIZZLE, b.x, y, b.z, l.params.num("volume") * left, 1.4 * l.params.num("pitch"));
                for (int i = 0; i < per * (0.3 + left); i++) if (l.sky.budget.allow(true)) {
                    double x = b.x + l.sky.rnd.nextGaussian() * size * 0.4, h = y + l.sky.rnd.nextGaussian() * size * 0.25, z = b.z + l.sky.rnd.nextGaussian() * size * 0.4;
                    l.sky.canvas().ember(x, h, z, x, h - 0.25, z, l.params.colors().pick(l.sky.rnd.nextInt(64)).at(1 - left), 4);
                }
            });
        })));
    }

    private static Star rise(Launch l) {
        double[] d = l.direction();
        double h = l.params.num("height");
        int up = Launch.riseTicks(h, l.params.num("speed"));
        Star s = GroundEffects.at(l);
        s.drag = 1;
        s.gravity = 2 * h / ((double) up * up);
        double v = s.gravity * (up + 0.5);
        s.vx = d[0] * v; s.vy = d[1] * v; s.vz = d[2] * v;
        s.life = up;
        s.color = l.params.colors().pick(0);
        return s;
    }
}
