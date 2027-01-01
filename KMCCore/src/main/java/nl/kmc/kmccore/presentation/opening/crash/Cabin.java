package nl.kmc.kmccore.presentation.opening.crash;

import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.lobby.living.Figure;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The plane: a cabin to sit in, high above the sea. It does not move itself, the clouds do. Its nose points north. */
final class Cabin {

    private static final double ROW = 1.5, CLOUD_RUN = 190;
    private static final int CLOUDS = 26, CLOUD_TICKS = 50;

    private enum Kind { HULL, ROOF, LAMP, SEAT }

    private static final class Part {
        BlockDisplay d; Kind kind; double x, y, z, w, h, l; float turn; int segment; boolean gone;
    }

    private final Location at;
    private final int rows, segments;
    private final double length;
    private final List<Part> parts = new ArrayList<>();
    private final List<BlockDisplay> clouds = new ArrayList<>();
    private final double[][] cloud = new double[CLOUDS][];
    private final List<Entity> seats = new ArrayList<>();
    private final Random rnd = new Random(1);
    private boolean dark;
    private org.bukkit.entity.TextDisplay sign;

    /** @param floor the middle of the floor */
    Cabin(Location floor, int rows) {
        at = floor.clone();
        at.setYaw(0);
        at.setPitch(0);
        this.rows = rows;
        segments = rows + 3;
        length = segments * ROW;
        hull();
        for (int i = 0; i < rows * CrashPlan.ABREAST; i++) seat(i);
        for (int i = 0; i < CLOUDS; i++) {
            double side = i % 2 == 0 ? 1 : -1;
            cloud[i] = new double[]{side * (9 + rnd.nextDouble() * 34), -14 + rnd.nextDouble() * 24, 5 + rnd.nextDouble() * 9, 1.5 + rnd.nextDouble() * 2.5, 8 + rnd.nextDouble() * 12};
            BlockDisplay d = Boxes.block(at, i % 3 == 0 ? Material.WHITE_WOOL : Material.SNOW_BLOCK);
            d.addScoreboardTag(Figure.TAG);
            d.setViewRange(8);
            clouds.add(d);
        }
    }

    private Part part(Kind k, Material m, double x, double y, double z, double w, double h, double l) {
        Part p = new Part();
        p.kind = k; p.x = x; p.y = y; p.z = z; p.w = w; p.h = h; p.l = l;
        p.d = Boxes.block(at, m);
        p.d.addScoreboardTag(Figure.TAG);
        p.d.setViewRange(8);
        parts.add(p);
        return p;
    }

    private void hull() {
        double end = length / 2;
        part(Kind.HULL, Material.GRAY_CONCRETE, 0, -0.1, 0, 5.3, 0.2, length);
        part(Kind.HULL, Material.BLUE_CONCRETE, 0, 0.01, 0, 1.1, 0.02, length);
        part(Kind.HULL, Material.LIGHT_GRAY_CONCRETE, 0, -0.9, 0, 3.6, 1.4, length);                    // the belly
        for (int s = -1; s <= 1; s += 2) {
            part(Kind.HULL, Material.WHITE_CONCRETE, s * 2.6, 0.5, 0, 0.2, 1, length);
            part(Kind.HULL, Material.RED_CONCRETE, s * 2.72, 0.75, 0, 0.06, 0.3, length);
            part(Kind.HULL, Material.WHITE_CONCRETE, s * 2.6, 2.05, 0, 0.2, 0.6, length);
            part(Kind.HULL, Material.LIGHT_GRAY_CONCRETE, s * 2.0, 2.2, 0, 1, 0.4, length - 1);          // luggage
            for (int i = 0; i <= segments; i++) part(Kind.HULL, Material.WHITE_CONCRETE, s * 2.6, 1.38, -end + i * ROW, 0.2, 0.76, 0.6);
            Part wing = part(Kind.HULL, Material.WHITE_CONCRETE, s * 10, -0.3, 1, 15, 0.25, 3.2);
            wing.turn = s * 0.06f;
            part(Kind.HULL, Material.GRAY_CONCRETE, s * 7, -1.1, -0.6, 1.3, 1.3, 3);
            part(Kind.HULL, Material.RED_CONCRETE, s * 17.4, 0.9, 1.2, 0.25, 1.4, 1.8);
            part(Kind.HULL, Material.WHITE_CONCRETE, s * 3.4, 0.8, end + 3, 5, 0.2, 1.8);
        }
        for (int i = 0; i < segments; i++) {
            double z = -end + (i + 0.5) * ROW;
            part(Kind.ROOF, Material.WHITE_CONCRETE, 0, 2.95, z, 2.5, 0.12, ROW).segment = i;
            for (int s = -1; s <= 1; s += 2) { Part p = part(Kind.ROOF, Material.WHITE_CONCRETE, s * 1.9, 2.66, z, 1.6, 0.12, ROW); p.segment = i; p.turn = -s * 0.45f; }
            part(Kind.LAMP, Material.SEA_LANTERN, 0, 2.86, z, 0.45, 0.05, 0.9).segment = i;
        }
        part(Kind.HULL, Material.WHITE_CONCRETE, 0, 1.3, -end, 5.2, 3, 0.2);
        part(Kind.HULL, Material.GRAY_CONCRETE, 0, 1, -end + 0.12, 1, 2, 0.06);
        part(Kind.HULL, Material.RED_CONCRETE, 0, 2.3, -end + 0.11, 5, 0.12, 0.04);
        for (int s = -1; s <= 1; s += 2) {                                                                  // a screen on each side of the door: the island on a blue sea
            part(Kind.HULL, Material.BLACK_CONCRETE, s * 1.55, 1.45, -end + 0.13, 1.5, 0.95, 0.05);
            part(Kind.HULL, Material.LIGHT_BLUE_CONCRETE, s * 1.55, 1.45, -end + 0.16, 1.36, 0.8, 0.04);
            part(Kind.HULL, Material.LIME_CONCRETE, s * 1.55 + 0.25, 1.5, -end + 0.19, 0.3, 0.45, 0.03);
            part(Kind.HULL, Material.RED_CONCRETE, s * 1.55 - 0.35, 1.3, -end + 0.19, 0.12, 0.12, 0.04);
        }
        sign = at.getWorld().spawn(at.clone().add(0, 2.4, -end + 0.2), org.bukkit.entity.TextDisplay.class, d -> {
            Boxes.common(d);
            d.addScoreboardTag(Figure.TAG);
            d.setBillboard(Display.Billboard.FIXED);
            d.setBackgroundColor(org.bukkit.Color.fromARGB(0, 0, 0, 0));
            d.setText("§c§lKMC AIR §8§l001");
        });
        part(Kind.HULL, Material.WHITE_CONCRETE, 0, 1.3, end, 5.2, 3, 0.2);
        part(Kind.HULL, Material.WHITE_CONCRETE, 0, 0.9, -end - 1, 4.4, 2.8, 2);                            // the nose
        part(Kind.HULL, Material.BLACK_CONCRETE, 0, 1.7, -end - 1.4, 3.6, 0.6, 1.8);
        part(Kind.HULL, Material.WHITE_CONCRETE, 0, 0.5, -end - 2.6, 3, 1.9, 1.6);
        part(Kind.HULL, Material.WHITE_CONCRETE, 0, 1.2, end + 2, 3.6, 2.4, 4);                             // the tail
        part(Kind.HULL, Material.RED_CONCRETE, 0, 4, end + 3, 0.3, 4, 2.4);
        pose(0, 0, 0, 0);
    }

    private double rowZ(int row) { return -length / 2 + 3.4 + row * ROW; }

    private void seat(int i) {
        double x = CrashPlan.seatX(i), z = rowZ(i / CrashPlan.ABREAST);
        part(Kind.SEAT, Material.BLUE_WOOL, x, 0.32, z, 0.75, 0.3, 0.7);
        part(Kind.SEAT, Material.BLUE_WOOL, x, 0.8, z + 0.42, 0.75, 0.95, 0.16);
        seats.add(at.getWorld().spawn(seatSpot(i), ItemDisplay.class, d -> { d.setPersistent(false); d.addScoreboardTag(Figure.TAG); }));
        Part s1 = parts.get(parts.size() - 2), s2 = parts.get(parts.size() - 1);
        place(s1, 0, 0, 0, 0);
        place(s2, 0, 0, 0, 0);
    }

    /** Where the seat is that somebody rides; he looks at the nose. */
    Location seatSpot(int i) {
        Location l = at.clone().add(CrashPlan.seatX(i), 0.62, rowZ(i / CrashPlan.ABREAST));
        l.setYaw(180);
        return l;
    }

    Entity seatOf(int i) { return seats.get(Math.floorMod(i, seats.size())); }

    /** In the aisle at the front, looking at the passengers. */
    Location front() { Location l = at.clone().add(0, 0.02, -length / 2 + 1.7); l.setYaw(0); return l; }

    Location middle() { return at.clone().add(0, 1.4, 0); }

    // ── What happens to it ────────────────────────────────────────────────────

    private void place(Part p, double dx, double dy, double dz, int ticks) { Boxes.put(p.d, p.x + dx, p.y + dy, p.z + dz, new Quaternionf().rotateZ(p.turn), p.w, p.h, p.l, ticks); }

    private void pose(double dx, double dy, double dz, int ticks) { for (Part p : parts) if (p.kind != Kind.SEAT && !p.gone) place(p, dx, dy, dz, ticks); }

    /** The clouds go by; call every tick. */
    void fly(int t) {
        for (int i = 0; i < CLOUDS; i++) {
            int phase = Math.floorMod(t + i * 37, CLOUD_TICKS + 2);
            double[] c = cloud[i];
            if (phase == 0) Boxes.put(clouds.get(i), c[0], c[1], -CLOUD_RUN / 2, new Quaternionf(), c[2], c[3], c[4], 0);
            else if (phase == 1) Boxes.put(clouds.get(i), c[0], c[1], CLOUD_RUN / 2, new Quaternionf(), c[2], c[3], c[4], CLOUD_TICKS);
        }
    }

    /** One jolt of the whole cabin, {@code size} blocks at most. */
    void shake(double size) { pose((rnd.nextDouble() - 0.5) * size, (rnd.nextDouble() - 0.5) * size, 0, 3); }

    void still() { pose(0, 0, 0, 4); }

    /** The lamps, and with them everything in the cabin. */
    void light(boolean on) {
        if (dark == !on) return;
        dark = !on;
        for (Part p : parts) {
            if (p.kind == Kind.LAMP) p.d.setBlock((on ? Material.SEA_LANTERN : Material.GRAY_CONCRETE).createBlockData());
            p.d.setBrightness(on ? new Display.Brightness(15, 15) : new Display.Brightness(3, 3));
        }
    }

    /** The roof goes, piece by piece from the front; call with a rising {@code segment}. */
    void tear(int segment) {
        for (Part p : parts) {
            if (p.segment != segment || p.kind != Kind.ROOF && p.kind != Kind.LAMP) continue;
            p.gone = true;
            Boxes.put(p.d, p.x * 4 + (rnd.nextDouble() - 0.5) * 8, p.y + 11 + rnd.nextDouble() * 6, p.z + 45, new Quaternionf().rotateXYZ(2.5f + rnd.nextFloat(), rnd.nextFloat() * 3, rnd.nextFloat() * 3), p.w, p.h, p.l, 26);
        }
        Location l = at.clone().add(0, 3, -length / 2 + (segment + 0.5) * ROW);
        l.getWorld().spawnParticle(Particle.CLOUD, l, 25, 1.5, 0.3, 0.5, 0.25);
        l.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, l, 20, 2, 0.2, 0.5, 0.5);
    }

    int segments() { return segments; }

    /** What is left of it dives away in front of whoever fell out. */
    void dive() {
        Quaternionf q = new Quaternionf().rotateX(-0.5f).rotateZ(0.35f);
        for (Part p : parts) {
            if (p.kind == Kind.ROOF || p.kind == Kind.LAMP) continue;
            var o = q.transform(new org.joml.Vector3f((float) p.x, (float) p.y, (float) p.z));
            Boxes.put(p.d, o.x, o.y - 30, o.z - 75, new Quaternionf(q).rotateZ(p.turn), p.w, p.h, p.l, 55);
        }
        clouds.forEach(BlockDisplay::remove);
        sign.remove();
    }

    int size() { return parts.size() + clouds.size() + seats.size(); }

    void remove() {
        for (Entity s : seats) { s.eject(); s.remove(); }
        parts.forEach(p -> p.d.remove());
        clouds.forEach(BlockDisplay::remove);
        sign.remove();
        seats.clear();
        parts.clear();
    }
}
