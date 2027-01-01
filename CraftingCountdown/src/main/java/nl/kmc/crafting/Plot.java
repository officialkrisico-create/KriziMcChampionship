package nl.kmc.crafting;

import org.bukkit.Location;
import org.bukkit.block.Block;

/**
 * The ground of one team: its delivery block is the middle, z runs backwards into the workshop, x to the side where the customers stand and
 * y up from the floor.
 */
final class Plot {

    final Location middle;
    /** Quarter turns: 0 looks along +z of the world, 1 along +x, 2 along -z, 3 along -x. */
    final int quarter;
    private final int sin, cos;

    /** {@code front}: the point the workshop has its front to, the middle of the arena. */
    Plot(Location station, Location front) {
        middle = new Location(station.getWorld(), station.getBlockX() + 0.5, station.getBlockY(), station.getBlockZ() + 0.5);
        double dx = front == null ? 0 : middle.getX() - front.getX(), dz = front == null ? 1 : middle.getZ() - front.getZ();
        quarter = quarter(dx, dz);
        sin = new int[]{0, 1, 0, -1}[quarter];
        cos = new int[]{1, 0, -1, 0}[quarter];
    }

    static int quarter(double dx, double dz) { return Math.abs(dx) > Math.abs(dz) ? dx > 0 ? 1 : 3 : dz >= 0 ? 0 : 2; }

    float turn() { return (float) (quarter * Math.PI / 2); }
    double wx(double x, double z) { return cos * x + sin * z; }
    double wz(double x, double z) { return -sin * x + cos * z; }

    Location at(double x, double y, double z) { return middle.clone().add(wx(x, z), y, wz(x, z)); }
    Block block(int x, int y, int z) { return middle.getWorld().getBlockAt(middle.getBlockX() + (int) wx(x, z), middle.getBlockY() + y, middle.getBlockZ() + (int) wz(x, z)); }

    /** Does this place lie in the ground of the workshop, or less than {@code margin} from it? */
    boolean holds(Location l, double margin) {
        double dx = l.getBlockX() + 0.5 - middle.getX(), dz = l.getBlockZ() + 0.5 - middle.getZ(), x = cos * dx - sin * dz, z = sin * dx + cos * dz;
        return l.getWorld() == middle.getWorld() && Math.abs(l.getY() - middle.getY()) < 12 && Math.abs(x) <= Blueprint.HALF + margin && z >= Blueprint.FRONT - 0.5 && z <= Blueprint.BACK + margin;
    }

    /** The yaw of somebody who looks in this direction of the plot. */
    float yaw(double x, double z) { return (float) Math.toDegrees(Math.atan2(-wx(x, z), wz(x, z))); }
}
