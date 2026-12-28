package nl.kmc.hitw.wall;

import org.bukkit.entity.BlockDisplay;

import java.util.List;
import java.util.function.Function;

/**
 * The motion of a plate wall: its gap is a narrow slit until somebody steps on the glowing plate on the platform, then it opens into a
 * wide gate for good. The plate sits at {@code (u, s)} in the frame of the wall when it appears; the manager turns that into a world
 * spot, draws it and calls {@link #press()} when a player stands on it.
 */
public final class PlateMotion implements WallMotion {

    private final Function<Boolean, List<Rect>> rects;
    /** Where the plate lies, in the frame of the wall at the moment it appeared. */
    public final double u, s, radius;
    private volatile boolean pressed;
    private double worldX, worldZ;
    private BlockDisplay display;

    public PlateMotion(Function<Boolean, List<Rect>> rects, double u, double s, double radius) {
        this.rects = rects;
        this.u = u;
        this.s = s;
        this.radius = radius;
    }

    @Override public List<Rect> solids(double distance) { return rects.apply(pressed); }

    /** Somebody steps on the plate in time. */
    @Override public List<Rect> solidsForSolver(double distance) { return rects.apply(true); }

    public boolean pressed() { return pressed; }

    public void press() { pressed = true; }

    public void place(double x, double z, BlockDisplay display) { this.worldX = x; this.worldZ = z; this.display = display; }

    public double worldX() { return worldX; }

    public double worldZ() { return worldZ; }

    public BlockDisplay display() { return display; }

    /** True when a player at (x, z) stands on the plate. */
    public boolean covers(double x, double z) {
        double dx = x - worldX, dz = z - worldZ;
        return dx * dx + dz * dz <= radius * radius;
    }
}
