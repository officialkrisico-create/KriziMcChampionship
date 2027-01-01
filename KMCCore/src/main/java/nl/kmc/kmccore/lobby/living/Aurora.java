package nl.kmc.kmccore.lobby.living;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.presentation.NightSky;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.BlockDisplay;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/** Northern lights over the lobby, for a minute, after somebody broke a record: the night falls and three curtains of light wave in the sky. */
final class Aurora {

    static final int TICKS = 1300, STEP = 20;
    private static final int PANELS = 15;
    private static final Material[] LIGHT = {Material.LIME_STAINED_GLASS, Material.CYAN_STAINED_GLASS, Material.PURPLE_STAINED_GLASS};

    private final List<BlockDisplay> panels = new ArrayList<>();
    private final NightSky night;
    private int age;

    /** @param over where the players are; the lights hang in the direction it looks */
    Aurora(KMCCore plugin, Location over) {
        night = NightSky.fall(plugin, over.getWorld());
        float facing = (float) Math.toRadians(-over.getYaw());
        for (int c = 0; c < LIGHT.length; c++) for (int i = 0; i < PANELS; i++) {
            BlockDisplay d = Boxes.block(over, LIGHT[c]);
            d.addScoreboardTag(Figure.TAG);
            d.setViewRange(6);
            panels.add(d);
        }
        this.facing = facing;
    }

    private final float facing;

    /** @return false when it is over */
    boolean tick(int step) {
        age += step;
        if (age > TICKS || !panels.get(0).isValid()) return false;
        if (age % STEP >= step) return true;
        double grow = Math.min(1, age / 100.0) * Math.min(1, (TICKS - age) / 100.0);
        Quaternionf all = new Quaternionf().rotateY(facing);
        for (int c = 0; c < LIGHT.length; c++) for (int i = 0; i < PANELS; i++) {
            double t = age * 0.02 + c * 2.1, x = (i - (PANELS - 1) / 2.0) * 7, z = 34 + c * 13 + Math.sin(t + i * 0.55) * 7, slope = Math.cos(t + i * 0.55) * 7 * 0.55 / 7;
            double h = (13 + 6 * Math.sin(t * 1.7 + i * 0.9)) * grow;
            var at = all.transform(new org.joml.Vector3f((float) x, (float) (42 + c * 5 + h / 2), (float) z));
            Boxes.put(panels.get(c * PANELS + i), at.x, at.y, at.z, new Quaternionf(all).rotateY((float) -Math.atan(slope)).rotateX(0.25f), 7.3, Math.max(0.001, h), 0.2, STEP);
        }
        return true;
    }

    int size() { return panels.size(); }

    void remove() { night.day(); panels.forEach(BlockDisplay::remove); }
}
