package nl.kmc.pyro.effects;

import nl.kmc.pyro.engine.*;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/** The settings the effects have in common, and short ways to make an effect of each kind. */
public final class Make {

    private Make() { }

    static final ParamSpec VOLUME = ParamSpec.num("volume", 1, 0, 2, "geluidssterkte (0 = stil)");
    static final ParamSpec COLORS = ParamSpec.text("colors", ParamSpec.Type.COLORS, "white", "kleuren: red,blue of red>gold (verloop) of een palet");
    static final ParamSpec HEIGHT = ParamSpec.num("height", 30, 3, 120, "hoogte waarop het opengaat (blokken)");
    static final ParamSpec SPEED = ParamSpec.num("speed", 1, 0.3, 3, "snelheid omhoog (1 = normaal)");
    static final ParamSpec SIZE = ParamSpec.num("size", 9, 1, 30, "straal van de explosie (blokken)");
    static final ParamSpec DURATION = ParamSpec.num("duration", 100, 5, 1200, "hoe lang het brandt (ticks, 20 = 1 seconde)");
    static final ParamSpec INTENSITY = ParamSpec.num("intensity", 1, 0.1, 4, "hoeveel vonken (1 = normaal)");

    /** Everything a shell that opens in the air can be told. */
    static final ParamSpec[] SHELL = {HEIGHT, SPEED, SIZE,
            ParamSpec.num("stars", 80, 1, 400, "aantal sterren"),
            ParamSpec.num("life", 36, 4, 300, "hoe lang een ster brandt (ticks)"),
            ParamSpec.num("gravity", 0.012, -0.05, 0.2, "zwaartekracht per tick"),
            ParamSpec.num("drag", 0.9, 0.5, 0.999, "deel van de snelheid dat een ster per tick houdt"),
            ParamSpec.num("trail", 0, 0, 80, "hoe lang het spoor nagloeit (ticks, 0 = geen)"),
            ParamSpec.num("tail-spacing", 0.55, 0.1, 4, "blokken tussen twee stippen van het spoor"),
            COLORS,
            ParamSpec.text("detail", ParamSpec.Type.DETAIL, "", "extra op elke ster: strobe, glitter, crackling ... (met + ertussen)"),
            ParamSpec.text("break", ParamSpec.Type.EFFECT, "", "secundaire explosie: dit effect aan het eind van elke derde ster"),
            VOLUME};

    static EffectInfo info(String id, String name, EffectInfo.Group g) { return new EffectInfo(id, name, g); }

    public static Effect shell(EffectInfo i, Consumer<Burst> burst) {
        return new Effect.Shell() {
            @Override public EffectInfo info() { return i; }
            @Override public void burst(Burst b) { burst.accept(b); }
        };
    }

    public static Effect mover(EffectInfo i, Consumer<Burst> burst) {
        return new Effect.Mover() {
            @Override public EffectInfo info() { return i; }
            @Override public void burst(Burst b) { burst.accept(b); }
        };
    }

    /** What a detail does to a star. */
    public interface Change { void apply(Star s, Params p, Sky sky); }

    public static Effect detail(EffectInfo i, Change c) {
        return new Effect.Detail() {
            @Override public EffectInfo info() { return i; }
            @Override public void apply(Star s, Params p, Sky sky) { c.apply(s, p, sky); }
        };
    }

    public static Effect ground(EffectInfo i, Consumer<Launch> fire) {
        return new Effect.Ground() {
            @Override public EffectInfo info() { return i; }
            @Override public void fire(Launch l) { fire.accept(l); }
        };
    }

    public static Effect noise(EffectInfo i, Consumer<Launch> fire) {
        return new Effect.Noise() {
            @Override public EffectInfo info() { return i; }
            @Override public void fire(Launch l) { fire.accept(l); }
        };
    }

    public static Effect pattern(EffectInfo i, Function<Params, List<Effect.Pattern.Shot>> shots) {
        return new Effect.Pattern() {
            @Override public EffectInfo info() { return i; }
            @Override public List<Shot> shots(Params p) { return shots.apply(p); }
        };
    }

    public static Effect combo(EffectInfo i, Consumer<Launch> fire) {
        return new Effect.Combo() {
            @Override public EffectInfo info() { return i; }
            @Override public void fire(Launch l) { fire.accept(l); }
        };
    }

    /** The complete library of KMC. */
    public static EffectLibrary library() {
        EffectLibrary lib = new EffectLibrary();
        Details.register(lib);
        Bouquets.register(lib);
        Hanging.register(lib);
        Movers.register(lib);
        Shapes.register(lib);
        GroundEffects.register(lib);
        Noises.register(lib);
        Patterns.register(lib);
        return lib;
    }
}
