package nl.kmc.pyro.show;

import nl.kmc.pyro.engine.*;

import java.util.List;
import java.util.function.Consumer;

/** A show (or a single effect) that is being played: fires every shot at its moment and ends by itself. */
public final class Performance {

    public final String name;
    public final Sky sky;
    private final EffectLibrary lib;
    private final List<Shot> shots;
    private final double x, y, z, yaw;
    private final Consumer<String> log;
    private int next, tick, failed;
    private boolean stopped;

    /** @param yaw where the audience is, seen from the show */
    public Performance(String name, List<Shot> shots, EffectLibrary lib, Budget budget, long seed, double x, double y, double z, double yaw, Consumer<String> log) {
        this.name = name; this.shots = shots; this.lib = lib; this.x = x; this.y = y; this.z = z; this.yaw = yaw; this.log = log;
        this.sky = new Sky(seed, budget, t -> log.accept(name + ": " + (t.getMessage() == null ? t.toString() : t.getMessage())));
    }

    /** Starts further on in the show: what was before that moment is left out. */
    public Performance from(int startTick) {
        tick = startTick;
        while (next < shots.size() && shots.get(next).tick() < startTick) next++;
        return this;
    }

    public int tick() { return tick; }
    public int failedShots() { return failed; }
    public boolean done() { return stopped || next >= shots.size() && sky.idle(); }

    /** Ends it at once; nothing is left behind. */
    public void stop() { stopped = true; sky.clear(); }

    public void tick(Canvas on) {
        if (done()) return;
        while (next < shots.size() && shots.get(next).tick() <= tick) {
            Shot s = shots.get(next++);
            sky.after(0, () -> {
                try { s.effect().fire(launch(s)); }
                catch (RuntimeException e) { failed++; log.accept(name + ", " + s.line() + " (" + s.effect().info().id + "): " + e.getMessage()); }
            });
        }
        sky.tick(on);
        tick++;
    }

    private Launch launch(Shot s) {
        Show.Launcher l = s.launcher();
        double a = Math.toRadians(yaw), side = l.x(), front = l.z();
        return new Launch(sky, lib, s.params(), x + Math.cos(a) * side - Math.sin(a) * front, y + l.y(), z + Math.sin(a) * side + Math.cos(a) * front, yaw,
                Math.max(-80, Math.min(80, l.lean() + s.lean())), l.forward());
    }
}
