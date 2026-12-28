package nl.kmc.pyro.engine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** One firing: which settings, from where and in which direction. Yaw is where the audience is (Minecraft degrees). */
public final class Launch {

    /** What gravity does to a rising shell, per tick. */
    static final double LIFT_GRAVITY = 0.045;

    public final Sky sky;
    public final EffectLibrary lib;
    public final Params params;
    public final double x, y, z, yaw, lean, forward;
    final int depth;
    private List<Effect.Detail> details;

    public Launch(Sky sky, EffectLibrary lib, Params params, double x, double y, double z, double yaw, double lean, double forward) {
        this(sky, lib, params, x, y, z, yaw, lean, forward, 0);
    }

    private Launch(Sky sky, EffectLibrary lib, Params params, double x, double y, double z, double yaw, double lean, double forward, int depth) {
        this.sky = sky; this.lib = lib; this.params = params;
        this.x = x; this.y = y; this.z = z; this.yaw = yaw; this.lean = lean; this.forward = forward; this.depth = depth;
    }

    /** Puts the details of the settings ("strobe+crackling") on a star. */
    public void decorate(Star s) {
        if (details == null) {
            details = new ArrayList<>();
            for (String one : params.text("detail").split("\\+")) if (lib.get(one.trim()) instanceof Effect.Detail d) details.add(d);
        }
        for (Effect.Detail d : details) d.apply(s, params, sky);
    }

    /** Unit vector to the right as the audience sees it. */
    public double sideX() { return Math.cos(Math.toRadians(yaw)); }
    public double sideZ() { return Math.sin(Math.toRadians(yaw)); }

    /** The direction it is fired in: up, leaning to the side and towards or away from the audience. */
    public double[] direction() {
        double a = Math.toRadians(lean), b = Math.toRadians(forward);
        double side = Math.sin(a), front = Math.sin(b) * Math.cos(a), up = Math.cos(a) * Math.cos(b);
        return new double[]{side * sideX() - front * sideZ(), up, side * sideZ() + front * sideX()};
    }

    /** Ticks a shell needs to its highest point. */
    public static int riseTicks(double height, double speed) { return (int) Math.max(4, Math.round(Math.sqrt(2 * height / LIFT_GRAVITY) / speed)); }

    /** Sends up a shell that opens at its highest point. */
    public void shell(Consumer<Burst> open) {
        double height = params.num("height", 30), speed = params.num("speed", 1);
        int up = riseTicks(height, speed);
        double[] d = direction();
        Star s = new Star();
        s.x = x; s.y = y; s.z = z;
        s.drag = 1;
        s.gravity = LIFT_GRAVITY * speed * speed;
        double v = s.gravity * (up + 1);
        double power = 2 * height / (v * up);                       // discrete steps: exactly this height when fired straight up
        s.gravity *= power; v *= power;
        s.vx = d[0] * v; s.vy = d[1] * v; s.vz = d[2] * v;
        s.life = up;
        s.color = new ColorRun(0xFFD9A0);
        s.tail = new Star.Tail(0.8, 8, 0.2, 0.05, new ColorRun(0xC87A30));
        s.onEnd = end -> open.accept(new Burst(this, end.x, end.y, end.z));
        sound(Canvas.Cue.LIFT, 0.8, 0.8 + 0.4 * sky.rnd.nextDouble());
        sky.add(s);
    }

    public void sound(Canvas.Cue cue, double volume, double pitch) { sky.canvas().sound(cue, x, y, z, volume * params.num("volume", 1), pitch); }

    /** The effect named by one of the parameters. */
    public Effect other(String param) {
        Effect e = lib.get(params.text(param));
        if (e == null) throw new IllegalArgumentException("effect '" + params.text(param) + "' bestaat niet");
        if (depth >= 3) throw new IllegalArgumentException("te veel effecten in elkaar");
        return e;
    }

    /** What was set for this firing, as far as the other effect knows it, over the defaults of that effect. */
    public Params passOn(Effect e, Object... changes) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (var p : e.info().params().values()) {
            Object v = params.all().get(p.name());
            if (v != null && params.isGiven(p.name()) && !p.name().equals("effect")) m.put(p.name(), v);
        }
        for (int i = 0; i < changes.length; i += 2) if (e.info().params().containsKey((String) changes[i])) m.put((String) changes[i], changes[i + 1]);
        List<String> ignored = new ArrayList<>();
        return e.info().read(m, lib, ignored);
    }

    /** The same launcher, for another effect, leaning further and standing aside. */
    public Launch leaning(Effect e, double extraLean, double aside, Object... changes) {
        return new Launch(sky, lib, passOn(e, changes), x + sideX() * aside, y, z + sideZ() * aside, yaw,
                Math.max(-80, Math.min(80, lean + extraLean)), forward, depth + 1);
    }

    /** Opens a shell effect right there in the sky, without a lift. */
    public void openAt(Effect e, double ax, double ay, double az, Object... changes) {
        if (!(e instanceof Effect.Shell s)) throw new IllegalArgumentException("'" + e.info().id + "' kan niet in de lucht opengaan");
        s.burst(new Burst(new Launch(sky, lib, passOn(e, changes), ax, ay, az, yaw, 0, 0, depth + 1), ax, ay, az));
    }
}
