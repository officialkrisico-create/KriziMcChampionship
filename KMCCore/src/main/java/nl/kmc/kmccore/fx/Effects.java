package nl.kmc.kmccore.fx;

import org.bukkit.*;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.joml.Quaternionf;

import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.IntFunction;

/**
 * The effects every game can use: shockwaves, cracks, thrown chunks, falling pieces, beams of light, sparks and items that fly. They are
 * pictures only: nobody is hit and no block changes. A game makes one, lets it go in its cleanup with {@link #clear()}, and does not have to
 * tick it. During a pause they hang still.
 *
 * <p>There is a ceiling on the number of parts at the same time. What does not fit is left out, but its {@code after} still runs, so a game
 * may hang its own steps on it.</p>
 */
public final class Effects {

    static final int STEP = 2;
    /** Parts at the same time, over all effects of one game. */
    public static final int MAX_PARTS = 500;

    private abstract static class Running {
        final List<Display> parts = new ArrayList<>();
        int age = -STEP;
        Runnable after;
        /** Shows the state at {@code age} (0 is the first time). @return false when it is over */
        abstract boolean show();
    }

    private final JavaPlugin plugin;
    private final BooleanSupplier paused;
    private final Random rnd = new Random();
    private final List<Running> running = new ArrayList<>();
    private final List<Running> fresh = new ArrayList<>();
    private BukkitTask task;
    private int parts;
    private boolean closed;

    public Effects(JavaPlugin plugin, BooleanSupplier paused) { this.plugin = plugin; this.paused = paused; }

    /** The number of displays that are there now. */
    public int parts() { return parts; }

    private boolean room(int n) { return !closed && parts + n <= MAX_PARTS; }

    private void start(Running r, Runnable after) {
        if (closed) return;
        r.after = after;
        fresh.add(r);
        if (task == null) task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, STEP);
    }

    private BlockDisplay block(Running r, Location at, Material m) { return add(r, Boxes.block(at, m)); }
    private <D extends Display> D add(Running r, D d) { r.parts.add(d); parts++; return d; }

    private void tick() {
        if (paused.getAsBoolean()) return;
        running.addAll(fresh);
        fresh.clear();
        for (Iterator<Running> it = running.iterator(); it.hasNext(); ) {
            Running r = it.next();
            r.age += STEP;
            boolean more;
            try { more = r.show(); } catch (RuntimeException e) { plugin.getLogger().warning("effect stopped: " + e); more = false; }
            if (more) continue;
            it.remove();
            drop(r);
            if (r.after != null) try { r.after.run(); } catch (RuntimeException e) { plugin.getLogger().warning("after an effect: " + e); }
            if (closed) return;                                            // the game stopped in what came after
        }
        if (running.isEmpty() && fresh.isEmpty() && task != null) { task.cancel(); task = null; }
    }

    private void drop(Running r) { for (Display d : r.parts) d.remove(); parts -= r.parts.size(); r.parts.clear(); }

    /** Takes everything away at once; nothing that had to come after it runs any more. */
    public void clear() {
        closed = true;
        running.forEach(this::drop);
        fresh.forEach(this::drop);
        if (task != null) { task.cancel(); task = null; }
    }

    // ── The effects ───────────────────────────────────────────────────────────

    /** Pieces of a floor break off, tilt and drop into the deep. {@code corner}: the lowest corner of cell (0, 0); the biggest pieces go first when there is not room for all. */
    public void collapse(Location corner, List<FxMath.Slab> slabs, IntFunction<Material> what, double thick) {
        List<FxMath.Slab> all = new ArrayList<>(slabs);
        all.sort(Comparator.comparingInt(FxMath.Slab::area).reversed());
        int n = Math.min(all.size(), closed ? 0 : MAX_PARTS - parts);
        if (n <= 0) return;
        double[][] go = new double[n][];
        for (int i = 0; i < n; i++) {
            double lean = Math.min(1, 5.0 / Math.max(all.get(i).w(), all.get(i).d()));
            go[i] = new double[]{(rnd.nextDouble() - 0.5) * 1.4 * lean, (rnd.nextDouble() - 0.5) * 0.8, (rnd.nextDouble() - 0.5) * 1.4 * lean, 2.5 + rnd.nextDouble() * 3};
        }
        Running r = new Running() {
            @Override boolean show() {
                int ticks = age == 0 ? 0 : age == STEP ? 10 : age == STEP + 10 ? 14 : -1;
                if (ticks < 0) return age < 26;
                double far = age == 0 ? 0 : age == STEP ? 0.45 : 1.7, deep = age == 0 ? 0 : age == STEP ? 1 : 7;
                for (int i = 0; i < n; i++) {
                    var s = all.get(i);
                    double[] g = go[i];
                    Boxes.put(parts.get(i), s.x() + s.w() / 2.0, thick / 2 - g[3] * deep, s.z() + s.d() / 2.0,
                            new Quaternionf().rotateXYZ((float) (g[0] * far), (float) (g[1] * far), (float) (g[2] * far)), s.w(), thick, s.d(), ticks);
                }
                return true;
            }
        };
        for (int i = 0; i < n; i++) block(r, corner, what.apply(all.get(i).what()));
        start(r, null);
    }

    /** Runs something after a while, together with the pause and the cleanup of the effects. */
    public void later(int ticks, Runnable what) {
        start(new Running() { @Override boolean show() { return age < ticks; } }, what);
    }

    /** A ring that runs over the floor and sinks away at the edge. */
    public void shockwave(Location at, double radius, int ticks, Material m) {
        int n = FxMath.ringPieces(radius);
        if (!room(n)) return;
        Running r = new Running() {
            @Override boolean show() {
                double t = FxMath.easeOut((age + STEP) / (double) ticks), far = 0.3 + (radius - 0.3) * t, high = 0.7 * (1 - t) + 0.04;
                double wide = 2 * far * Math.tan(Math.PI / n);
                for (int i = 0; i < n; i++) {
                    double a = i * Math.PI * 2 / n;
                    Boxes.put(parts.get(i), Math.cos(a) * far, high / 2, Math.sin(a) * far, new Quaternionf().rotateY((float) -a).rotateZ(0.4f), 0.35 + 0.25 * (1 - t), high, wide, STEP);
                }
                return age + STEP <= ticks;
            }
        };
        for (int i = 0; i < n; i++) block(r, at, m);
        start(r, null);
    }

    /** The floor tears open, glows, and closes again after {@code ticks}. */
    public void crack(Location at, double radius, int ticks, Material glow) {
        List<FxMath.Segment> lines = FxMath.crack(rnd, radius < 2 ? 5 : 7, radius);
        if (!room(lines.size() * 2)) return;
        Running r = new Running() {
            @Override boolean show() {
                double open = (age + STEP) / 10.0, shut = Math.min(1, (ticks - age) / 12.0);
                if (age > 14 && age < ticks - 12) return true;                  // nothing changes in between
                for (int i = 0; i < lines.size(); i++) {
                    var s = lines.get(i);
                    double k = Math.max(0.001, Math.min(1, open - s.delay()));
                    double mx = s.x1() + (s.x2() - s.x1()) * k / 2, mz = s.z1() + (s.z2() - s.z1()) * k / 2;
                    Quaternionf q = new Quaternionf().rotateY((float) -Math.atan2(s.z2() - s.z1(), s.x2() - s.x1()));
                    double w = Math.max(0.001, s.width() * k * shut);
                    Boxes.put(parts.get(2 * i), mx, 0.015, mz, q, s.length() * k + 0.05, 0.02, w * 1.7, STEP);
                    Boxes.put(parts.get(2 * i + 1), mx, 0.022, mz, q, s.length() * k, 0.03, w * 0.7, STEP);
                }
                return age < ticks;
            }
        };
        for (int i = 0; i < lines.size(); i++) { block(r, at, Material.BLACK_CONCRETE); block(r, at, glow); }
        start(r, null);
    }

    /** Pieces fly up and outwards, tumble, and lie on the floor for a moment before they shrink away. */
    public void chunks(Location at, List<Material> of, int count, double power, double size) {
        int n = Math.min(count, 24);
        if (of.isEmpty() || !room(n)) return;
        double[][] go = new double[n][];
        for (int i = 0; i < n; i++) {
            double a = rnd.nextDouble() * Math.PI * 2, out = power * (0.04 + rnd.nextDouble() * 0.1), up = power * (0.3 + rnd.nextDouble() * 0.25);
            go[i] = new double[]{Math.cos(a) * out, up, Math.sin(a) * out, size * (0.6 + rnd.nextDouble() * 0.8), rnd.nextDouble() * 0.5 - 0.25, rnd.nextDouble() * 0.5 - 0.25};
        }
        double longest = 0;
        for (double[] g : go) longest = Math.max(longest, FxMath.airTime(g[1]));
        int end = (int) longest + 20;
        Running r = new Running() {
            @Override boolean show() {
                for (int i = 0; i < n; i++) {
                    double[] g = go[i];
                    double air = FxMath.airTime(g[1]), t = Math.min(air, age + STEP), rest = age - air;
                    if (rest > STEP && rest < 8) continue;
                    double s = g[3] * (rest <= 8 ? 1 : Math.max(0.001, 1 - (rest - 8) / 10));
                    Boxes.put(parts.get(i), g[0] * t, FxMath.thrown(g[1], t) + s / 2, g[2] * t, new Quaternionf().rotateY((float) (g[4] * t)).rotateX((float) (g[5] * t)), s, s, s, STEP);
                }
                return age < end;
            }
        };
        for (int i = 0; i < n; i++) block(r, at, of.get(rnd.nextInt(of.size())));
        start(r, null);
    }

    /** A pillar of light from the floor: it shoots up, stands, and thins out. */
    public void beam(Location at, double height, double width, int ticks, Material core, Material glass) {
        if (!room(3)) return;
        Running r = new Running() {
            @Override boolean show() {
                double t = (age + STEP) / (double) (ticks + STEP), h = height * FxMath.easeOut(Math.min(1, t * 4)), w = Math.max(0.001, width * FxMath.swell(t, 0.25));
                for (int i = 0; i < 3; i++) {
                    double f = i == 0 ? 0.35 : i == 1 ? 0.8 : 1.15;
                    Boxes.put(parts.get(i), 0, h / 2, 0, new Quaternionf().rotateY((float) (age * (i == 1 ? 0.05 : -0.04))), w * f, h, w * f, STEP);
                }
                return age < ticks;
            }
        };
        block(r, at, core); block(r, at, glass); block(r, at, glass);
        start(r, null);
    }

    /** Sparks that jump off something hot or hard. */
    public void sparks(Location at, int count) {
        at.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, at, count, 0.15, 0.15, 0.15, 0.35);
        at.getWorld().spawnParticle(Particle.LAVA, at, Math.max(1, count / 5), 0.1, 0.1, 0.1, 0);
    }

    /** An item flies from one place to another with a bow, spinning, and gets smaller at the end; {@code after} runs when it arrives. */
    public void fly(Material item, Location from, Location to, double height, int ticks, double size, Runnable after) {
        if (!room(1) || !Objects.equals(from.getWorld(), to.getWorld())) { later(ticks, after); return; }
        double[] a = {0, 0, 0}, b = {to.getX() - from.getX(), to.getY() - from.getY(), to.getZ() - from.getZ()};
        Running r = new Running() {
            @Override boolean show() {
                double t = (age + STEP) / (double) ticks, s = size * (t < 0.2 ? Math.max(0.1, t * 5) : t > 0.8 ? Math.max(0.15, (1 - t) * 4 + 0.2) : 1);
                double[] p = FxMath.arc(a, b, height, t);
                Boxes.put(parts.get(0), p[0], p[1], p[2], new Quaternionf().rotateY((float) (age * 0.22)).rotateX((float) (age * 0.09)), s, s, s, STEP);
                return age + STEP <= ticks;
            }
        };
        ItemDisplay d = add(r, Boxes.item(from, item));
        d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
        start(r, after);
    }

    /** A heavy block drops out of the sky; its shadow grows on the spot where it lands. {@code after} runs at the blow, the picture of the blow is included. */
    public void fall(Location to, Material m, double size, double from, int ticks, Runnable after) {
        if (!room(2)) { later(ticks, after); return; }
        Running r = new Running() {
            @Override boolean show() {
                double t = (age + STEP) / (double) ticks, shade = size * Math.min(1, 0.2 + t);
                Boxes.put(parts.get(0), 0, 0.012, 0, new Quaternionf(), shade, 0.015, shade, STEP);
                Boxes.put(parts.get(1), 0, from * FxMath.drop(t) + size / 2, 0, new Quaternionf().rotateY((float) (t * 1.5)), size, size, size, STEP);
                return age + STEP <= ticks;
            }
        };
        block(r, to, Material.BLACK_CONCRETE); block(r, to, m);
        start(r, () -> {
            to.getWorld().playSound(to, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.5f, 0.8f);
            shockwave(to, size * 2.2, 14, m);
            chunks(to, List.of(m), 8, 0.8, size * 0.25);
            if (after != null) after.run();
        });
    }
}
