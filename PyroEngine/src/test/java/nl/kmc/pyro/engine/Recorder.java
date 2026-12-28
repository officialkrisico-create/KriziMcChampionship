package nl.kmc.pyro.engine;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Remembers what is drawn. */
public final class Recorder implements Canvas {
    public record Dot(long tick, double x, double y, double z, double toX, double toY, double toZ, int rgb, int ticks) { }
    public final List<Dot> dots = new ArrayList<>();
    public final Map<Cue, Integer> cues = new EnumMap<>(Cue.class);
    public int sparks, flashes;
    public long now;
    @Override public void ember(double x, double y, double z, double tx, double ty, double tz, int rgb, int ticks) { dots.add(new Dot(now, x, y, z, tx, ty, tz, rgb, ticks)); }
    @Override public void spark(Spark kind, double x, double y, double z, int count, double spread) { sparks++; }
    @Override public void flash(double x, double y, double z, int rgb) { flashes++; }
    @Override public void sound(Cue cue, double x, double y, double z, double volume, double pitch) { cues.merge(cue, 1, Integer::sum); }

    /** Fires an effect at the origin and plays it to the end. */
    public static Recorder play(EffectLibrary lib, Effect e, Map<String, ?> settings, Budget b, long seed) {
        List<String> wrong = new ArrayList<>();
        Params p = e.info().read(settings, lib, wrong);
        if (!wrong.isEmpty()) throw new IllegalArgumentException(wrong.toString());
        Sky sky = new Sky(seed, b, t -> { throw new IllegalStateException(e.info().id, t); });
        Recorder r = new Recorder();
        sky.after(0, () -> e.fire(new Launch(sky, lib, p, 0, 0, 0, 0, 0, 0)));
        do { b.nextTick(); r.now = sky.tick(); sky.tick(r); } while (!sky.idle() && sky.tick() < 4000);
        if (!sky.idle()) throw new IllegalStateException(e.info().id + " never ends");
        return r;
    }
}
