package nl.kmc.blockball;

import nl.kmc.blockball.BallPhysics.Box;
import nl.kmc.blockball.Tricks.Trick;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** The tricks, the one-two, the shoot-out, the cars and the headlines. */
class TricksTest {

    private static final Box FIELD = new Box(0, 0, 0, 29, 6, 17);

    private static BallPhysics ball() {
        BallPhysics.Config c = new BallPhysics.Config();
        c.radius = 0.6; c.gravity = 18; c.groundFriction = 0.4; c.airDrag = 0.04; c.maxSpeed = 30;
        return new BallPhysics(FIELD, 14.5, 0.6, 8.5, c);
    }

    @Test void theRightTrickForEverySituation() {
        assertEquals(Trick.KICK, Tricks.pick(true, 0.6, false, 0, false));
        assertEquals(Trick.PASS, Tricks.pick(false, 0.6, false, 0, false));
        assertEquals(Trick.KICK, Tricks.pick(true, 0.6, false, -40, false), "a loft stays a kick");
        assertEquals(Trick.LOB, Tricks.pick(false, 0.6, false, -40, false));
        assertEquals(Trick.HEADER, Tricks.pick(true, 1.9, false, 0, false));
        assertEquals(Trick.HEADER, Tricks.pick(true, 1.9, true, 20, false));
        assertEquals(Trick.OVERHEAD, Tricks.pick(true, 1.9, true, -50, false));
        assertEquals(Trick.HEADER, Tricks.pick(true, 1.9, false, -50, false), "not with both feet on the ground");
        assertEquals(Trick.HEEL, Tricks.pick(true, 0.6, false, 0, true));
        assertEquals(Trick.NONE, Tricks.pick(true, 2, false, 0, true));
        assertTrue(Tricks.headerLift(30) < 0 && Tricks.headerLift(-30) > 0);
    }

    @Test void curlToTheRightGoesToTheRight() {
        BallPhysics b = ball();
        b.x = 3;
        b.kick(1, 0, 15, 5);                                            // towards +x, so +z is on the right
        b.setSpin(Tricks.curl(0, 1, 0.12, 1.1, 0.15));
        for (int i = 0; i < 10; i++) b.step(0.05);
        assertTrue(b.z > 8.8, "z " + b.z);
        assertTrue(Tricks.curl(10, 0, 0.12, 1.1, 0.15) > 0);
        assertEquals(0, Tricks.curl(1, 0, 0.12, 1.1, 0.15));
    }

    @Test void theRingLiesWhereTheBallComesDown() {
        BallPhysics b = ball();
        b.x = 4;
        b.kick(1, 0.2, 9, 9);
        double[] at = b.landing(3);
        assertNotNull(at);
        double t = 0;
        do { b.step(0.05); t += 0.05; } while (!(b.vy > 0 && t > 0.6 || b.onGround()));
        assertEquals(at[0], b.x, 0.3);
        assertEquals(at[1], b.z, 0.3);
        assertEquals(at[2], t, 0.06);
    }

    @Test void aOneTwoIsGiveAndTakeWithoutAnOpponent() {
        var t = new MatchLogic.TouchTracker();
        t.touch("a", 0, 10, true);
        assertFalse(t.oneTwo("b", 0, 20, 60));
        t.touch("b", 0, 20, true);
        assertTrue(t.oneTwo("a", 0, 30, 60));
        assertFalse(t.oneTwo("b", 0, 30, 60), "he has the ball himself");
        assertFalse(t.oneTwo("c", 0, 30, 60));
        assertFalse(t.oneTwo("a", 0, 100, 60), "too long ago");
        t.touch("x", 1, 32, false);
        assertFalse(t.oneTwo("a", 0, 34, 60));
    }

    @Test void theShootOutStopsAsSoonAsItIsDecided() {
        Shootout s = new Shootout(3, 8);
        s.kick(true); s.kick(false); s.kick(true); s.kick(false);
        assertTrue(s.over(), "2-0 with one kick left");
        assertEquals(0, s.winner());
        s = new Shootout(3, 8);
        for (int i = 0; i < 6; i++) { assertEquals(i % 2, s.next()); s.kick(true); }
        assertFalse(s.over());
        s.kick(true);
        assertFalse(s.over(), "the other side may still answer");
        s.kick(false);
        assertEquals(0, s.winner());
        s = new Shootout(3, 8);
        for (int i = 0; i < 16; i++) { assertFalse(s.over()); s.kick(i % 4 < 2); }
        assertTrue(s.over());
        assertEquals(-1, s.winner());
    }

    @Test void everyShootOutEndsAndTheWinnerScoredMore() {
        Random r = new Random(3);
        for (int n = 0; n < 2000; n++) {
            Shootout s = new Shootout(3, 8);
            int k = 0;
            while (!s.over()) { s.kick(r.nextInt(3) > 0); assertTrue(++k <= 16); }
            if (s.winner() >= 0) assertTrue(s.goals(s.winner()) > s.goals(1 - s.winner()));
            else assertEquals(s.goals(0), s.goals(1));
        }
    }

    @Test void carsStayOnTheFieldAndHitHarderWhenFast() {
        List<Box> posts = BallPhysics.endZoneBlockers(FIELD, new Box(0, 0, 4, 3, 3, 13));
        Random r = new Random(4);
        CarPhysics a = new CarPhysics(), b = new CarPhysics();
        a.place(10, 8, 0); b.place(20, 8, 2);
        for (int i = 0; i < 20000; i++) {
            a.step(r.nextDouble() * 6, r.nextInt(5) == 0 ? -1 : 1, r.nextBoolean(), 0.1, FIELD, posts);
            b.step(i * 0.03, 1, true, 0.1, FIELD, posts);
            CarPhysics.apart(a, b, FIELD, posts);
            for (CarPhysics c : List.of(a, b)) {
                assertTrue(c.x >= 0.99 && c.x <= 28.01 && c.z >= 0.99 && c.z <= 16.01, c.x + " " + c.z);
                assertTrue(Math.abs(c.speed) <= CarPhysics.BOOST_TOP + 1e-9);
            }
        }
        CarPhysics c = new CarPhysics();
        c.place(5, 8, -Math.PI / 2);
        double slow = c.hit(6.2, 0.6, 8, 0.6)[2];
        for (int i = 0; i < 20; i++) c.step(-Math.PI / 2, 1, false, 0.05, FIELD, List.of());
        assertTrue(c.x > 9);
        double[] h = c.hit(c.x + 1.2, 0.6, 8, 0.6);
        assertTrue(h[0] > 0.9 && h[2] > slow + 5);
        assertNull(c.hit(c.x + 4, 0.6, 8, 0.6));
        assertNull(c.hit(c.x + 1, 3.5, 8, 0.6), "the ball flies over");
    }

    @Test void theHeadlineFitsTheMatch() {
        assertEquals(Headlines.Head.SHOOTOUT, Headlines.pick(2, 2, false, true, 0, 2, 9, true));
        assertEquals(Headlines.Head.DRAW, Headlines.pick(2, 2, true, true, 0, 2, 0, true));
        assertEquals(Headlines.Head.NOGOALS, Headlines.pick(0, 0, true, false, 0, 0, 0, true));
        assertEquals(Headlines.Head.DRAW, Headlines.pick(1, 1, true, false, 0, 1, 0, true));
        assertEquals(Headlines.Head.COMEBACK, Headlines.pick(3, 2, false, false, 2, 3, 0, false));
        assertEquals(Headlines.Head.HATTRICK, Headlines.pick(3, 0, false, false, 0, 3, 0, false));
        assertEquals(Headlines.Head.CLEAN, Headlines.pick(2, 0, false, false, 0, 1, 0, false));
        assertEquals(Headlines.Head.NARROW, Headlines.pick(3, 2, false, false, 1, 2, 0, false));
    }
}
