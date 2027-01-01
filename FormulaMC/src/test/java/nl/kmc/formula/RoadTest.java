package nl.kmc.formula;

import nl.kmc.formula.boat.Gears;
import nl.kmc.formula.boat.Overtakes;
import nl.kmc.formula.managers.Roads;
import nl.kmc.formula.models.Route;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** The roads of the circuits, how far somebody is, the gearbox, and who passes whom. */
class RoadTest {

    private static Route circle() {
        List<double[]> p = new ArrayList<>();
        for (int i = 0; i < 200; i++) p.add(new double[]{Math.cos(i * Math.PI / 100) * 64, 5, Math.sin(i * Math.PI / 100) * 64});
        return new Route(p);
    }

    @Test void aLapIsAsLongAsTheRoadAndEverySpotIsFoundBack() {
        Route r = circle();
        assertEquals(2 * Math.PI * 64, r.length(), 0.3);
        for (double s = 0; s < r.length(); s += 3.7) {
            Route.Spot q = r.spot(s);
            assertEquals(s, r.driven(r.find(q.x(), q.z()), q.x(), q.z()), 0.2);
            assertEquals(1, Math.hypot(q.dx(), q.dz()), 1e-9);
        }
        assertEquals(r.spot(10).x(), r.spot(10 + 3 * r.length()).x(), 1e-6);
        assertEquals(r.spot(r.length() - 10).x(), r.spot(-10).x(), 1e-6);
        assertTrue(r.beside(0, 60, 0) > 3.9, "the middle of a circle that turns right is on the right");
    }

    @Test void followingNeverJumpsToTheRoadBesideIt() {
        for (double[][] line : new double[][][]{Roads.zandvoort(), Roads.mall()}) {
            Route r = new Route(Arrays.stream(line).map(p -> new double[]{p[0], 0, p[1]}).toList());
            int at = 0;
            double was = 0;
            for (double s = 0; s < r.length() * 0.99; s += 3) {
                Route.Spot q = r.spot(s);
                at = r.follow(at, q.x() - q.dz() * 5, q.z() + q.dx() * 5);
                double now = r.driven(at, q.x() - q.dz() * 5, q.z() + q.dx() * 5);
                assertTrue(Math.abs(now - was) < 12 || s < 9, "jump at " + s + ": " + was + " > " + now);
                was = now;
            }
        }
    }

    @Test void theRoadsAreWideEnoughApartAndNoBendIsTooSharp() {
        for (double[][] line : new double[][][]{Roads.zandvoort(), Roads.mall()}) {
            int n = line.length;
            double[] at = new double[n + 1];
            for (int i = 0; i < n; i++) at[i + 1] = at[i] + Math.hypot(line[(i + 1) % n][0] - line[i][0], line[(i + 1) % n][1] - line[i][1]);
            double length = at[n];
            assertTrue(length > 400, "length " + length);
            for (int i = 0; i < n; i++) for (int k = i + 1; k < n; k++) {
                double along = Math.min(at[k] - at[i], length - at[k] + at[i]);
                if (along < 34) continue;
                double d = Math.hypot(line[i][0] - line[k][0], line[i][1] - line[k][1]);
                assertTrue(d > 15.2, String.format("%.0f,%.0f and %.0f,%.0f are %.1f apart", line[i][0], line[i][1], line[k][0], line[k][1], d));
            }
            for (int i = 0; i < n; i++) {                                      // the circle through three points: a boat needs room to turn
                double[] a = line[(i + n - 5) % n], b = line[i], c = line[(i + 5) % n];
                double ab = Math.hypot(a[0] - b[0], a[1] - b[1]), bc = Math.hypot(c[0] - b[0], c[1] - b[1]), ac = Math.hypot(a[0] - c[0], a[1] - c[1]);
                double area = Math.abs((b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]));
                if (area < 1e-6) continue;
                double radius = ab * bc * ac / (2 * area);
                assertTrue(radius > 7.5, String.format("bend at %.0f,%.0f has radius %.1f", b[0], b[1], radius));
            }
        }
    }

    @Test void theRaceStartsOnAStraightAtTheFirstPoint() {
        for (double[][] line : new double[][][]{Roads.zandvoort(), Roads.mall()}) {
            assertTrue(Math.abs(line[0][0]) < 1);
            for (int i = 1; i < 30; i++) assertTrue(Math.abs(line[line.length - i][1] - line[0][1]) < 1.2, "the grid stands on a straight part");
        }
    }

    @Test void atTheLineALapCountsOnce() {
        assertEquals(-20, Overtakes.total(0, 0, 5, 380, 400), 1e-9);      // on the grid, behind the line
        assertEquals(10, Overtakes.total(0, 0, 5, 10, 400), 1e-9);
        assertEquals(390, Overtakes.total(0, 5, 5, 390, 400), 1e-9);
        assertEquals(403, Overtakes.total(0, 5, 5, 3, 400), 1e-9);          // over the line, the lap is counted a moment later
        assertEquals(403, Overtakes.total(1, 0, 5, 3, 400), 1e-9);
        assertEquals(398, Overtakes.total(1, 0, 5, 398, 400), 1e-9);        // counted, but measured just before it
    }

    @Test void somebodyIsPassedOnceAndNotByAWobbleOrAReset() {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        Overtakes o = new Overtakes();
        assertTrue(o.update(Map.of(a, 10.0, b, 5.0)).isEmpty());
        assertTrue(o.update(Map.of(a, 20.0, b, 21.0)).isEmpty(), "side by side");
        assertTrue(o.update(Map.of(a, 31.0, b, 30.0)).isEmpty());
        var p = o.update(Map.of(a, 40.0, b, 44.0));
        assertEquals(List.of(new Overtakes.Pass(b, a, 1)), p);
        assertTrue(o.update(Map.of(a, 50.0, b, 55.0)).isEmpty(), "only once");
        assertTrue(o.update(Map.of(a, 200.0, b, 60.0)).isEmpty(), "that was a reset, not a pass");
        assertEquals(1, o.update(Map.of(a, 200.0, b, 204.0)).size());
        assertTrue(o.update(Map.of(b, 300.0)).isEmpty());
    }

    @Test void theGearsGoUpAndDownAndThePitchFallsAtAShift() {
        int g = 1;
        float pitch = 0;
        int shifts = 0;
        for (double s = 0; s < 3.6; s += 0.01) {
            int n = Gears.gear(s, g);
            assertTrue(n == g || n == g + 1);
            float q = Gears.pitch(s, n);
            if (n > g) { shifts++; assertTrue(q < pitch, "lower after a shift"); }
            g = n; pitch = q;
            assertTrue(q >= 0.5f && q <= 2f);
        }
        assertEquals(7, shifts);
        assertEquals(3, Gears.gear(0.79, 4) == 4 ? 3 : 0, "it does not shift back at once");
        assertEquals(1, Gears.gear(0, 8));
        assertEquals(0, Gears.slip(0, 0, 1), 1e-6);
        assertEquals(90, Gears.slip(0, 1, 0), 1e-6);
    }
}
