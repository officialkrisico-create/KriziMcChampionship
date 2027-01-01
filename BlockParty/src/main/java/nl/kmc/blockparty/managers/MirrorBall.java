package nl.kmc.blockparty.managers;

import nl.kmc.kmccore.fx.Boxes;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.BlockDisplay;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

import static org.bukkit.Material.*;

/** The glitter ball of six metres: it hangs and turns above the middle, until it breaks off and rolls over the floor. */
final class MirrorBall {

    enum State { HANGS, SHAKES, FALLS, ROLLS, GONE }

    static final double RADIUS = 3;
    private static final int[] ROWS = {4, 8, 10, 8, 4};
    private static final Material[] MIRROR = {WHITE_CONCRETE, SEA_LANTERN, LIGHT_GRAY_CONCRETE, LIGHT_BLUE_STAINED_GLASS, WHITE_CONCRETE, PINK_STAINED_GLASS, SEA_LANTERN};

    private final Location base;                                  // the middle of the floor, on top
    private final double height;
    private final List<BlockDisplay> tiles = new ArrayList<>();
    private final List<Vector3f> out = new ArrayList<>();
    private final BlockDisplay chain;
    private Quaternionf turn = new Quaternionf();
    private int age;
    State state = State.HANGS;
    double x, y, z, vx, vz;
    private double vy;

    MirrorBall(Location base, double height) {
        this.base = base; this.height = height; y = height;
        int n = 0;
        for (int row = 0; row < ROWS.length; row++) for (int i = 0; i < ROWS[row]; i++, n++) {
            double up = Math.toRadians(-68 + row * 34), a = Math.PI * 2 * (i + row * 0.5) / ROWS[row];
            out.add(new Vector3f((float) (Math.cos(up) * Math.cos(a)), (float) Math.sin(up), (float) (Math.cos(up) * Math.sin(a))));
            tiles.add(Boxes.block(base, MIRROR[n % MIRROR.length]));
        }
        for (int i = 0; i < 3; i++) { out.add(null); tiles.add(Boxes.block(base, LIGHT_GRAY_CONCRETE)); }     // what you see between the mirrors
        chain = Boxes.block(base, IRON_BLOCK);
        draw(0);
        chain(5.5);
    }

    private void chain(double length) { Boxes.put(chain, 0, height + RADIUS + length / 2, 0, new Quaternionf(), 0.3, Math.max(0.001, length), 0.3, 6); }

    void breakLoose() { if (state == State.HANGS) { state = State.SHAKES; age = 0; } }

    /** Straight towards this direction from now on. */
    void roll(double dx, double dz, double speed) { double d = Math.max(0.01, Math.hypot(dx, dz)); vx = dx / d * speed; vz = dz / d * speed; }

    /** Back on its chain for the next round. */
    void hang() {
        if (state == State.HANGS) return;
        state = State.HANGS; age = 0; x = z = vx = vz = vy = 0; y = height;
        draw(0); chain(5.5);
    }

    /** Every two ticks. @return true at the moment it hits the floor */
    boolean tick(boolean floor) {
        age += 2;
        boolean blow = false;
        switch (state) {
            case HANGS -> { if (age % 10 == 0) { turn = new Quaternionf().rotateY(0.22f).mul(turn); draw(10); } }
            case SHAKES -> {
                turn = new Quaternionf().rotateZ((float) (Math.sin(age) * 0.12)).mul(turn);
                y = height + Math.sin(age * 1.3) * 0.25;
                draw(2);
                if (age >= 20) { state = State.FALLS; vy = 0; chain(0.6); }
            }
            case FALLS -> {
                vy -= 0.14; y += vy * 2;
                if (floor && y <= RADIUS) { y = RADIUS; blow = true; state = State.ROLLS; }
                draw(2);
            }
            case ROLLS -> {
                x += vx * 2; z += vz * 2;
                double d = Math.hypot(vx, vz) * 2;
                if (d > 0) turn = new Quaternionf().rotateAxis((float) (d / RADIUS), (float) (vz * 2 / d), 0, (float) (-vx * 2 / d)).mul(turn);
                if (!floor) { state = State.FALLS; vy = 0; }
                draw(2);
            }
            default -> { }
        }
        if (y < -28 && state != State.GONE) { state = State.GONE; tiles.forEach(Boxes::hide); }
        return blow;
    }

    private void draw(int ticks) {
        for (int i = 0; i < tiles.size(); i++) {
            Vector3f o = out.get(i);
            if (o == null) {
                Quaternionf q = new Quaternionf(turn).rotateXYZ(i * 0.9f, i * 0.7f, i * 0.4f);
                Boxes.put(tiles.get(i), x, y, z, q, RADIUS * 1.28, RADIUS * 1.28, RADIUS * 1.28, ticks);
                continue;
            }
            Vector3f p = turn.transform(new Vector3f(o)).mul((float) (RADIUS - 0.25));
            Quaternionf q = new Quaternionf(turn).mul(new Quaternionf().rotationTo(new Vector3f(0, 0, 1), o));
            Boxes.put(tiles.get(i), x + p.x, y + p.y, z + p.z, q, 1.75, 1.75, 0.35, ticks);
        }
    }

    Location at() { return base.clone().add(x, y, z); }

    void remove() { tiles.forEach(BlockDisplay::remove); chain.remove(); }
}
