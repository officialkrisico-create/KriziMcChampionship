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

/** The DJ: a player of ten metres high behind the decks. He dances, holds up the colour of the round, points at it, and shows the moves. */
final class Dj {

    enum Move { DUCK, JUMP, TURN }

    static final int STEP = 4;
    private static final int LEG_L = 0, LEG_R = 2, BODY = 4, HEAD = 7, ARM_L = 14, ARM_R = 17;

    private final Location feet;
    private final Quaternionf facing;
    private final double u;                                    // one pixel of a skin in blocks
    private final List<BlockDisplay> parts = new ArrayList<>();
    private Vector3f target;                                   // in his own directions, from between his feet
    private Move move;
    private int moveUntil, colourAt = -100, now;
    private Material colour;

    /** {@code feet}: between his shoes; he looks towards {@code yaw} (radians, 0 is +z). */
    Dj(Location feet, double yaw, double height) {
        this.feet = feet;
        this.facing = new Quaternionf().rotateY((float) yaw);
        this.u = height / 32;
        Material skin = WHITE_TERRACOTTA;
        for (Material m : new Material[]{BLACK_CONCRETE, WHITE_CONCRETE, BLACK_CONCRETE, WHITE_CONCRETE,     // legs and shoes
                PURPLE_CONCRETE, LIME_CONCRETE, YELLOW_CONCRETE,                                             // jumper, stripe, chain
                skin, BROWN_CONCRETE, BLACK_CONCRETE, SEA_LANTERN, MAGENTA_CONCRETE, MAGENTA_CONCRETE, BLACK_CONCRETE,   // head, hair, glasses (2), headphones (3)
                PURPLE_CONCRETE, skin, WHITE_CONCRETE, PURPLE_CONCRETE, skin}) parts.add(Boxes.block(feet, m));   // arm, hand, the colour he holds, arm, hand
        parts.get(16).setGlowing(true);
    }

    /** The colour he holds up, and the spot on the floor he points at (null: he does not point). */
    void show(Material m, Location at) {
        colour = m; colourAt = now;
        parts.get(16).setBlock(m.createBlockData());
        target = at == null ? null : facing.invert(new Quaternionf()).transform(new Vector3f((float) (at.getX() - feet.getX()), (float) (at.getY() - feet.getY()), (float) (at.getZ() - feet.getZ())));
    }

    void rest() { colour = null; target = null; }

    void demonstrate(Move m, int ticks) { move = m; moveUntil = now + ticks; }

    /** Where the finger he points with is now, or null. */
    Location finger() {
        if (target == null) return null;
        Vector3f s = new Vector3f((float) (6 * u), (float) (22 * u), 0), d = new Vector3f(target).sub(s).normalize().mul((float) (11 * u));
        s.add(d); facing.transform(s);
        return feet.clone().add(s.x, s.y, s.z);
    }

    void tick() {
        now += 2;
        if (now % STEP != 0) return;
        double beat = now * Math.PI / 10, bob = Math.abs(Math.sin(beat)) * 1.2, down = 0, up = 0, spin = Math.sin(beat / 2) * 0.12;
        boolean busy = move != null && now < moveUntil;
        if (busy) {
            double t = Math.abs(Math.sin(now * Math.PI / 16));
            switch (move) {
                case DUCK -> down = 7 * t;
                case JUMP -> up = 9 * t;
                case TURN -> spin = now * Math.PI / 16;
            }
        } else move = null;
        down += bob;
        Quaternionf all = new Quaternionf(facing).rotateY((float) spin);
        double leg = 12 - down;
        for (int s = -1; s <= 1; s += 2) {
            int i = s < 0 ? LEG_L : LEG_R;
            part(i, all, s * 2.05, up + 2 + (leg - 2) / 2, 0, 0, 0, 0, null, 4, leg - 2, 4);
            part(i + 1, all, s * 2.05, up + 1, 0.4, 0, 0, 0, null, 4.3, 2, 5);
        }
        double hip = up + leg, neck = hip + 12;
        part(BODY, all, 0, hip + 6, 0, 0, 0, 0, null, 8, 12, 4);
        part(BODY + 1, all, 0, hip + 6, 0, 0, 0, 0, null, 8.2, 1.6, 4.2);
        part(BODY + 2, all, 0, hip + 9.5, 2.1, 0, 0, 0, null, 2, 2, 0.6);

        Quaternionf look = target == null || busy ? new Quaternionf().rotateX((float) (0.12 + Math.sin(beat) * 0.12)) : towards(new Vector3f(0, 0, 1), new Vector3f(target).sub(0, (float) (28 * u), 0));
        part(HEAD, all, 0, neck, 0, 0, 4, 0, look, 8, 8, 8);
        part(HEAD + 1, all, 0, neck, 0, 0, 7.3, -0.3, look, 8.6, 2.4, 8.8);
        part(HEAD + 2, all, 0, neck, 0, 0, 4.4, 4, look, 7.6, 2, 0.8);
        part(HEAD + 3, all, 0, neck, 0, 0, 4.5, 4.25, look, 6.8, 0.7, 0.7);
        for (int s = -1; s <= 1; s += 2) part(s < 0 ? HEAD + 4 : HEAD + 5, all, 0, neck, 0, s * 4.7, 4, 0, look, 1.6, 4, 4);
        part(HEAD + 6, all, 0, neck, 0, 0, 9, 0, look, 10, 1, 1.6);

        // left arm: up in the air with the colour; right arm: points, or scratches a record
        boolean holds = colour != null && !busy;
        Quaternionf left = holds ? new Quaternionf().rotateZ((float) (-2.7 + Math.sin(beat) * 0.15)) : arm(-1, beat, busy), right = target != null && !busy ? towards(new Vector3f(0, -1, 0), new Vector3f(target).sub((float) (6 * u), (float) (22 * u), 0)) : arm(1, beat, busy);
        part(ARM_L, all, -6, neck - 2, 0, 0, -3, 0, left, 4, 9, 4);
        part(ARM_L + 1, all, -6, neck - 2, 0, 0, -8.7, 0, left, 4, 2.6, 4);
        double pop = colour == null ? 0.01 : Math.min(1, (now - colourAt + STEP) / 8.0) * (9 + Math.sin(beat));
        part(ARM_L + 2, all, -6, neck - 2, 0, 0, -15, 0, left, pop, pop, pop);
        part(ARM_R, all, 6, neck - 2, 0, 0, -3, 0, right, 4, 9, 4);
        part(ARM_R + 1, all, 6, neck - 2, 0, 0, -8.7, 0, right, 4, 2.6, 4);
    }

    private static Quaternionf arm(int side, double beat, boolean busy) {
        return busy ? new Quaternionf().rotateZ((float) (side * 1.9)) : new Quaternionf().rotateX((float) (-0.95 + Math.sin(beat + side) * 0.35)).rotateZ((float) (side * -0.15));
    }

    private static Quaternionf towards(Vector3f from, Vector3f to) { return new Quaternionf().rotationTo(from, to.normalize()); }

    /** A box of (w, h, d) pixels at an offset (ox, oy, oz) from a joint (x, y, z), turned around that joint. */
    private void part(int i, Quaternionf all, double x, double y, double z, double ox, double oy, double oz, Quaternionf turn, double w, double h, double d) {
        Vector3f p = new Vector3f((float) ox, (float) oy, (float) oz);
        if (turn != null) turn.transform(p);
        p.add((float) x, (float) y, (float) z).mul((float) u);
        all.transform(p);
        Boxes.put(parts.get(i), p.x, p.y, p.z, turn == null ? all : new Quaternionf(all).mul(turn), w * u, h * u, d * u, STEP);
    }

    void remove() { parts.forEach(BlockDisplay::remove); parts.clear(); }
}
