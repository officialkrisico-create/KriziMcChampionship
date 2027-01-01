package nl.kmc.crafting;

import nl.kmc.crafting.Blueprint.Box;
import nl.kmc.crafting.Blueprint.Move;
import nl.kmc.crafting.Blueprint.Work;
import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.fx.Effects;
import org.bukkit.*;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.ItemDisplay;
import org.joml.Quaternionf;

import java.util.*;

/** The workshop of one team: it is built from {@link Blueprint}, works on what is delivered, rattles under pressure and grows. */
final class Factory {

    private static final class Piece {
        final Box box; final int part; final BlockDisplay d;
        /** False while it is still falling into its place. */
        boolean settled = true;
        Piece(Box box, int part, BlockDisplay d) { this.box = box; this.part = part; this.d = d; }
    }

    private static final int SLOW = 10, WORK = 24, MAX_WAITING = 10;

    private final Plot plot;
    private final Effects fx;
    private final Material colour;
    private final Random rnd = new Random();
    private final List<Piece> pieces = new ArrayList<>();
    private final List<BlockDisplay> outline = new ArrayList<>();
    private final Deque<Material> waiting = new ArrayDeque<>();
    private int parts;
    private double wheel, belt, crane, globe;
    private boolean rattled;

    // what lies on the plate
    private Material item;
    private ItemDisplay shown;
    private BlockDisplay blob;
    private int phase;

    Factory(Plot plot, Effects fx, Material colour) {
        this.plot = plot; this.fx = fx; this.colour = colour;
        double w = Blueprint.HALF * 2 + 1, z = (Blueprint.FRONT + Blueprint.BACK) / 2.0, l = Blueprint.BACK - Blueprint.FRONT + 0.6;
        for (int side = -1; side <= 1; side += 2) {
            line(YELLOW, 0, z + side * l / 2, w, 0.18, 0);
            line(YELLOW, side * w / 2, z, 0.18, l, 0);
            for (int i = 0; i < 6; i++) line(Material.BLACK_CONCRETE, -5.4 + i * 2.16, z + side * l / 2, 0.7, 0.19, 0.004);
        }
        for (Box b : Blueprint.part(0)) { Piece p = piece(b, 0); place(p, 0, 0, 0, 0); }
        parts = 1;
    }

    private static final Material YELLOW = Material.YELLOW_CONCRETE;

    private void line(Material m, double x, double z, double w, double l, double up) {
        BlockDisplay d = Boxes.block(plot.middle, m);
        Boxes.put(d, plot.wx(x, z), 0.02 + up, plot.wz(x, z), new Quaternionf().rotateY(plot.turn()), w, 0.04, l, 0);
        outline.add(d);
    }

    private Piece piece(Box b, int part) {
        Piece p = new Piece(b, part, Boxes.block(plot.middle, b.trim() ? colour : b.material()));
        pieces.add(p);
        return p;
    }

    int parts() { return parts; }
    Location funnel() { return plot.at(Blueprint.FUNNEL[0], Blueprint.FUNNEL[1], Blueprint.FUNNEL[2]); }
    Location beltEnd() { return parts > 1 ? plot.at(Blueprint.BELT_END[0], Blueprint.BELT_END[1], Blueprint.BELT_END[2]) : plate(); }
    private Location plate() { return plot.at(Blueprint.PLATE[0], Blueprint.PLATE[1], Blueprint.PLATE[2]); }

    // ── Growing ───────────────────────────────────────────────────────────────

    /** Puts the next part on it, out of the sky; after the last one the parts turn to gold one by one. @return the number of the new part, or -1 */
    int grow(int orders) {
        World w = plot.middle.getWorld();
        if (parts >= Blueprint.PARTS) { gild((orders - Blueprint.PARTS) % Blueprint.PARTS); return -1; }
        int n = parts++;
        List<Piece> fresh = new ArrayList<>();
        double x = 0, z = 0;
        for (Box b : Blueprint.part(n)) {
            Piece p = piece(b, n);
            fresh.add(p);
            p.settled = false;
            place(p, 0, 9 + rnd.nextDouble() * 5, 0, 0);
            double[] at = spot(b);
            x += at[0]; z += at[2];
        }
        Location ground = plot.at(x / fresh.size(), 0.02, z / fresh.size());
        w.playSound(ground, Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.6f);
        for (int i = 0; i < fresh.size(); i++) {
            Piece p = fresh.get(i);
            int wait = 4 + 2 * Math.min(12, i);
            fx.later(wait, () -> { if (p.d.isValid()) place(p, 0, 0, 0, 8); });
            fx.later(wait + 10, () -> p.settled = true);
            if (i % 3 == 0) fx.later(wait + 8, () -> { w.playSound(ground, Sound.BLOCK_ANVIL_PLACE, 0.5f, 0.9f + rnd.nextFloat() * 0.6f); fx.sparks(ground.clone().add(0, 1, 0), 6); });
        }
        fx.later(12 + 2 * Math.min(12, fresh.size()), () -> {
            w.playSound(ground, Sound.ITEM_MACE_SMASH_GROUND, 1.2f, 0.8f);
            fx.shockwave(ground, 5, 16, colour);
            fx.chunks(ground, List.of(Material.STONE, colour), 10, 1, 0.25);
        });
        return n;
    }

    private void gild(int part) {
        for (Piece p : pieces) if (p.part == part) p.d.setBlock((p.box.trim() ? Material.RAW_GOLD_BLOCK : p.box.material().name().contains("GLASS") ? Material.YELLOW_STAINED_GLASS : Material.GOLD_BLOCK).createBlockData());
        plot.middle.getWorld().playSound(plot.middle, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1.5f, 1.4f);
        fx.sparks(funnel(), 30);
    }

    // ── Where a box is now ────────────────────────────────────────────────────

    private double[] spot(Box b) {
        return switch (b.move()) {
            case CRANE -> { double c = Math.cos(crane), s = Math.sin(crane); yield new double[]{Blueprint.CRANE[0] + b.x() * c + b.z() * s, Blueprint.CRANE[1] + b.y(), Blueprint.CRANE[2] - b.x() * s + b.z() * c}; }
            case GLOBE -> new double[]{Blueprint.GLOBE[0], Blueprint.GLOBE[1] + b.y(), Blueprint.GLOBE[2]};
            case BELT -> new double[]{1.2 + (b.x() - 1.2 + belt) % 3.6, b.y(), b.z()};
            default -> new double[]{b.x(), b.y(), b.z()};
        };
    }

    private void place(Piece p, double dx, double dy, double dz, int ticks) {
        Box b = p.box;
        double[] at = spot(b);
        double h = b.h();
        Quaternionf q = new Quaternionf().rotateY(plot.turn());
        switch (b.move()) {
            case WHEEL -> q.rotateZ((float) (wheel + b.roll()));
            case WHEEL_BACK -> q.rotateZ((float) (-wheel * 1.45 + b.roll()));
            case CRANE -> q.rotateY((float) crane);
            case GLOBE -> q.rotateY((float) globe).rotateZ((float) b.roll());
            case PRESS -> dy -= down;
            case LEVEL -> { h = b.h() * (0.55 + 0.4 * Math.sin(globe)); dy += h / 2; }
            default -> q.rotateZ((float) b.roll());
        }
        double x = at[0] + dx, z = at[2] + dz;
        Boxes.put(p.d, plot.wx(x, z), at[1] + dy, plot.wz(x, z), q, b.w(), h, b.l(), ticks);
    }

    // ── Working ───────────────────────────────────────────────────────────────

    /** A delivered thing fell into the funnel. */
    void feed(Material m) {
        World w = plot.middle.getWorld();
        w.playSound(funnel(), Sound.BLOCK_BARREL_CLOSE, 0.6f, 1.3f);
        w.spawnParticle(Particle.POOF, funnel(), 3, 0.3, 0.1, 0.3, 0.02);
        if (waiting.size() < MAX_WAITING) waiting.add(m);
    }

    private double down;

    /** Call every two ticks. {@code pressure} runs from 0 (all is well) to 1 (the customer is leaving). */
    void tick(long t, double pressure) {
        boolean busy = item != null || !waiting.isEmpty();
        if (t % SLOW == 0) {
            double speed = busy ? 1 : 0.35;
            wheel += 0.5 * speed; belt = (belt + 0.45 * speed) % 3.6; globe += 0.22; crane = 0.3 * Math.sin(t / 55.0);
            for (Piece p : pieces) switch (p.box.move()) {
                case WHEEL, WHEEL_BACK, CRANE, GLOBE, LEVEL -> { if (p.settled) place(p, 0, 0, 0, SLOW); }
                case BELT -> { if (p.settled) place(p, 0, 0, 0, (p.box.x() - 1.2 + belt) % 3.6 < 0.46 * speed ? 0 : SLOW); }
                default -> { }
            }
            if (parts > 3) plot.middle.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, plot.at(Blueprint.CHIMNEY[0], Blueprint.CHIMNEY[1], Blueprint.CHIMNEY[2]), 0, 0, 0.05, 0, 1);
        }
        work();
        rattle(t, pressure);
    }

    private void work() {
        World w = plot.middle.getWorld();
        if (item == null) {
            if (waiting.isEmpty()) return;
            item = waiting.poll();
            phase = 0;
            shown = Boxes.item(plate(), item);
            shown.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
        }
        Work kind = Blueprint.work(item.name());
        Quaternionf flat = new Quaternionf().rotateY(plot.turn());
        if (phase == 2) Boxes.put(shown, 0, 0.42, 0, flat, 0.8, 0.8, 0.8, 4);
        if (phase == 6) press(1.0, 3);
        if (phase == 9 || phase == 10) hit(kind, w);
        if (phase == 14) press(0, 5);
        if (phase == 16) {                                                       // it leaves over the belt, or it sinks into the machine
            double far = parts > 1 ? Blueprint.BELT_END[0] : 0;
            var d = kind == Work.PRESS ? shown : blob;
            if (d != null) Boxes.put(d, plot.wx(far, 0), parts > 1 ? 0.25 : -0.2, plot.wz(far, 0), flat, 0.45, 0.45, 0.45, 8);
        }
        phase += waiting.size() > 3 ? 4 : 2;
        if (phase >= WORK) { clearPlate(); item = null; }
    }

    private void press(double to, int ticks) {
        down = to;
        for (Piece p : pieces) if (p.box.move() == Move.PRESS) place(p, 0, 0, 0, ticks);
    }

    private void hit(Work kind, World w) {
        Location at = plate();
        Quaternionf flat = new Quaternionf().rotateY(plot.turn());
        switch (kind) {
            case PRESS -> {
                Boxes.put(shown, 0, 0.05, 0, flat, 1.1, 0.12, 1.1, 2);
                w.playSound(at, Sound.BLOCK_ANVIL_LAND, 0.35f, 1.5f);
                w.spawnParticle(Particle.CRIT, at.clone().add(0, 0.3, 0), 12, 0.5, 0.1, 0.4, 0.2);
            }
            case MELT -> {
                blob = Boxes.block(at, Material.SHROOMLIGHT);
                Boxes.put(blob, 0, 0.12, 0, flat, 1, 0.22, 0.8, 0);
                Boxes.hide(shown);
                w.playSound(at, Sound.BLOCK_LAVA_EXTINGUISH, 0.4f, 1.4f);
                fx.sparks(at.clone().add(0, 0.3, 0), 14);
            }
            case PACK -> {
                blob = Boxes.block(at, Material.BARREL);
                Boxes.put(blob, 0, 0.3, 0, flat, 0.6, 0.6, 0.6, 0);
                Boxes.hide(shown);
                w.playSound(at, Sound.BLOCK_WOOL_PLACE, 0.8f, 0.8f);
                w.spawnParticle(Particle.WAX_ON, at.clone().add(0, 0.4, 0), 8, 0.4, 0.2, 0.4, 0);
            }
        }
    }

    private void clearPlate() {
        if (shown != null) shown.remove();
        if (blob != null) blob.remove();
        shown = null; blob = null;
    }

    private void rattle(long t, double pressure) {
        if (pressure <= 0 && !rattled) return;
        if (t % 4 != 0) return;
        rattled = pressure > 0;
        double far = 0.07 * pressure;
        for (Piece p : pieces) if (p.part == 0 && p.box.move() == Move.NONE) place(p, (rnd.nextDouble() - 0.5) * 2 * far, rnd.nextDouble() * far, (rnd.nextDouble() - 0.5) * 2 * far, 2);
        if (!rattled) return;
        World w = plot.middle.getWorld();
        if (rnd.nextDouble() < 0.3 + 0.7 * pressure) w.spawnParticle(pressure > 0.6 ? Particle.LARGE_SMOKE : Particle.SMOKE, funnel(), (int) (2 + 6 * pressure), 0.5, 0.2, 0.5, 0.04);
        int every = pressure > 0.7 ? 8 : pressure > 0.35 ? 12 : 20;
        if (t % every == 0) w.playSound(plot.middle, Sound.BLOCK_NOTE_BLOCK_BASEDRUM, 0.8f, (float) (0.7 + 0.6 * pressure));
        if (pressure > 0.6 && t % 40 == 0) w.playSound(funnel(), Sound.BLOCK_FIRE_EXTINGUISH, 0.5f, 0.7f);
    }

    /** The order is done: the press slams, light shoots up out of the machine. */
    void cheer(boolean golden) {
        World w = plot.middle.getWorld();
        Location at = plate();
        fx.shockwave(plot.at(0, 0.02, 0), golden ? 7 : 4, 16, golden ? Material.GOLD_BLOCK : colour);
        fx.beam(funnel(), golden ? 26 : 16, golden ? 1.6 : 1, golden ? 60 : 36, golden ? Material.OCHRE_FROGLIGHT : Material.SEA_LANTERN, golden ? Material.YELLOW_STAINED_GLASS : glass(colour));
        if (golden) fx.chunks(at, List.of(Material.GOLD_BLOCK, Material.RAW_GOLD_BLOCK), 18, 1.6, 0.3);
        w.playSound(at, Sound.BLOCK_PISTON_EXTEND, 1f, 0.6f);
    }

    /** The customer kicked against it on his way out. */
    void cough() {
        World w = plot.middle.getWorld();
        w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, funnel(), 14, 0.5, 0.3, 0.5, 0.04);
        w.playSound(funnel(), Sound.ENTITY_GENERIC_EXTINGUISH_FIRE, 1f, 0.6f);
        fx.chunks(funnel(), List.of(Material.COAL_BLOCK, Material.IRON_BLOCK), 8, 0.9, 0.2);
        waiting.clear();
    }

    static Material glass(Material concrete) {
        Material m = Material.matchMaterial(concrete.name().replace("CONCRETE", "STAINED_GLASS"));
        return m != null ? m : Material.WHITE_STAINED_GLASS;
    }

    void clear() {
        clearPlate();
        item = null;
        waiting.clear();
        for (Piece p : pieces) p.d.remove();
        for (BlockDisplay d : outline) d.remove();
        pieces.clear(); outline.clear();
    }
}
