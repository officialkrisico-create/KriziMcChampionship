package nl.kmc.kmccore.presentation;

import nl.kmc.kmccore.presentation.camera.CameraRoute;
import nl.kmc.kmccore.presentation.camera.CameraWaypoint;
import org.bukkit.Location;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CeremonyCamerasTest {

    private static final Location STAGE = new Location(null, 100, 64, -40, 90, 0);

    /** The place of a waypoint without asking the server for its world. */
    private static Location at(CameraWaypoint w) { return new Location(null, w.getX(), w.getY(), w.getZ(), w.getYaw(), w.getPitch()); }

    private static void looksAt(Location camera, Location target, double degrees) {
        Vector to = target.toVector().subtract(camera.toVector());
        assertTrue(Math.toDegrees(to.angle(camera.getDirection())) < degrees, camera + " does not look at " + target);
    }

    @Test
    void aheadFollowsTheDirection() {
        Location a = CeremonyCameras.ahead(STAGE, 10, 0);                 // yaw 90 looks west
        assertEquals(90, a.getX(), 1e-6);
        assertEquals(-40, a.getZ(), 1e-6);
        assertEquals(-50, CeremonyCameras.ahead(STAGE, 0, 10).getZ(), 1e-6, "right of west is north");
    }

    @Test
    void theOpeningEndsInFrontOfTheStage() {
        CameraRoute r = CeremonyCameras.opening(STAGE, 200);
        var points = r.getWaypoints();
        Location last = at(points.get(points.size() - 1));
        assertEquals(84, last.getX(), 0.01);
        assertEquals(-40, last.getZ(), 0.01);
        assertTrue(at(points.get(0)).getY() > last.getY() + 20);
        for (var w : points) looksAt(at(w), STAGE.clone().add(0, 3, 0), 1);
    }

    @Test
    void theSkyShotStaysOnTheAudienceSideAndLooksUp() {
        for (var w : CeremonyCameras.show(STAGE).getWaypoints()) {
            assertTrue(at(w).getX() < STAGE.getX() - 33);
            assertTrue(at(w).getPitch() < 5, "the sky stays in view: " + at(w));
        }
    }

    @Test
    void theArenaFlightIsARoundThatComesCloser() {
        Location c = new Location(null, 0, 70, 0);
        var points = CeremonyCameras.arena("arena-x", "d", c, 30, 14, "A", "B").getWaypoints();
        assertEquals(CeremonyCameras.ARENA_POINTS + 1, points.size());
        double before = 1e9;
        for (var w : points) {
            double d = at(w).toVector().distance(c.toVector());
            assertTrue(d <= before + 1e-6);
            before = d;
            looksAt(at(w), c, 1);
        }
    }
}
