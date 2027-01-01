package nl.kmc.blockball;

import nl.kmc.blockball.BallPhysics.Box;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.*;

/** Still level after overtime: penalties. One kicker against the keeper, and everybody else looks through a camera behind the ball. */
final class Penalties {

    enum Step { SETUP, AIM, FLY, RESULT }
    /** What the match has to do for it. */
    interface Host {
        List<UUID> players(int side);
        UUID keeper(int side);
        void title(String key, int stay, Object... args);
        void whistle(int times);
        Location home(UUID id);
    }

    private static final double DISTANCE = 8;
    private static final int SETUP = 36, AIM = 160, FLY = 56, RESULT = 36;

    final Shootout score;
    private final Host host;
    private final BallPhysics ball;
    private final Box[] goals;
    private final World w;
    private final BallCamera camera;
    private final int[] turn = new int[2];
    private Step step;
    private int left;
    private UUID kicker, keeper;
    private Vector way;                              // from the spot to the goal
    private double spotX, spotZ;
    int kicks, watched;

    Penalties(World w, BallPhysics ball, Box goalA, Box goalB, Host host, int each, int most) {
        this.w = w; this.ball = ball; this.goals = new Box[]{goalA, goalB}; this.host = host;
        score = new Shootout(each, most);
        camera = new BallCamera(new Location(w, ball.x, ball.y + 3, ball.z));
        setUp();
    }

    private void setUp() {
        int side = score.next();
        Box g = goals[1 - side], f = ball.field();
        List<UUID> own = host.players(side);
        step = Step.SETUP;
        left = SETUP;
        kicker = own.isEmpty() ? null : own.get(turn[side]++ % own.size());
        keeper = host.keeper(1 - side);
        boolean alongX = Math.abs(g.centerX() - f.centerX()) >= Math.abs(g.centerZ() - f.centerZ());
        way = alongX ? new Vector(Math.signum(g.centerX() - f.centerX()), 0, 0) : new Vector(0, 0, Math.signum(g.centerZ() - f.centerZ()));
        double mouthX = alongX ? way.getX() > 0 ? g.minX() : g.maxX() : g.centerX(), mouthZ = alongX ? g.centerZ() : way.getZ() > 0 ? g.minZ() : g.maxZ();
        spotX = mouthX - way.getX() * DISTANCE;
        spotZ = mouthZ - way.getZ() * DISTANCE;
        ball.reset();
        ball.x = spotX; ball.z = spotZ; ball.y = ball.groundY();
        ball.setFrozen(true);
        Location from = at(-3.2), line = new Location(w, mouthX - way.getX() * 0.7, f.minY(), mouthZ - way.getZ() * 0.7);
        line.setDirection(way.clone().multiply(-1));
        for (int s = 0; s < 2; s++) for (UUID id : host.players(s)) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            if (id.equals(kicker) || id.equals(keeper)) { camera.remove(p); p.teleport(id.equals(kicker) ? from : line); }
            else if (!camera.has(id)) camera.add(p, host.home(id));
        }
        watched = Math.max(watched, camera.size());
        Player p = kicker == null ? null : Bukkit.getPlayer(kicker);
        host.title("blockball.pens.turn", 30, p == null ? "?" : p.getName(), score.dots(0), score.dots(1));
    }

    /** So many blocks further than the spot, on the floor, looking at the goal. */
    private Location at(double far) {
        Location l = new Location(w, spotX + way.getX() * far, ball.field().minY(), spotZ + way.getZ() * far);
        l.setDirection(way);
        return l;
    }

    /** May he play the ball now? The kicker once, and the keeper when it is on its way. */
    boolean may(UUID id) { return step == Step.AIM && id.equals(kicker) || step == Step.FLY && id.equals(keeper); }
    Step step() { return step; }
    UUID kicker() { return kicker; }
    UUID keeper() { return keeper; }

    /** The ball has been hit. */
    void played(UUID id) {
        if (step != Step.AIM || !id.equals(kicker)) return;
        step = Step.FLY;
        left = FLY;
        kicks++;
        Player p = Bukkit.getPlayer(id);
        if (p != null) camera.add(p, host.home(id));
    }

    /** @param held the keeper has the ball in his hands. @return false when there is a winner (or nobody can go on) */
    boolean tick(double dt, boolean held) {
        left -= 2;
        ball.step(dt);
        boolean fly = step == Step.FLY;
        camera.move(ball.x, Math.min(ball.y, ball.field().minY() + 2.2), ball.z, way, fly ? 4.2 : 5.4, fly ? 1.5 : 2.4);
        switch (step) {
            case SETUP -> {
                if (left > 0) { hold(kicker, at(-3.2)); return true; }
                step = Step.AIM;
                left = AIM;
                ball.setFrozen(false);
                host.whistle(1);
            }
            case AIM -> {
                ball.x = spotX; ball.z = spotZ; ball.y = ball.groundY(); ball.vx = ball.vy = ball.vz = 0;
                hold(keeper, null);
                if (left <= 0 || kicker == null || Bukkit.getPlayer(kicker) == null) result(false, "late");
            }
            case FLY -> {
                int in = ball.goalAt(goals[0], goals[1]);
                if (in == 1 - score.next()) result(true, "goal");
                else if (held) result(false, "saved");
                else if (left <= 0 || left < FLY - 10 && ball.speed() < 0.5) result(false, "missed");
            }
            case RESULT -> {
                if (left > 0) return true;
                if (score.over()) return false;
                if (host.players(0).isEmpty() || host.players(1).isEmpty()) return false;
                setUp();
            }
        }
        return true;
    }

    /** The kicker waits for the whistle; the keeper stays on his line until the ball is hit. */
    private void hold(UUID id, Location place) {
        Player p = id == null ? null : Bukkit.getPlayer(id);
        if (p == null) return;
        if (place != null) { if (p.getLocation().distanceSquared(place) > 0.6) { place.setYaw(p.getLocation().getYaw()); place.setPitch(p.getLocation().getPitch()); p.teleport(place); } return; }
        Location l = p.getLocation();
        Box g = goals[1 - score.next()];
        double out = way.getX() != 0 ? Math.abs(l.getX() - g.centerX()) : Math.abs(l.getZ() - g.centerZ()), most = (way.getX() != 0 ? g.maxX() - g.minX() : g.maxZ() - g.minZ()) / 2 + 1.6;
        if (out <= most) return;
        l.subtract(new Vector(-way.getX(), 0, -way.getZ()).multiply(out - most + 0.3));
        p.teleport(l);
    }

    private void result(boolean goal, String how) {
        score.kick(goal);
        step = Step.RESULT;
        left = RESULT;
        ball.setFrozen(true);
        host.title("blockball.pens." + how, 24, score.dots(0), score.dots(1));
        Location g = new Location(w, goals[1 - sideOfLast()].centerX(), goals[1 - sideOfLast()].minY() + 1, goals[1 - sideOfLast()].centerZ());
        if (goal) { w.spawnParticle(Particle.FIREWORK, g, 50, 1, 1, 1, 0.15); w.playSound(g, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 2f, 1f); }
        else w.playSound(g, Sound.ENTITY_VILLAGER_NO, 1.5f, 0.7f);
    }

    /** The side that took the last kick. */
    private int sideOfLast() { return score.taken(0) > score.taken(1) ? 0 : 1; }

    void gone(UUID id) { Player p = Bukkit.getPlayer(id); if (p != null) camera.remove(p); }
    void clear() { camera.clear(); }
}
