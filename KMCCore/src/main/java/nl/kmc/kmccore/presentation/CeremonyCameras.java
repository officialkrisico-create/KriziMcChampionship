package nl.kmc.kmccore.presentation;

import nl.kmc.kmccore.presentation.camera.CameraRoute;
import nl.kmc.kmccore.presentation.camera.CameraWaypoint;
import nl.kmc.kmccore.presentation.camera.InterpolationType;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.util.Vector;

/**
 * Flights that are worked out instead of recorded: they need nothing but the place of the stage or the arena. A route
 * the admin recorded under the same name always goes first.
 */
public final class CeremonyCameras {

    private CeremonyCameras() { }

    /** A point {@code forward} blocks in the direction {@code from} looks and {@code right} blocks to its right; same height and direction. */
    public static Location ahead(Location from, double forward, double right) {
        double r = Math.toRadians(from.getYaw());
        return from.clone().add(-Math.sin(r) * forward - Math.cos(r) * right, 0, Math.cos(r) * forward - Math.sin(r) * right);
    }

    /** From high above the audience in a wide curve down to the stage. {@code stage} looks at the audience. */
    public static CameraRoute opening(Location stage, int ticks) {
        CameraRoute route = new CameraRoute("opening", "swoop to the stage");
        int n = 6;
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n, angle = Math.toRadians(-110 * (1 - t));          // comes in from the side and ends in front
            double radius = 52 - 36 * t, height = 34 - 29 * Math.sqrt(t);
            Location at = ahead(stage, Math.cos(angle) * radius, Math.sin(angle) * radius).add(0, height, 0);
            route.addWaypoint(look(clear(at), stage.clone().add(0, 3, 0), i == 0 ? 1 : ticks / n));
        }
        return route;
    }

    /** Looks up at the fireworks from behind the audience while it slowly rises and moves back, so the last salvos fit in view. */
    public static CameraRoute sky(Location show, int ticks) {
        CameraRoute route = new CameraRoute("official-start", "watching the sky");
        int n = 4;
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            Location at = ahead(show, 46 + 20 * t, -14 + 28 * t).add(0, 4 + 14 * t, 0);
            route.addWaypoint(look(clear(at), show.clone().add(0, 14 + 14 * t, 0), i == 0 ? 1 : ticks / n));
        }
        return route;
    }

    /** One slow turn around an arena that starts wide and high and comes closer. */
    public static CameraRoute arena(String id, String description, Location center, double radius, double height, String title, String subtitle) {
        CameraRoute route = new CameraRoute(id, description);
        double r = Math.max(6, radius), h = height > 0 ? height : Math.max(6, r * 0.6);
        for (int i = 0; i <= ARENA_POINTS; i++) {
            double t = i / (double) ARENA_POINTS, a = 2 * Math.PI * t, wide = 1 + 0.45 * Math.pow(1 - t, 1.5);
            Location at = center.clone().add(Math.cos(a) * r * wide, h * (2 * wide - 1), Math.sin(a) * r * wide);
            CameraWaypoint w = look(at, center, 18);                             // also turns "at" towards the middle
            route.addWaypoint(i > 0 ? w : new CameraWaypoint(at, 18, InterpolationType.SMOOTH, title, subtitle, ""));
        }
        return route;
    }

    static final int ARENA_POINTS = 12;

    private static CameraWaypoint look(Location from, Location at, int ticks) {
        Vector d = at.toVector().subtract(from.toVector());
        if (d.lengthSquared() > 1e-4) from.setDirection(d);
        return new CameraWaypoint(from, ticks, InterpolationType.SMOOTH, "", "", "");
    }

    /** A camera inside a hill or a roof sees nothing: go up until there is air. */
    private static Location clear(Location l) {
        World w = l.getWorld();
        for (int i = 0; w != null && i < 24 && l.getY() < w.getMaxHeight() - 1 && w.isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)
                && !l.getBlock().isPassable(); i++) l.add(0, 1, 0);
        return l;
    }
}
