package nl.kmc.pyro.engine;

import java.util.Random;
import java.util.function.Consumer;

/** One burning star: where it is, how it moves and what it leaves behind. Distances in blocks, times in ticks. */
public final class Star {

    /** What a star leaves behind: every {@code spacing} blocks a dot that glows {@code ticks} and sinks {@code drop} blocks. */
    public record Tail(double spacing, int ticks, double drop, double jitter, ColorRun color) { }

    /** Changes the speed of a star, every tick. */
    public interface Motion { void steer(Star s, Random rnd); }

    /** Is the star lit on this tick? */
    public interface Twinkle { boolean lit(Star s); }

    public double x, y, z, vx, vy, vz;
    /** Part of its speed a star keeps every tick, and what gravity adds to its fall every tick. */
    public double drag = 0.9, gravity = 0.012;
    public int age, life = 36;
    public ColorRun color = new ColorRun(0xFFFFFF);
    /** Shifts the colour in time (a wave through the burst). */
    public double colorShift;
    /** From this part of its life the star burns out. */
    public double fadeFrom = 0.7;
    /** How many dots a star is made of: more = thicker. */
    public int mass = 1;
    public double thickness = 0.12;
    public Tail tail;
    public Motion motion;
    public Twinkle twinkle;
    public Consumer<Star> onTick, onEnd;
    /** Own memory of the motion (an angle, a phase). */
    public double phase, spin;
    double untilTail;

    public double progress() { return Math.min(1, (double) age / Math.max(1, life)); }

    public int rgb() {
        int c = color.at(progress() + colorShift);
        double p = progress();
        return p <= fadeFrom ? c : ColorRun.dim(c, 1 - 0.75 * (p - fadeFrom) / (1 - fadeFrom));
    }

    public double speed() { return Math.sqrt(vx * vx + vy * vy + vz * vz); }
}
