package nl.kmc.core;

import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.Location;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Fireworks for whoever wants them, without depending on the plugin that draws them. PyroEngine registers itself here;
 * as long as it does not, every call does nothing and the event goes on without fireworks.
 */
public final class Fireworks {

    /** What PyroEngine offers. */
    public interface Engine {
        /** Names of the shows that can be played. */
        List<String> shows();

        /**
         * Plays a show. The direction of {@code middle} is where the audience is.
         *
         * @param colors the colours behind the palette "teams" in the show, "" for the normal ones
         * @return stops the show, or null when there is no such show
         */
        Runnable show(String name, Location middle, String colors);

        /** One shell that goes up from {@code from} and opens {@code height} blocks higher. */
        void shell(String effect, Location from, double height, double size, String colors);
    }

    private static volatile Engine engine;

    private Fireworks() { }

    /** Called by PyroEngine when it starts (and with null when it stops). */
    public static void use(Engine e) { engine = e; }

    public static boolean available() { return engine != null; }

    public static List<String> shows() { return engine == null ? List.of() : engine.shows(); }

    public static Runnable show(String name, Location middle, String colors) {
        return engine == null || middle == null || middle.getWorld() == null ? null : engine.show(name, middle, colors);
    }

    public static void shell(String effect, Location from, double height, double size, String colors) {
        if (engine != null && from != null && from.getWorld() != null) engine.shell(effect, from, height, size, colors);
    }

    /** A colour the way the engine writes it: #rrggbb. */
    public static String hex(Color c) { return String.format("#%06x", c.asRGB()); }

    /** Several team colours after each other; "" when there are none. Black and dark grey do not light up and become white. */
    public static String hex(Collection<ChatColor> colors) {
        return colors.stream().map(c -> {
            java.awt.Color a = c == null || !c.isColor() ? null : c.asBungee().getColor();
            int rgb = a == null ? 0xFFFFFF : a.getRGB() & 0xFFFFFF;
            return String.format("#%06x", rgb == 0 || rgb == 0x555555 ? 0xFFFFFF : rgb);
        }).distinct().collect(Collectors.joining(","));
    }
}
