package nl.kmc.laser;

import nl.kmc.kmccore.fx.Boxes;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.BlockDisplay;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** The sleeping robot next to a board. Every puzzle its team solves wakes one more part of it: eyes, one arm, the other arm, legs, and then it dances. */
final class Robot {

    private static final int STEP = 10;
    private final Location at;
    private final Quaternionf face;
    private final List<BlockDisplay> parts = new ArrayList<>();
    private int awake;
    private boolean party;

    Robot(Location at, float yaw, Material team) {
        this.at = at;
        face = new Quaternionf().rotateY((float) Math.toRadians(-yaw));
        Material dark = Material.GRAY_CONCRETE, light = Material.LIGHT_GRAY_CONCRETE;
        for (Material m : new Material[]{light, team, light, Material.BLACK_CONCRETE, Material.BLACK_CONCRETE, dark, Material.BLACK_CONCRETE, light, team, light, team, dark, team, dark, team}) parts.add(Boxes.block(at, m));
        draw(0);
    }

    /** One more part wakes up. */
    void wake() {
        awake++;
        if (awake == 1) for (int i : new int[]{3, 4, 6}) parts.get(i).setBlock(Material.SEA_LANTERN.createBlockData());
        at.getWorld().playSound(at, Sound.ENTITY_IRON_GOLEM_REPAIR, 1.5f, 0.7f + 0.12f * Math.min(5, awake));
        at.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, at.clone().add(0, 2.5, 0), 40, 0.8, 1.2, 0.8, 0.2);
    }

    int awake() { return awake; }
    void party() { if (awake == 0) wake(); party = true; }

    void tick(int now) { if (now % STEP == 0 && awake > 0) draw(now / STEP); }

    private void part(int i, Vector3f root, Quaternionf turn, double x, double y, double z, double sx, double sy, double sz) {
        Vector3f p = turn.transform(new Vector3f((float) x, (float) y, (float) z)).add(root);
        Vector3f o = face.transform(p);
        Boxes.put(parts.get(i), o.x, o.y, o.z, new Quaternionf(face).mul(turn), sx, sy, sz, STEP);
    }

    private void draw(int beat) {
        int n = party ? 9 : awake;
        float s = (beat & 1) == 0 ? 1 : -1;
        float up = n >= 5 && s > 0 ? (party ? 0.7f : 0.3f) : 0;
        Quaternionf body = new Quaternionf().rotateZ(n >= 5 ? 0.1f * s : 0).rotateX(n == 0 ? 0.12f : 0);
        Vector3f root = new Vector3f(0, up, 0);
        part(0, root, body, 0, 2.1, 0, 1.5, 1.6, 0.9);
        part(1, root, body, 0, 2.3, 0.47, 0.8, 0.6, 0.08);
        Quaternionf head = new Quaternionf(body).rotateX(n == 0 ? 0.55f : 0).rotateY(n >= 1 ? 0.35f * s : 0);
        Vector3f neck = body.transform(new Vector3f(0, 2.95f, 0)).add(root);
        part(2, neck, head, 0, 0.5, 0, 1.1, 0.9, 0.95);
        part(3, neck, head, -0.27, 0.55, 0.48, 0.24, n == 0 ? 0.07 : 0.26, 0.06);
        part(4, neck, head, 0.27, 0.55, 0.48, 0.24, n == 0 ? 0.07 : 0.26, 0.06);
        part(5, neck, head, 0, 1.15, 0, 0.1, 0.45, 0.1);
        part(6, neck, head, 0, 1.45, 0, 0.24, 0.24, 0.24);
        for (int side = 0; side < 2; side++) {
            float k = side == 0 ? -1 : 1;
            boolean arm = n >= 2 + side, leg = n >= 4;
            Quaternionf a = new Quaternionf(body).rotateZ(arm ? k * (2.2f + 0.45f * s * (party ? 1 : k)) : k * 0.06f);
            Vector3f shoulder = body.transform(new Vector3f(k * 0.98f, 2.75f, 0)).add(root);
            part(7 + side * 2, shoulder, a, 0, -0.6, 0, 0.42, 1.2, 0.42);
            part(8 + side * 2, shoulder, a, 0, -1.35, 0, 0.55, 0.45, 0.55);
            Quaternionf l = new Quaternionf().rotateX(leg ? 0.35f * s * k : 0);
            Vector3f hip = new Vector3f(k * 0.42f, 1.3f, 0).add(root);
            part(11 + side * 2, hip, l, 0, -0.5, 0, 0.5, 1.05, 0.5);
            part(12 + side * 2, hip, l, 0, -1.12, 0.12, 0.62, 0.34, 0.9);
        }
    }

    int displays() { return parts.size(); }
    void remove() { parts.forEach(BlockDisplay::remove); parts.clear(); }
}
