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

    /** What the camera does during the opening show, in one shot: seconds since the start of the countdown, forward, right, up, height it looks at. */
    private static final double[][] SHOW = {
            {0, 40, 0, 3, 12}, {10, 46, -8, 4, 20},                                    // the countdown: low, and slowly looking up
            {17, 58, -24, 12, 24}, {24, 62, -6, 16, 27},                               // zero: back, so the whole sky fits
            {36, 56, 16, 20, 27}, {48, 60, -4, 18, 27},                                // the drones: a slow arc around the pictures
            {56, 44, -26, 6, 22}, {64, 34, 0, 3, 18},                                  // the build-up: closer, down to the ground
            {68, 58, 6, 10, 24}, {78, 74, 14, 22, 26}, {88, 84, 0, 30, 26}};           // the finale: away and up

    /** The countdown and the opening show. {@code show} = where the fireworks stand, looking at the audience. */
    public static CameraRoute show(Location show) {
        CameraRoute route = new CameraRoute("official-start", "the opening show");
        for (int i = 0; i < SHOW.length; i++) {
            double[] p = SHOW[i];
            route.addWaypoint(look(clear(ahead(show, p[1], p[2]).add(0, p[3], 0)), show.clone().add(0, p[4], 0), i == 0 ? 1 : (int) ((p[0] - SHOW[i - 1][0]) * 20)));
        }
        return route;
    }

    /** The score towers behind the stage: starts low in the middle and rises with them while it moves back. */
    public static CameraRoute towers(Location stage, int ticks) {
        CameraRoute route = new CameraRoute("closing", "the score towers");
        int n = 4;
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            Location at = ahead(stage, 15 + 9 * t, 7 - 14 * t).add(0, 3 + 6 * t, 0);
            route.addWaypoint(look(clear(at), ahead(stage, -9, 0).add(0, 3 + 5 * t, 0), i == 0 ? 1 : ticks / n));
        }
        return route;
    }

    /** The race of the players for {@code race} ticks, and then a quiet, wide shot in which the three best get their names. */
    public static CameraRoute players(Location stage, int race, int rest) {
        CameraRoute route = towers(stage, race);
        route.addWaypoint(look(clear(ahead(stage, 25, 9).add(0, 7, 0)), ahead(stage, -9, 0).add(0, 10, 0), rest / 3));
        route.addWaypoint(look(clear(ahead(stage, 27, 0).add(0, 8, 0)), ahead(stage, -9, 0).add(0, 11, 0), rest / 3));
        route.addWaypoint(look(clear(ahead(stage, 24, -7).add(0, 9, 0)), ahead(stage, -9, 0).add(0, 12, 0), rest / 3));
        return route;
    }

    /** The champions: close by at their name, and then quickly back and up so their tower shoots into view. */
    public static CameraRoute champions(Location stage, int ticks) {
        CameraRoute route = new CameraRoute("champions", "their tower shoots up");
        double[][] at = {{8, 1, 2.6, 2.4}, {9, 0.5, 2.8, 3}, {27, -3, 8, 11}, {31, -9, 9, 12}, {34, -15, 10, 12}};     // forward, right, up, height it looks at
        int[] when = {1, 22, 44, (ticks - 66) / 2, (ticks - 66) / 2};
        for (int i = 0; i < at.length; i++) {
            double[] a = at[i];
            route.addWaypoint(look(clear(ahead(stage, a[0], a[1]).add(0, a[2], 0)), ahead(stage, i < 2 ? 0 : -6, 0).add(0, a[3], 0), when[i]));
        }
        return route;
    }

    /** One calm arc from the left to the right past the towers. */
    public static CameraRoute credits(Location stage, int ticks) {
        CameraRoute route = new CameraRoute("credits", "past the towers");
        int n = 6;
        Location middle = ahead(stage, -9, 0);
        for (int i = 0; i <= n; i++) {
            double a = Math.toRadians(-48 + 96.0 * i / n);
            route.addWaypoint(look(clear(ahead(middle, Math.cos(a) * 32, Math.sin(a) * 32).add(0, 10, 0)), middle.clone().add(0, 9, 0), i == 0 ? 1 : ticks / n));
        }
        return route;
    }

    /** Wide enough for the plane, and then up with the last fireworks. */
    public static CameraRoute farewell(Location stage, int ticks) {
        CameraRoute route = new CameraRoute("farewell", "the last look at the sky");
        int n = 5;
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            Location at = ahead(stage, 24 + 22 * t, 8 - 16 * t).add(0, 5 + 13 * t, 0);
            route.addWaypoint(look(clear(at), ahead(stage, -20, 0).add(0, 19 + 7 * t, 0), i == 0 ? 1 : ticks / n));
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
