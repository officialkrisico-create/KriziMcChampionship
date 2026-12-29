package nl.kmc.kmccore.presentation.closing;

import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.presentation.CeremonyCameras;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** The plane that takes the champions home: it crosses the sky behind the towers with their name on a banner behind it. */
final class RescuePlane {

    static final int TICKS = 220;
    private static final double HALF_WAY = 75;

    /** A box of the plane: its middle and size in blocks; +z is the nose, +y is up. */
    private record Box(Material material, double x, double y, double z, double w, double h, double l) { }

    private final Location stage;
    private final double height, behind;
    private final List<BlockDisplay> hull = new ArrayList<>(), propellers = new ArrayList<>();
    private final TextDisplay banner;
    private int age;

    RescuePlane(Location stage, double height, double behind, KMCTeam champions) {
        this.stage = stage;
        this.height = height;
        this.behind = behind;
        Material color = ScoreTowers.concrete(champions.getColor());
        Material body = color == Material.WHITE_CONCRETE ? Material.LIGHT_GRAY_CONCRETE : Material.WHITE_CONCRETE;
        for (Box b : List.of(
                new Box(body, 0, 0, 0, 2.2, 2.2, 11),
                new Box(body, 0, -0.1, 6.2, 1.6, 1.6, 1.4),
                new Box(Material.BLACK_CONCRETE, 0, 0.65, 4.6, 2.24, 0.6, 1.2),
                new Box(color, 0, 0, 1, 2.26, 0.5, 9.1),                                       // the stripe along the side
                new Box(body, 0, 0.7, 1, 15, 0.35, 2.6),                                       // the wings
                new Box(color, 7.7, 0.7, 1, 1.2, 0.4, 2.7),
                new Box(color, -7.7, 0.7, 1, 1.2, 0.4, 2.7),
                new Box(color, 0, 2.2, -5, 0.35, 3, 1.8),                                      // the tail
                new Box(body, 0, 1, -5, 5.4, 0.3, 1.5),
                new Box(Material.GRAY_CONCRETE, 3.6, 0.3, 2.2, 0.9, 0.9, 2),
                new Box(Material.GRAY_CONCRETE, -3.6, 0.3, 2.2, 0.9, 0.9, 2))) hull.add(box(b));
        for (double x : new double[]{3.6, -3.6}) propellers.add(box(new Box(Material.BLACK_CONCRETE, x, 0.3, 3.3, 2.8, 0.25, 0.1)));
        banner = stage.getWorld().spawn(at(0), TextDisplay.class, d -> {
            ScoreTowers.base(d);
            d.setTeleportDuration(3);
            d.setBillboard(Display.Billboard.FIXED);
            d.setBackgroundColor(Color.fromARGB(200, 20, 20, 30));
            d.setText("§6§l ★ " + champions.getColor() + "§l" + champions.getDisplayName() + " §6§l★ ");
            // the plane flies to the right, the text faces the audience: a quarter turn, and far enough behind the tail
            float size = 9, half = (champions.getDisplayName().length() + 6) * size * 0.075f;
            d.setTransformation(new Transformation(new Vector3f(0, -1.2f, -9 - half), new Quaternionf().rotateY((float) (-Math.PI / 2)), new Vector3f(size), new Quaternionf()));
        });
    }

    private BlockDisplay box(Box b) {
        return stage.getWorld().spawn(at(0), BlockDisplay.class, d -> {
            ScoreTowers.base(d);
            d.setTeleportDuration(3);
            d.setBlock(b.material.createBlockData());
            d.setTransformation(new Transformation(new Vector3f((float) (b.x - b.w / 2), (float) (b.y - b.h / 2), (float) (b.z - b.l / 2)),
                    new Quaternionf(), new Vector3f((float) b.w, (float) b.h, (float) b.l), new Quaternionf()));
        });
    }

    /** From the audience's left to its right, a little lower halfway: it dips its wings for the winners. */
    private Location at(int tick) {
        double t = tick / (double) TICKS;
        Location l = CeremonyCameras.ahead(stage, -behind, HALF_WAY * (1 - 2 * t)).add(0, height - 5 * Math.sin(Math.PI * t), 0);
        l.setYaw(stage.getYaw() - 90);
        l.setPitch(0);
        return l;
    }

    /** Call every tick. @return false when it is out of sight */
    boolean fly() {
        if (++age > TICKS) return false;
        Location l = at(age);
        if (age % 2 == 0) {
            for (BlockDisplay d : hull) d.teleport(l);
            banner.teleport(l);
            for (int i = 0; i < propellers.size(); i++) {
                BlockDisplay d = propellers.get(i);
                d.teleport(l);
                float x = i == 0 ? 3.6f : -3.6f;
                Quaternionf turn = new Quaternionf().rotateZ(age * 0.9f);
                Vector3f middle = turn.transform(new Vector3f(-1.4f, -0.125f, 0));
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(2);
                d.setTransformation(new Transformation(middle.add(x, 0.3f, 3.3f), turn, new Vector3f(2.8f, 0.25f, 0.1f), new Quaternionf()));
            }
        }
        for (double side : new double[]{7.5, -7.5})
            l.getWorld().spawnParticle(Particle.CLOUD, CeremonyCameras.ahead(l, 0, side).add(0, 0.7, 0), 1, 0.05, 0.05, 0.05, 0, null, true);
        return true;
    }

    void remove() {
        hull.forEach(BlockDisplay::remove);
        propellers.forEach(BlockDisplay::remove);
        banner.remove();
    }
}
