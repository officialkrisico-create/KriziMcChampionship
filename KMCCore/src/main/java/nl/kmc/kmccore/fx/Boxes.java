package nl.kmc.kmccore.fx;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Blocks and items of any size and turn that glide: they hang on one spot and carry their place in their transformation. */
public final class Boxes {

    /** On every display of the effects kit, so they can be found (and counted) again. */
    public static final String TAG = "kmc_fx";

    private Boxes() { }

    /** The concrete in the colour of a team. */
    public static Material concrete(org.bukkit.ChatColor c) {
        return switch (c == null ? org.bukkit.ChatColor.WHITE : c) {
            case RED, DARK_RED -> Material.RED_CONCRETE;
            case GOLD -> Material.ORANGE_CONCRETE;
            case YELLOW -> Material.YELLOW_CONCRETE;
            case GREEN -> Material.LIME_CONCRETE;
            case DARK_GREEN -> Material.GREEN_CONCRETE;
            case AQUA -> Material.LIGHT_BLUE_CONCRETE;
            case DARK_AQUA -> Material.CYAN_CONCRETE;
            case BLUE, DARK_BLUE -> Material.BLUE_CONCRETE;
            case DARK_PURPLE -> Material.PURPLE_CONCRETE;
            case LIGHT_PURPLE -> Material.PINK_CONCRETE;
            case BLACK, DARK_GRAY -> Material.BLACK_CONCRETE;
            case GRAY -> Material.GRAY_CONCRETE;
            default -> Material.WHITE_CONCRETE;
        };
    }

    public static void common(Display d) {
        d.setPersistent(false);
        d.addScoreboardTag(TAG);
        d.setBrightness(new Display.Brightness(15, 15));
        d.setViewRange(2.5f);
        d.setShadowRadius(0f);
    }

    /** A block that starts invisibly small at this spot. */
    public static BlockDisplay block(Location at, Material m) {
        return at.getWorld().spawn(flat(at), BlockDisplay.class, d -> { common(d); d.setBlock(m.createBlockData()); hide(d); });
    }

    public static ItemDisplay item(Location at, Material m) {
        return at.getWorld().spawn(flat(at), ItemDisplay.class, d -> { common(d); d.setItemStack(new ItemStack(m)); hide(d); });
    }

    /** The turn of the place would turn the picture too. */
    private static Location flat(Location at) { Location l = at.clone(); l.setYaw(0); l.setPitch(0); return l; }

    public static void hide(Display d) { d.setInterpolationDuration(0); d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.001f), new Quaternionf())); }

    /** A box of this size with its middle at (x, y, z) from the spot, turned; it glides there in {@code ticks}. */
    /** It stands there, or its chunk is asleep because nobody is near (then it must not be made a second time). */
    public static boolean there(org.bukkit.entity.Entity e) {
        org.bukkit.Location l = e.getLocation();
        return !e.isDead() || !l.getWorld().isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4);
    }

    public static void put(Display d, double x, double y, double z, Quaternionf turn, double sx, double sy, double sz, int ticks) {
        Vector3f move = new Vector3f((float) x, (float) y, (float) z);
        if (d instanceof BlockDisplay) move.sub(turn.transform(new Vector3f((float) sx / 2, (float) sy / 2, (float) sz / 2)));
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(ticks);
        d.setTransformation(new Transformation(move, new Quaternionf(turn), new Vector3f((float) sx, (float) sy, (float) sz), new Quaternionf()));
    }
}
