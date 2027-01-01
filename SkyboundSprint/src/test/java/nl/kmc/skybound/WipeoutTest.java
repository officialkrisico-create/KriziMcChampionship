package nl.kmc.skybound;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The moving parts of the obstacle course: can it be done, and does it hit whom it should hit? */
class WipeoutTest {

    private static Obstacle ball(double x) {
        Obstacle o = new Obstacle("ball", Obstacle.Type.BALL);
        o.x = x; o.y = -1.8; o.z = 0; o.radius = 2;                   // feet on a platform are at 0
        o.strength = SkyboundSprintPlugin.BOUNCE_ON; o.up = SkyboundSprintPlugin.BOUNCE_UP;
        return o;
    }

    /**
     * Somebody who runs, jumps off the edge and steers towards the next ball, with the movement of the game (gravity 0.08, air 0.98 and 0.91,
     * steering 0.026). Looks at the balls every other tick, like the server. Returns where he touches the far platform, or NaN when he falls.
     */
    private static double cross(double edge, double[] balls, double platform, double jumpAt) {
        double way = Math.signum(platform - edge), x = edge + way * jumpAt, y = 0, vx = way * 0.45, vy = 0.42, px = x, py = y;
        int next = 0;
        long safe = 0;
        for (int t = 1; t < 400; t++) {
            double aim = next < balls.length ? balls[next] : platform + way * 1.5;
            boolean near = (aim - x) * way < Math.abs(vx) * 4;        // lets go of the key just before he is there
            vx = vx * 0.91 + (near ? -0.02 : 0.026) * way;
            x += vx; y += vy;
            vy = (vy - 0.08) * 0.98;
            if (y <= 0 && (x - platform) * way > -0.3) return x;
            if (y < -5) return Double.NaN;
            if (t % 2 != 0) continue;
            if (t > safe) for (int i = 0; i < balls.length; i++) {
                Obstacle.Push p = ball(balls[i]).hit(0, 2, new double[]{px, py, 0}, new double[]{x, y, 0});
                if (p == null) continue;
                vx = p.x(); vy = p.y();
                safe = t + 12;
                if (p.y() > 0.5) next = i + 1;
                break;
            }
            px = x; py = y;
        }
        return Double.NaN;
    }

    @Test
    void theBallsCanBeCrossedInOneGo() {
        for (double early = -0.4; early <= 0.21; early += 0.2) {
            assertFalse(Double.isNaN(cross(-57, WipeoutPark.BALLS_OUT, WipeoutPark.CHECKPOINTS[0][0], early)), "out, jump at " + early);
        }
    }

    @Test
    void theTopOfABallThrowsYouOnAndItsSideThrowsYouBack() {
        Obstacle o = ball(0);
        Obstacle.Push top = o.hit(0, 2, new double[]{-0.5, 0.6, 0}, new double[]{0, 0.1, 0});
        assertTrue(top.y() > 0.5 && top.x() > 0.2);
        Obstacle.Push side = o.hit(0, 2, new double[]{-3, -2, 0}, new double[]{-2, -2, 0});
        assertTrue(side.x() < 0 && side.y() < 0.3);
        assertNull(o.hit(0, 2, new double[]{-3, 0, 0}, new double[]{-2.6, 0, 0}));
    }

    @Test
    void aFistWaitsInTheWallAndReachesTheWholeLedge() {
        Obstacle o = new Obstacle("fist", Obstacle.Type.PUNCH);
        o.z = 1.1; o.z2 = 4; o.y = o.y2 = 0.1; o.width = o.height = o.depth = 1.6; o.period = 64;
        assertTrue(o.problems().isEmpty(), o.problems().toString());
        for (double z : new double[]{2.3, 3.5, 4.7}) {
            double[] p = {0, 0, z};
            Obstacle.Push out = null;
            for (int t = 0; t < 10 && out == null; t += 2) out = o.hit(t, t + 2, p, p);
            assertNotNull(out, "ledge at " + z);
            assertTrue(out.z() > 0, "off the ledge");
            assertNull(o.hit(40, 64, p, p), "waiting at " + z);
        }
    }

    @Test
    void theHammerSwingsAcrossTheBeamAndLeavesTimeToPass() {
        Obstacle o = new Obstacle("hammer", Obstacle.Type.HAMMER);
        o.y = 10; o.length = 8.6; o.radius = 1.4; o.swing = 52; o.yaw = 90; o.period = 76; o.strength = 1.1;
        assertTrue(o.problems().isEmpty(), o.problems().toString());
        double[] p = {0, 0, 0};
        int hit = 0;
        for (int t = 0; t < 76; t += 2) if (o.hit(t, t + 2, p, p) != null) hit += 2;
        assertTrue(hit >= 6 && hit <= 38, "in the way for " + hit + " of 76 ticks");
        assertTrue(o.hit(0, 1, p, p).x() > 0);
        assertTrue(o.hit(38, 39, p, p).x() < 0);
        assertNull(o.hit(0, 76, new double[]{0, 0, 2}, new double[]{0, 0, 2}), "between two hammers it is safe");
    }

    @Test
    void theSlideGoesDownOneStepAtATime() {
        assertEquals(WipeoutPark.UP - 1, WipeoutPark.slide(WipeoutPark.SLIDE_FROM));
        assertEquals(0, WipeoutPark.slide(WipeoutPark.SLIDE_TO));
        for (int x = WipeoutPark.SLIDE_FROM; x > WipeoutPark.SLIDE_TO; x--) assertTrue(WipeoutPark.slide(x) - WipeoutPark.slide(x - 1) <= 1);
    }
}
