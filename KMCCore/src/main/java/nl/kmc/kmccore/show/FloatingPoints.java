package nl.kmc.kmccore.show;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.fx.Boxes;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/**
 * Every point floats: a number pops up in front of who earned it and rises away, and everybody else sees it above his head. What comes in
 * shortly after each other becomes one number, so that a busy game does not fill the screen.
 */
public final class FloatingPoints {

    static final int GATHER = 4, LIFE = 22, MOST = 120;

    private final KMCCore plugin;
    private final Map<UUID, Integer> waiting = new LinkedHashMap<>();
    private final Random rnd = new Random();
    private final Set<TextDisplay> there = new HashSet<>();

    public FloatingPoints(KMCCore plugin) { this.plugin = plugin; }

    /** The colour of a number: the bigger, the warmer. */
    static String look(int points) { return points >= 15 ? "§d§l" : points >= 8 ? "§6§l" : points >= 3 ? "§e" : "§f"; }

    static float size(int points) { return points >= 15 ? 1.5f : points >= 8 ? 1.25f : points >= 3 ? 1f : 0.8f; }

    public void earned(Player p, int points) {
        if (points <= 0 || !plugin.getConfig().getBoolean("presentation.floating-points", true)) return;
        if (waiting.merge(p.getUniqueId(), points, Integer::sum) == points) Bukkit.getScheduler().runTaskLater(plugin, () -> show(p), GATHER);
    }

    private void show(Player p) {
        Integer n = waiting.remove(p.getUniqueId());
        if (n == null || !p.isOnline() || there.size() >= MOST) return;
        Location eye = p.getEyeLocation(), at = eye.clone().add(eye.getDirection().multiply(2.4));
        double side = (rnd.nextBoolean() ? 1 : -1) * (0.7 + rnd.nextDouble() * 0.5), a = Math.toRadians(eye.getYaw());
        at.add(Math.cos(a) * side, 0.1 + rnd.nextDouble() * 0.3, Math.sin(a) * side);
        TextDisplay own = text(at, n, 0.8f);
        own.setVisibleByDefault(false);
        p.showEntity(plugin, own);
        rise(own, 1.1f, 0.8f * size(n));
        if (nl.kmc.core.RunningGames.nametagsHidden() || nl.kmc.core.Ghosts.isOut(p) || p.isInvisible()) return;       // it would give him away
        TextDisplay rest = text(p.getLocation().add(0, 2.5, 0), n, 1.1f);
        p.hideEntity(plugin, rest);
        rise(rest, 1.3f, 1.1f * size(n));
    }

    private TextDisplay text(Location at, int n, float size) {
        at.setYaw(0);
        at.setPitch(0);
        TextDisplay t = at.getWorld().spawn(at, TextDisplay.class, d -> {
            Boxes.common(d);
            d.setViewRange(0.6f);
            d.setBillboard(Display.Billboard.CENTER);
            d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            d.setShadowed(true);
            d.setText(look(n) + "+" + n);
            d.setTransformation(shape(0, size * 0.2f));
        });
        there.add(t);
        return t;
    }

    private static Transformation shape(float up, float size) { return new Transformation(new Vector3f(0, up, 0), new Quaternionf(), new Vector3f(size), new Quaternionf()); }

    private void rise(TextDisplay t, float up, float size) {
        glide(t, 2, 4, up * 0.25f, size);
        glide(t, 7, 9, up * 0.8f, size * 0.95f);
        glide(t, 16, 5, up, 0.01f);
        Bukkit.getScheduler().runTaskLater(plugin, () -> { t.remove(); there.remove(t); }, LIFE);
    }

    private void glide(TextDisplay t, int after, int ticks, float up, float size) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!t.isValid()) return;
            t.setInterpolationDelay(0);
            t.setInterpolationDuration(ticks);
            t.setTransformation(shape(up, size));
        }, after);
    }

    public int size() { return there.size(); }

    public void clear() { there.forEach(TextDisplay::remove); there.clear(); waiting.clear(); }
}
