package nl.kmc.blockball;

import nl.kmc.kmccore.fx.Boxes;
import org.bukkit.*;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;
import java.util.function.Function;

/** The front page that spins onto the field after a match; everybody reads it in his own language. */
final class Newspaper {

    private static final int SPIN = 24, STAY = 110;
    private final List<TextDisplay> pages = new ArrayList<>();
    private int age;

    Newspaper(JavaPlugin plugin, Location at, Collection<Player> readers, Function<Player, String> text) {
        Map<String, TextDisplay> by = new HashMap<>();
        for (Player p : readers) {
            TextDisplay d = by.computeIfAbsent(text.apply(p), s -> at.getWorld().spawn(at, TextDisplay.class, t -> {
                Boxes.common(t);
                t.setVisibleByDefault(false);
                t.setText(s);
                t.setLineWidth(150);
                t.setBackgroundColor(Color.fromARGB(255, 240, 234, 214));
                t.setBillboard(Display.Billboard.VERTICAL);
                t.setShadowed(false);
            }));
            p.showEntity(plugin, d);
        }
        pages.addAll(by.values());
        at.getWorld().playSound(at, Sound.ITEM_BOOK_PAGE_TURN, 2f, 0.7f);
        pose(0);
    }

    /** @return false when it is over */
    boolean tick() {
        age += 2;
        if (age <= SPIN || age > SPIN + STAY) pose(2);
        if (age == SPIN) for (TextDisplay d : pages) { d.getWorld().playSound(d.getLocation(), Sound.ENTITY_GENERIC_BIG_FALL, 1f, 1.2f); break; }
        if (age > SPIN + STAY + 14) { remove(); return false; }
        return true;
    }

    private void pose(int ticks) {
        double t = age <= SPIN ? age / (double) SPIN : 1, out = Math.max(0, age - SPIN - STAY) / 12.0;
        float s = (float) Math.max(0.01, (0.15 + 1.45 * t) * (1 - Math.min(1, out)));
        for (TextDisplay d : pages) {
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(ticks);
            d.setTransformation(new Transformation(new Vector3f(0, (float) ((1 - t) * 3), 0), new Quaternionf().rotateZ((float) ((1 - t) * Math.PI * 6 - 0.05)), new Vector3f(s), new Quaternionf()));
        }
    }

    void remove() { pages.forEach(TextDisplay::remove); pages.clear(); }
}
