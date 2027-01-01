package nl.kmc.formula.managers;

import nl.kmc.kmccore.fx.Boxes;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.BlockDisplay;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** A flag on a stick that waves: a few strips that follow each other. */
final class Cloth {

    private final List<BlockDisplay> cells = new ArrayList<>();
    private final BlockDisplay stick;
    private final int wide, high;
    private final double size;
    private final float yaw;

    /** @param at the foot of the stick; its yaw is the side you see the flag from */
    Cloth(Location at, Material[] look, int wide, int high, double size) {
        this.wide = wide; this.high = high; this.size = size;
        yaw = (float) Math.toRadians(-at.getYaw());
        stick = Boxes.block(at, Material.STRIPPED_BIRCH_LOG);
        for (int i = 0; i < wide * high; i++) cells.add(Boxes.block(at, look[i % look.length]));
        paint(look);
        wave(0, 0, 0, 0);
    }

    /** One material, or a chequered pattern when there are two. */
    void paint(Material[] look) {
        for (int x = 0; x < wide; x++) for (int y = 0; y < high; y++) cells.get(x * high + y).setBlock(look[(x + y) % look.length].createBlockData());
    }

    /** @param lean how far the stick hangs over (a flag that somebody swings), @param wind how wild it waves */
    void wave(double time, double lean, double wind, int ticks) {
        Quaternionf hold = new Quaternionf().rotateY(yaw).rotateZ((float) lean);
        double pole = high * size + (lean == 0 && wind < 2 ? 1.2 : 0.7);
        Vector3f p = hold.transform(new Vector3f(0, (float) (pole / 2), 0));
        Boxes.put(stick, p.x, p.y, p.z, hold, 0.08, pole, 0.08, ticks);
        double x = 0, z = 0;
        for (int i = 0; i < wide; i++) {
            double turn = Math.sin(time * 0.22 - i * 0.9) * (0.18 + 0.2 * wind) * Math.min(1, 0.4 + i * 0.4);
            double dx = Math.cos(turn) * size, dz = Math.sin(turn) * size;
            for (int y = 0; y < high; y++) {
                Vector3f c = hold.transform(new Vector3f((float) (x + dx / 2), (float) (pole - size * (y + 0.5)), (float) (z + dz / 2)));
                Boxes.put(cells.get(i * high + y), c.x, c.y, c.z, new Quaternionf(hold).rotateY((float) -turn), size * 1.03, size * 1.01, 0.05, ticks);
            }
            x += dx; z += dz;
        }
    }

    void remove() { stick.remove(); cells.forEach(BlockDisplay::remove); }
}
