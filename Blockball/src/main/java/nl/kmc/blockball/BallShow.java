package nl.kmc.blockball;

import nl.kmc.kmccore.fx.Boxes;
import org.bukkit.*;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/** What the ball shows: a glowing tail at a hard shot, the place where it will land, and the long arms of a keeper who dives. */
final class BallShow {

    private static final int PARTS = 12;

    private final World w;
    private final BallPhysics ball;
    private final Location home;
    private final List<BlockDisplay> tail = new ArrayList<>(), mark = new ArrayList<>(), arms = new ArrayList<>();
    private final ArrayDeque<double[]> past = new ArrayDeque<>();
    private Material glass = Material.WHITE_STAINED_GLASS;
    private int hot, age, armsLeft;
    private Player diver;
    private boolean marked;
    int shown, landed;

    BallShow(World w, BallPhysics ball) { this.w = w; this.ball = ball; home = new Location(w, ball.x, ball.y, ball.z); }

    /** Somebody of this colour played the ball. */
    void touched(Material concrete) {
        Material g = Material.valueOf(concrete.name().replace("_CONCRETE", "_STAINED_GLASS"));
        if (g == glass) return;
        glass = g;
        tail.forEach(d -> d.setBlock(g.createBlockData()));
    }

    /** @param fast from this speed the ball has a tail */
    void tick(boolean trail, double fast, boolean landing) {
        age += 2;
        past.addFirst(new double[]{ball.x, ball.y, ball.z});
        while (past.size() > PARTS + 1) past.removeLast();
        if (trail && ball.speed() >= fast) hot = PARTS; else if (hot > 0) hot--;
        if (hot > 0) tail(); else if (!tail.isEmpty() && tail.get(0).isValid()) { tail.forEach(BlockDisplay::remove); tail.clear(); }
        if (landing) mark();
        if (armsLeft > 0) arms();
    }

    private void tail() {
        shown++;
        if (tail.isEmpty()) for (int i = 0; i < PARTS; i++) tail.add(Boxes.block(home, glass));
        List<double[]> p = List.copyOf(past);
        for (int i = 0; i < PARTS; i++) {
            BlockDisplay d = tail.get(i);
            if (i + 1 >= p.size() || i >= hot) { Boxes.hide(d); continue; }
            double[] a = p.get(i), b = p.get(i + 1);
            Vector3f way = new Vector3f((float) (b[0] - a[0]), (float) (b[1] - a[1]), (float) (b[2] - a[2]));
            double len = way.length();
            if (len < 0.02 || len > 4) { Boxes.hide(d); continue; }
            double thick = ball.cfg.radius * 1.5 * (1 - i / (double) PARTS) * Math.min(1, hot / 6.0);
            Boxes.put(d, (a[0] + b[0]) / 2 - home.getX(), (a[1] + b[1]) / 2 - home.getY(), (a[2] + b[2]) / 2 - home.getZ(), new Quaternionf().rotationTo(new Vector3f(0, 0, 1), way.normalize(new Vector3f())), thick, thick, len + 0.08, 2);
        }
    }

    private void mark() {
        double[] at = !ball.frozen() && ball.y - ball.groundY() > 0.9 ? ball.landing(3) : null;
        if (at == null || at[2] < 0.25) { if (marked) { mark.forEach(Boxes::hide); marked = false; } return; }
        landed++;
        if (mark.isEmpty()) for (int i = 0; i < 4; i++) mark.add(Boxes.block(home, Material.YELLOW_CONCRETE));
        double r = 0.55 + Math.min(1.6, at[2] * 1.3), y = ball.field().minY() + 0.04 - home.getY();                // the ring closes as the ball comes down
        for (int i = 0; i < 4; i++) {
            Quaternionf q = new Quaternionf().rotateY((float) (i * Math.PI / 2 + age * 0.05));
            Vector3f p = q.transform(new Vector3f(0, 0, (float) r));
            Boxes.put(mark.get(i), at[0] - home.getX() + p.x, y, at[1] - home.getZ() + p.z, q, r * 1.25, 0.05, 0.16, marked ? 2 : 0);
        }
        marked = true;
    }

    /** The arms of the keeper shoot out to the ball. */
    void dive(Player keeper, Material sleeve) {
        arms.forEach(BlockDisplay::remove);
        arms.clear();
        diver = keeper;
        armsLeft = 16;
        for (int i = 0; i < 4; i++) arms.add(Boxes.block(home, i < 2 ? sleeve : Material.LIME_CONCRETE));
        arms();
    }

    private void arms() {
        armsLeft -= 2;
        if (armsLeft <= 0 || diver == null || !diver.isOnline() || diver.getWorld() != w) { arms.forEach(BlockDisplay::remove); arms.clear(); armsLeft = 0; return; }
        Vector from = diver.getLocation().toVector().add(new Vector(0, 1.25, 0)), to = new Vector(ball.x, ball.y, ball.z).subtract(from);
        double len = Math.min(5.5, Math.max(0.6, to.length() - 0.5)) * Math.min(1, armsLeft / 7.0);
        if (to.lengthSquared() < 1e-4) to = new Vector(0, 0, 1);
        to.normalize();
        Quaternionf q = new Quaternionf().rotationTo(new Vector3f(0, 0, 1), to.toVector3f());
        for (int i = 0; i < 2; i++) {
            Vector3f side = q.transform(new Vector3f(i == 0 ? -0.28f : 0.28f, 0, 0));
            double x = from.getX() - home.getX() + side.x, y = from.getY() - home.getY() + side.y, z = from.getZ() - home.getZ() + side.z;
            Boxes.put(arms.get(i), x + to.getX() * len / 2, y + to.getY() * len / 2, z + to.getZ() * len / 2, q, 0.2, 0.2, Math.max(0.05, len), 2);
            Boxes.put(arms.get(i + 2), x + to.getX() * len, y + to.getY() * len, z + to.getZ() * len, q, 0.42, 0.42, 0.34, 2);
        }
    }

    void clear() {
        for (List<BlockDisplay> l : List.of(tail, mark, arms)) { l.forEach(BlockDisplay::remove); l.clear(); }
        past.clear();
        hot = armsLeft = 0;
        marked = false;
    }
}
