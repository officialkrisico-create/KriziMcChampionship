package nl.kmc.pyro.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Everything that is in the air for one performance (a show, a test, a round of Pyro Panic). It moves the stars, does
 * what was planned for later and draws. {@link #clear()} ends all of it at once; there are no entities or tasks to
 * clean up. The same seed gives the same picture.
 */
public final class Sky {

    private record Later(long tick, long order, Runnable what) { }

    /** Stars are drawn every second tick, gliding to where they are two ticks later. */
    private static final int HEAD = 2;

    public final Random rnd;
    public final Budget budget;
    private final List<Star> stars = new ArrayList<>(), born = new ArrayList<>();
    private final PriorityQueue<Later> later = new PriorityQueue<>((a, b) -> a.tick != b.tick ? Long.compare(a.tick, b.tick) : Long.compare(a.order, b.order));
    private final Consumer<Throwable> onError;
    private Canvas canvas;
    private long tick, order;
    private int errors;

    public Sky(long seed, Budget budget, Consumer<Throwable> onError) {
        this.rnd = new Random(seed);
        this.budget = budget;
        this.onError = onError;
    }

    public long tick() { return tick; }
    public int stars() { return stars.size() + born.size(); }
    public boolean idle() { return stars.isEmpty() && born.isEmpty() && later.isEmpty(); }
    public int errors() { return errors; }

    /** Where to draw right now; only during {@link #tick(Canvas)}. */
    public Canvas canvas() { return canvas; }

    /** Adds a star; false when the sky is full. */
    public boolean add(Star s) {
        if (stars() >= budget.maxStars) return false;
        born.add(s);
        return true;
    }

    /** Does something this many ticks from now (0 = still this tick). */
    public void after(int ticks, Runnable what) { later.add(new Later(tick + Math.max(0, ticks), order++, what)); }

    /** Does something every tick for a while; gets the number of the tick, from 0. */
    public void during(int ticks, IntConsumer what) {
        if (ticks > 0) step(0, ticks, what);
    }

    private void step(int i, int ticks, IntConsumer what) {
        after(i == 0 ? 0 : 1, () -> {
            what.accept(i);
            if (i + 1 < ticks) step(i + 1, ticks, what);
        });
    }

    public void clear() {
        stars.clear();
        born.clear();
        later.clear();
    }

    /** One tick. A mistake in one effect stops only that part. */
    public void tick(Canvas on) {
        canvas = on;
        while (!later.isEmpty() && later.peek().tick <= tick) {
            Later l = later.poll();
            try { l.what.run(); } catch (Throwable t) { failed(t); }
        }
        stars.addAll(born);
        born.clear();
        int keep = 0;
        for (int i = 0; i < stars.size(); i++) {
            Star s = stars.get(i);
            boolean alive;
            try { alive = move(s); } catch (Throwable t) { failed(t); alive = false; }
            if (alive) stars.set(keep++, s);
        }
        stars.subList(keep, stars.size()).clear();
        tick++;
        canvas = null;
    }

    private void failed(Throwable t) {
        errors++;
        onError.accept(t);
    }

    private boolean move(Star s) {
        if (s.age >= s.life) {
            if (s.onEnd != null) s.onEnd.accept(s);
            return false;
        }
        if (s.motion != null) s.motion.steer(s, rnd);
        s.vx *= s.drag;
        s.vz *= s.drag;
        s.vy = s.vy * s.drag - s.gravity;
        double ox = s.x, oy = s.y, oz = s.z;
        s.x += s.vx; s.y += s.vy; s.z += s.vz;
        if (!Double.isFinite(s.x + s.y + s.z)) return false;
        int rgb = s.rgb();
        boolean lit = rgb != ColorRun.DARK && (s.twinkle == null || s.twinkle.lit(s));
        if (lit && s.age % HEAD == 0) for (int m = 0; m < s.mass; m++) {
            double jx = m == 0 ? 0 : rnd.nextGaussian() * s.thickness, jy = m == 0 ? 0 : rnd.nextGaussian() * s.thickness, jz = m == 0 ? 0 : rnd.nextGaussian() * s.thickness;
            if (budget.allow(false)) canvas.ember(s.x + jx, s.y + jy, s.z + jz, s.x + s.vx * HEAD + jx, s.y + s.vy * HEAD + jy, s.z + s.vz * HEAD + jz, rgb, HEAD + 1);
        }
        if (s.tail != null && lit) tail(s, ox, oy, oz, rgb);
        if (s.onTick != null) s.onTick.accept(s);
        s.age++;
        return true;
    }

    private void tail(Star s, double ox, double oy, double oz, int rgb) {
        Star.Tail t = s.tail;
        double dx = s.x - ox, dy = s.y - oy, dz = s.z - oz, len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-6) return;
        double at = s.untilTail;
        int c = t.color() == null ? ColorRun.dim(rgb, 0.8) : t.color().at(s.progress());
        for (int n = 0; at <= len && n < 24; at += Math.max(0.1, t.spacing()), n++) {
            if (c == ColorRun.DARK || !budget.allow(true)) continue;
            double f = at / len, j = t.jitter();
            double x = ox + dx * f + (j > 0 ? rnd.nextGaussian() * j : 0), y = oy + dy * f + (j > 0 ? rnd.nextGaussian() * j : 0), z = oz + dz * f + (j > 0 ? rnd.nextGaussian() * j : 0);
            int ticks = Math.max(2, (int) Math.round(t.ticks() * (0.6 + 0.8 * rnd.nextDouble())));      // not all of it goes out at once
            canvas.ember(x, y, z, x, y - t.drop() * ticks / t.ticks(), z, c, ticks);
        }
        s.untilTail = Math.max(0, at - len);
    }
}
