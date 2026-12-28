package nl.kmc.pyro.effects;

import nl.kmc.pyro.engine.*;

import static nl.kmc.pyro.effects.Make.*;
import static nl.kmc.pyro.engine.EffectInfo.Group.DETAIL;
import static nl.kmc.pyro.engine.EffectInfo.Group.SOUND;

/** D. Ways a star can burn; they also work as "detail" on every shell. Crackling is one of these too, with its sound. */
final class Details {

    private Details() { }

    static void register(EffectLibrary lib) {
        lib.register(detail(info("strobe", "Strobe", DETAIL)
                .real("Sterren die fel aan en uit flitsen, elk in hun eigen ritme, terwijl ze langzaam zakken.")
                .how("Elke ster is 2 van de 'rate' ticks aan, met een eigen startmoment, op volle helderheid.")
                .with(SHELL).with(ParamSpec.num("rate", 7, 3, 30, "ticks van flits tot flits")).def("stars", 60, "life", 80, "gravity", 0.005, "colors", "white"), (s, p, sky) -> {
            int rate = (int) p.num("rate", 7), off = sky.rnd.nextInt(rate);
            s.twinkle = t -> (t.age + off) % rate < 2;
            s.fadeFrom = 1;
            s.tail = null;
        }));
        lib.register(detail(info("glitter", "Glitter", DETAIL)
                .real("Een spoor dat eerst donker is en waarvan de druppels even later een voor een opflitsen.")
                .how("De ster laat onzichtbare druppels los die na 6 tot 20 ticks kort wit of goud opflitsen.")
                .particles("TRAIL en FIREWORK")
                .with(SHELL).with(ParamSpec.num("density", 0.5, 0.05, 1, "kans op een druppel per tick")).def("stars", 46, "life", 60, "drag", 0.92, "colors", "gold"), (s, p, sky) -> {
            double density = p.num("density", 0.5);
            Burst.eachTick(s, t -> {
                if (sky.rnd.nextDouble() > density) return;
                double x = t.x, y = t.y, z = t.z;
                sky.after(6 + sky.rnd.nextInt(15), () -> {
                    if (!sky.budget.allow(true)) return;
                    if (sky.rnd.nextInt(3) == 0) sky.canvas().spark(Canvas.Spark.WHITE, x, y - 0.3, z, 1, 0.02);
                    else sky.canvas().ember(x, y - 0.3, z, x, y - 0.4, z, 0xFFF0B0, 3);
                });
            });
        }));
        lib.register(detail(info("blink", "Blink", DETAIL)
                .real("Alle sterren gaan tegelijk uit en weer aan, zodat de hele figuur knippert.")
                .how("Een gezamenlijke klok: iedere ster is op dezelfde ticks aan of uit (strobe is juist door elkaar).")
                .with(SHELL).with(ParamSpec.num("blink", 12, 4, 60, "ticks van aan tot aan")).def("stars", 70, "life", 72, "drag", 0.92, "gravity", 0.006, "colors", "green"), (s, p, sky) -> {
            int blink = (int) p.num("blink", 12);
            s.twinkle = t -> sky.tick() % blink < blink / 2;
            s.fadeFrom = 1;
        }));
        lib.register(detail(info("firefly", "Firefly", DETAIL)
                .real("Losse lichtjes die langzaam aan- en uitgloeien en wat rondzweven, als vuurvliegjes.")
                .how("Na de klap zweven de sterren doelloos rond; elke ster gloeit in een eigen, traag ritme op.")
                .with(SHELL).def("stars", 40, "life", 120, "drag", 0.9, "gravity", 0.001, "colors", "lime,yellow"), (s, p, sky) -> {
            double phase = sky.rnd.nextDouble() * 6.28, pace = 0.1 + 0.1 * sky.rnd.nextDouble();
            s.tail = null;
            s.twinkle = t -> t.age < 5 || Math.sin(phase + t.age * pace) > 0.35;
            var before = s.motion;
            s.motion = (t, r) -> {
                if (before != null) before.steer(t, r);
                if (t.age > 10) { t.vx += r.nextGaussian() * 0.012; t.vy += r.nextGaussian() * 0.008; t.vz += r.nextGaussian() * 0.012; }
            };
        }));
        lib.register(detail(info("flash", "Flash", DETAIL)
                .real("Een korte, heel felle lichtflits; ook gebruikt als eind van elke ster.")
                .how("Elke ster eindigt in een lichtflits (het FLASH-deeltje) in zijn eigen kleur.")
                .particles("TRAIL en FLASH")
                .limits("Het FLASH-deeltje heeft een vaste grootte; Minecraft verlicht de omgeving niet mee.")
                .with(SHELL).def("stars", 18, "life", 30, "colors", "white"), (s, p, sky) ->
                Burst.atEnd(s, e -> sky.canvas().flash(e.x, e.y, e.z, e.color.first()))));
        lib.register(detail(info("crackling", "Crackling / Dragon Eggs", SOUND)
                .real("Elke ster eindigt in een wolkje knetterende korreltjes ('dragon eggs').")
                .how("Aan het eind van elke ster 5 kleine flitsjes verspreid over 12 ticks; het geluid klinkt een paar keer per tick, niet per korrel.")
                .particles("TRAIL en FIREWORK").sounds("knetteren")
                .with(SHELL).with(ParamSpec.num("eggs", 5, 1, 20, "korrels per ster")).def("stars", 54, "life", 32, "trail", 6, "colors", "gold"), (s, p, sky) -> {
            int eggs = (int) p.num("eggs", 5);
            double volume = p.num("volume", 1);
            Burst.atEnd(s, e -> {
                for (int i = 0; i < eggs; i++) {
                    double x = e.x + sky.rnd.nextGaussian() * 0.6, y = e.y + sky.rnd.nextGaussian() * 0.6, z = e.z + sky.rnd.nextGaussian() * 0.6;
                    boolean loud = sky.rnd.nextInt(8) == 0;
                    sky.after(sky.rnd.nextInt(12), () -> {
                        if (sky.budget.allow(true)) sky.canvas().ember(x, y, z, x + sky.rnd.nextGaussian() * 0.5, y + sky.rnd.nextGaussian() * 0.5, z + sky.rnd.nextGaussian() * 0.5, 0xFFF6D0, 3);
                        if (loud) sky.canvas().sound(Canvas.Cue.CRACKLE, x, y, z, 0.5 * volume, 0.9 + 0.6 * sky.rnd.nextDouble());
                    });
                }
            });
        }));
    }
}
