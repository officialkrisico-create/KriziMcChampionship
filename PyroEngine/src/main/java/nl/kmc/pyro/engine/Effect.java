package nl.kmc.pyro.engine;

import java.util.List;

/**
 * An effect that can be fired. There are seven kinds; each says only what is special about it:
 * a shell and a mover fill a {@link Burst}, a detail changes a {@link Star}, a ground effect and a sound work from the
 * launcher, a pattern gives a list of angles and moments, and a combination fires other effects.
 */
public interface Effect {

    EffectInfo info();

    /** Fires it from a launcher. */
    void fire(Launch l);

    String kind();

    /** A shell that goes up and opens. */
    interface Shell extends Effect {
        void burst(Burst b);
        @Override default void fire(Launch l) { l.shell(this::burst); }
        @Override default String kind() { return "shell"; }
    }

    /** A shell of which the stars fly by themselves: they turn, split, swim or fall in their own way. */
    interface Mover extends Shell {
        @Override default String kind() { return "beweging"; }
    }

    /** Something done to every star of another effect. On its own it shows itself on a plain peony. */
    interface Detail extends Shell {
        void apply(Star s, Params p, Sky sky);
        @Override default String kind() { return "detail"; }
        @Override default void burst(Burst b) {
            b.bang();
            for (double[] d : b.sphere(b.count("stars"))) apply(b.star(d, 1), b.params, b.sky);
        }
    }

    interface Ground extends Effect {
        @Override default String kind() { return "grond"; }
    }

    interface Noise extends Effect {
        @Override default String kind() { return "geluid"; }
    }

    /** Fires another effect several times, at other angles and moments. */
    interface Pattern extends Effect {
        /** One shot: when (ticks), how far to the side it leans (degrees; negative = left) and how far aside it stands (blocks). */
        record Shot(int delay, double lean, double aside) { }
        List<Shot> shots(Params p);
        @Override default String kind() { return "patroon"; }
        @Override default void fire(Launch l) {
            Effect what = l.other("effect");
            for (Shot s : shots(l.params)) l.sky.after(s.delay(), () -> what.fire(l.leaning(what, s.lean(), s.aside())));
        }
    }

    interface Combo extends Effect {
        @Override default String kind() { return "combinatie"; }
    }
}
