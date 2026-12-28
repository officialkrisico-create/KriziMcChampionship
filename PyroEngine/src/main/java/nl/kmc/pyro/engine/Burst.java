package nl.kmc.pyro.engine;

import java.util.ArrayList;
import java.util.List;

/** The moment a shell opens. The helpers make stars that end up exactly as far away as you ask. */
public final class Burst {

    public final Launch launch;
    public final Sky sky;
    public final Params params;
    public final double x, y, z;
    private int made;
    private final Effect breaks;

    public Burst(Launch launch, double x, double y, double z) {
        this.launch = launch; this.sky = launch.sky; this.params = launch.params;
        this.x = x; this.y = y; this.z = z;
        breaks = params.text("break").isEmpty() ? null : launch.lib.get(params.text("break"));
    }

    /** A number of stars from the settings, less when the quality is lower. */
    public int count(String param) { return count(params.num(param)); }
    public int count(double n) { return Math.max(Math.min(4, (int) n), (int) Math.round(n * sky.budget.quality)); }

    public void sound(Canvas.Cue cue, double volume, double pitch) { sky.canvas().sound(cue, x, y, z, volume * params.num("volume", 1), pitch); }

    /** The normal bang, deeper for a bigger shell. */
    public void bang() {
        double size = params.num("size", 9);
        sound(size >= 13 ? Canvas.Cue.BURST_BIG : Canvas.Cue.BURST, Math.min(2, 0.6 + size / 15), Math.max(0.5, 1.25 - size / 30));
    }

    /** Directions that are spread evenly over a sphere, turned at random. */
    public List<double[]> sphere(int n) {
        List<double[]> out = new ArrayList<>();
        double turn = sky.rnd.nextDouble() * Math.PI * 2, golden = Math.PI * (3 - Math.sqrt(5));
        for (int i = 0; i < n; i++) {
            double h = 1 - 2 * (i + 0.5) / n, r = Math.sqrt(1 - h * h), a = turn + golden * i;
            out.add(new double[]{Math.cos(a) * r, h, Math.sin(a) * r});
        }
        return out;
    }

    /** A circle that is tilted (degrees) towards the audience: 0 = flat, 90 = upright. */
    public List<double[]> circle(int n, double tilt) { return circle(n, tilt, 0); }

    /** A tilted circle that is also rolled sideways (degrees). */
    public List<double[]> circle(int n, double tilt, double roll) {
        List<double[]> out = new ArrayList<>();
        double t = Math.toRadians(tilt), r = Math.toRadians(roll);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n, right = Math.cos(a), up = Math.sin(a) * Math.sin(t);
            out.add(turn(right * Math.cos(r) - up * Math.sin(r), right * Math.sin(r) + up * Math.cos(r), Math.sin(a) * Math.cos(t)));
        }
        return out;
    }

    /** How much further than {@code size} something must be thrown to get that high in spite of gravity. */
    public double againstGravity(double life) {
        double drag = params.num("drag", 0.9), g = params.num("gravity", 0.012), want = params.num("size", 9), low = 1, high = 12;
        for (int k = 0; k < 24; k++) {
            double f = (low + high) / 2, v = want * f * (1 - drag) / drag / (1 - Math.pow(drag, life)), y = 0;
            for (int i = 0; i < life && v > 0; i++) { v = v * drag - g; if (v > 0) y += v; }
            if (y < want) low = f; else high = f;
        }
        return high;
    }

    /** From (right, up, towards the audience) to the directions of the world. */
    public double[] turn(double right, double up, double front) {
        return new double[]{right * launch.sideX() - front * launch.sideZ(), up, right * launch.sideZ() + front * launch.sideX()};
    }

    /** A star that flies in this direction and gets {@code size} times {@code reach} times the length of it away. */
    public Star star(double[] dir, double reach) {
        Star s = new Star();
        s.x = x; s.y = y; s.z = z;
        s.drag = params.num("drag", 0.9);
        s.gravity = params.num("gravity", 0.012);
        s.life = Math.max(2, (int) Math.round(params.num("life", 36) * (0.92 + 0.16 * sky.rnd.nextDouble())));
        double v = params.num("size", 9) * reach * (1 - s.drag) / s.drag / (1 - Math.pow(s.drag, s.life));
        s.vx = dir[0] * v; s.vy = dir[1] * v; s.vz = dir[2] * v;
        s.color = params.colors().pick(made);
        double trail = params.num("trail", 0);
        if (trail > 0) s.tail = new Star.Tail(params.num("tail-spacing", 0.55), (int) Math.round(trail), 0.25, 0.03, null);
        launch.decorate(s);
        if (breaks instanceof Effect.Shell && made % 3 == 0) {
            var before = s.onEnd;
            s.onEnd = e -> {
                if (before != null) before.accept(e);
                launch.openAt(breaks, e.x, e.y, e.z, "size", Math.max(1.5, params.num("size", 9) * 0.3), "stars", 12.0, "life", 16.0, "break", "", "volume", 0.3);
            };
        }
        made++;
        sky.add(s);
        return s;
    }

    /** Puts something after whatever already happens at the end of a star. */
    public static void atEnd(Star s, java.util.function.Consumer<Star> what) {
        var before = s.onEnd;
        s.onEnd = before == null ? what : e -> { before.accept(e); what.accept(e); };
    }

    public static void eachTick(Star s, java.util.function.Consumer<Star> what) {
        var before = s.onTick;
        s.onTick = before == null ? what : e -> { before.accept(e); what.accept(e); };
    }
}
