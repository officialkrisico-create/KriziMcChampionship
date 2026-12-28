package nl.kmc.pyro.show;

import nl.kmc.pyro.engine.Effect;
import nl.kmc.pyro.engine.Params;

/** One firing of a compiled show: when, from which launcher, what. {@code line} says where it was written. */
public record Shot(int tick, Show.Launcher launcher, Effect effect, Params params, double lean, String line) { }
