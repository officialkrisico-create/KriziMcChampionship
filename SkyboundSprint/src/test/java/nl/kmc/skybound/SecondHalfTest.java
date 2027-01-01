package nl.kmc.skybound;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** The second half of the course: everything on it can be done, and carries people the right way. */
class SecondHalfTest {

    private static Obstacle line(Obstacle.Type t, double x, double z, double x2, double z2) {
        Obstacle o = new Obstacle("o", t);
        o.x = x; o.z = z; o.x2 = x2; o.z2 = z2;
        return o;
    }

    private static Obstacle ring(double x, double phase) {
        Obstacle o = new Obstacle("ring", Obstacle.Type.RING);
        o.x = x; o.y = WipeoutPark.RING_TOP; o.length = SkyboundSprintPlugin.RING_ROPE; o.swing = SkyboundSprintPlugin.RING_SWING; o.yaw = 270; o.radius = 0.55;
        o.period = SkyboundSprintPlugin.RING_PERIOD * 20; o.phase = phase; o.strength = SkyboundSprintPlugin.RING_ON; o.up = SkyboundSprintPlugin.RING_UP;
        return o;
    }

    /** From a place with this speed, steering on; the tick on which he grabs the ring, 1000000 when he lands on the floor behind {@code floor}, or -1. */
    private static int fly(double x, double y, double vx, double vy, int t, Obstacle next, double floor) {
        for (int i = 0; i < 60; i++) {
            x += vx; y += vy;
            vx = vx * 0.91 - 0.026; vy = (vy - 0.08) * 0.98;
            if (next != null && (t + i) % 2 == 0 && next.grabs(t + i, x, y, 0)) return t + i;
            if (next == null && x < floor && y <= 1 && y > 0) return 1_000_000;
            if (y < -4) return -1;
        }
        return -1;
    }

    @Test
    void theRingsCanBeCrossedWheneverYouArrive() {
        int period = (int) (SkyboundSprintPlugin.RING_PERIOD * 20);
        for (int shift = 0; shift < 3; shift++) for (int start = 0; start < period; start += 6) {
            Obstacle[] r = new Obstacle[3];
            for (int i = 0; i < 3; i++) r[i] = ring(WipeoutPark.RINGS[i], ((i * 3 + shift + 1) % 3) * 0.33);
            int t = -1;                                                       // jumps off the edge within a turn or so
            for (int wait = 0; wait <= period && t < 0; wait += 4) t = fly(-46.8, 1, -0.28, 0.42, start + wait, r[0], 0);
            assertTrue(t >= 0, "never at the first ring, from " + start);
            for (int i = 0; i < 3; i++) {
                int good = 0, first = -1;
                for (int wait = 8; wait < period + 8; wait += 2) {
                    double[] c = r[i].ball(t + wait);
                    Obstacle.Push p = r[i].letGo(t + wait);
                    int to = fly(c[0], c[1] - Obstacle.HANG, p.x(), p.y(), t + wait, i < 2 ? r[i + 1] : null, WipeoutPark.CHECKPOINTS[7][1] + 1.3);
                    if (to >= 0) { good++; if (first < 0) first = to; }
                }
                assertTrue(good >= 5, "only " + good + " good moments to let go of ring " + i + " at " + t);
                t = first;
            }
        }
    }

    @Test
    void aRingIsNotInReachFromTheFloor() {
        Obstacle o = ring(WipeoutPark.RINGS[0], 0);
        for (int t = 0; t < o.period; t++) assertFalse(o.grabs(t, WipeoutPark.CHECKPOINTS[6][0] + 3.5, 1, 0));
    }

    private static Obstacle jump(int i) {
        Obstacle o = line(Obstacle.Type.TRAMPOLINE, WipeoutPark.JUMPS_X[i], WipeoutPark.JUMPS_Z[0], WipeoutPark.JUMPS_X[i], WipeoutPark.JUMPS_Z[1]);
        o.y = WipeoutPark.JUMPS_H[i]; o.width = 2.8; o.arms = 4; o.yaw = 270; o.strength = SkyboundSprintPlugin.JUMP_ON; o.up = SkyboundSprintPlugin.JUMP_UP; o.onTicks = 240;
        return o;
    }

    @Test
    void theTrampolinesThrowYouUpToTheTop() {
        Obstacle[] rows = {jump(0), jump(1)};
        double x = WipeoutPark.CHECKPOINTS[14][0], y = 9, vx = -0.28, vy = 0.42, z = 143.5, top = WipeoutPark.CHECKPOINTS[15][4] + 1;
        int next = 0;
        for (Obstacle o : rows) assertTrue(o.problems().isEmpty(), o.problems().toString());
        for (int t = 0; t < 200; t++) {
            double px = x, py = y, aim = next < 2 ? WipeoutPark.JUMPS_X[next] : WipeoutPark.CHECKPOINTS[15][1] - 1;
            x += vx; y += vy;
            vx = vx * 0.91 + Math.max(-0.026, Math.min(0.026, (aim - x) * 0.02 - vx * 0.1)); vy = (vy - 0.08) * 0.98;
            if (next == 2 && y <= top && py >= top && x < WipeoutPark.CHECKPOINTS[15][1] + 1) return;
            if (next < 2) {
                double lane = rows[next].mat((rows[next].slack(t) + 1) % 4)[1];
                Obstacle.Push p = rows[next].hit(t, t + 1, new double[]{px, py, lane}, new double[]{x, y, lane});
                if (p != null) { vx = p.x(); vy = p.y(); next++; }
            }
            assertTrue(y > -4, "fell at row " + next + ", x " + x);
        }
        fail("never at the top: row " + next + " x " + x + " y " + y);
    }

    @Test
    void oneTrampolineIsSlackAndItChanges() {
        Obstacle o = jump(0);
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int k = 0; k < 8; k++) {
            int bad = o.slack(k * 240 + 5);
            seen.add(bad);
            for (int i = 0; i < 4; i++) {
                double[] m = o.mat(i);
                boolean up = o.hit(k * 240 + 5, k * 240 + 7, new double[]{m[0], o.y + 0.5, m[1]}, new double[]{m[0], o.y - 0.3, m[1]}) != null;
                assertEquals(i != bad, up);
            }
        }
        assertTrue(seen.size() >= 3, seen.toString());
    }

    @Test
    void theStonesCanBeClimbedFromEveryMoment() {
        Obstacle[] s = new Obstacle[WipeoutPark.STONES];
        for (int lane = 0; lane < 2; lane++) {
            for (int i = 0; i < s.length; i++) {
                s[i] = new Obstacle("s", Obstacle.Type.STONE);
                s[i].onTicks = (int) (SkyboundSprintPlugin.STONE_ON * 20); s[i].offTicks = (int) (SkyboundSprintPlugin.STONE_OFF * 20); s[i].warnTicks = 16;
                s[i].phase = (i * 0.37 + lane * 0.2) % 1;
                assertTrue(s[i].problems().isEmpty());
            }
            int cycle = s[0].onTicks + s[0].offTicks;
            for (int start = 0; start < cycle; start++) {
                java.util.Set<Integer> at = new java.util.TreeSet<>();
                for (int w = 0; w < cycle; w++) at.add(start + w);                     // he waits below as long as he likes
                for (Obstacle o : s) {
                    java.util.Set<Integer> then = new java.util.TreeSet<>();
                    for (int t : at) {                                               // a jump takes 12 ticks, and he looks around for 6
                        for (int land = t + 12; land < t + 12 + 2; land++) for (int stay = land + 6; stay < land + cycle; stay++) { if (o.state(stay) == 0 || o.state(land) == 0) break; then.add(stay); }
                    }
                    at = then;
                    assertFalse(at.isEmpty(), "stuck, lane " + lane + " start " + start);
                }
            }
        }
    }

    @Test
    void aLogCarriesYouOffButSlowerThanYouWalk() {
        Obstacle o = line(Obstacle.Type.LOG, 0, 0.5, 16, 0.5);
        o.y = 1; o.radius = 1.5; o.period = 130;
        assertTrue(o.problems().isEmpty(), o.problems().toString());
        assertTrue(o.carry(0, 5, 1, 0.5)[1] > 0.05 && o.carry(0, 5, 1, 0.5)[1] < 0.15);
        o.flow = -1;
        assertTrue(o.carry(0, 5, 1, 0.5)[1] < -0.05);
        assertNull(o.carry(0, 5, 2, 0.5));
        assertNull(o.carry(0, 5, 1, 2));
        assertNull(o.carry(0, 17, 1, 0.5));
    }

    @Test
    void theBeltRunsAgainstYouAndItsConesKnockYouBack() {
        Obstacle o = line(Obstacle.Type.BELT, 0, 0, 24, 13);
        o.y = o.y2 = 1; o.yaw = 270; o.strength = 0.11; o.arms = 9;
        assertTrue(o.problems().isEmpty(), o.problems().toString());
        assertEquals(-0.11, o.carry(0, 5, 1, 5)[0], 1e-9);
        assertEquals(0, o.carry(0, 5, 1, 5)[1], 1e-9);
        for (int i = 0; i < 9; i++) for (int t = 0; t < 220; t++) {
            double[] c = o.cone(i, t);
            assertTrue(c[0] >= 0 && c[0] <= 24 && c[1] >= 0.5 && c[1] <= 12.5, "cone off the belt");
            if (c[2] >= 1) assertTrue(o.hit(t, t + 0.1, new double[]{c[0], 1, c[1]}, new double[]{c[0], 1, c[1]}).x() < 0);
        }
        int hit = 0, all = 0;                                                // there is always a way through
        for (double z = 0.5; z < 13; z += 0.5) for (double x = 1; x < 23; x += 0.5) { all++; if (o.hit(50, 50.1, new double[]{x, 1, z}, new double[]{x, 1, z}) != null) hit++; }
        assertTrue(hit > 0 && hit < all / 8);
    }

    @Test
    void theSeesawTipsToTheSideWithPeopleAndYouCanGetItBack() {
        Obstacle o = line(Obstacle.Type.SEESAW, 53.5, 85, 53.5, 105);
        o.y = 1; o.width = 7; o.strength = 0.1; o.swing = 9;
        assertTrue(o.problems().isEmpty(), o.problems().toString());
        for (int i = 0; i < 200; i++) o.tip(2);
        assertEquals(1, o.tilt, 1e-9);
        assertTrue(o.carry(0, 55, 1, 90)[0] > 0.05);
        int n = 0;
        while (o.tilt > 0 && n < 400) { o.tip(-3); n++; }
        assertTrue(n > 10 && n < 120, "back in " + n + " steps");
        double x = 53.5;                                                     // one runner in the middle who walks to the high side stays on it
        o.tilt = 0.6; o.tipping = 0;
        for (int i = 0; i < 200; i++) { double want = 53.5 - o.tilt * 2, step = Math.max(-0.2, Math.min(0.2, (want - x) / 2)); x += 2 * (o.carry(0, x, 1, 95)[0] + step); o.tip(x - 53.5); assertTrue(Math.abs(x - 53.5) < 3.8, "off at step " + i); }
    }

    @Test
    void someDoorsAreRealAndSomeAreNot() {
        Obstacle o = line(Obstacle.Type.DOOR, -76, 51, -65, 51);
        o.y = 1; o.yaw = 0; o.arms = 4;
        Random r = new Random(4);
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int i = 0; i < 40; i++) {
            o.shuffle(r);
            int n = 0;
            for (boolean b : o.real) if (b) n++;
            assertEquals(2, n);
            seen.add(java.util.Arrays.toString(o.real));
        }
        assertTrue(seen.size() >= 5);
        assertEquals(0, o.doorAt(-75, 1, 50.6));
        assertEquals(1, o.doorAt(-72, 1, 50.6));
        assertEquals(3, o.doorAt(-66, 1, 50.6));
        assertEquals(-1, o.doorAt(-73.5, 1, 50.6));
        assertEquals(-1, o.doorAt(-75, 1, 49));
        assertEquals(-0.8, o.past(-75, 50.7), 1e-9);                          // pressed against a painted door
    }

    @Test
    void timeTurnsRoundSmoothly() {
        Flow f = new Flow();
        f.reset(2);
        for (int i = 0; i < 50; i++) f.step(2);
        assertEquals(100, f.now, 1e-9);
        f.turn();
        double most = f.now, last = f.now;
        for (int i = 0; i < 60; i++) { f.step(2); assertTrue(Math.abs(f.now - last) <= 2.0001); assertEquals(last, f.was, 1e-9); last = f.now; most = Math.max(most, f.now); }
        assertEquals(-1, f.way());
        assertTrue(f.now < 60 && most < 125);
    }

    @Test
    void aLongCourseIsNotWorthMorePoints() {
        for (int total = 1; total <= 40; total++) {
            int n = 0;
            for (int i = 1; i <= total; i++) if (SkyboundSprintManager.pays(i, total, 7)) n++;
            assertEquals(Math.min(7, total), n);
        }
        assertTrue(SkyboundSprintManager.pays(16, 16, 7));
    }

    @Test
    void theLastSlideIsAHundredBlocksAndNeverTooSteep() {
        assertEquals(23, WipeoutPark.drop(0));
        assertEquals(0, WipeoutPark.drop(WipeoutPark.LAST - 1));
        for (int k = 1; k < WipeoutPark.LAST; k++) {
            assertTrue(WipeoutPark.drop(k - 1) - WipeoutPark.drop(k) <= 1);
            assertTrue(Math.abs(WipeoutPark.bend(k - 1) - WipeoutPark.bend(k)) <= 1);
        }
        assertEquals(WipeoutPark.FINISH[1] + 1, WipeoutPark.LAST_X - WipeoutPark.LAST + 1 - 0, 1);
    }
}
