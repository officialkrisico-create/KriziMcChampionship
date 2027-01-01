package nl.kmc.kmccore.presentation.closing;

import nl.kmc.core.Fireworks;
import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.presentation.CeremonyCameras;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * One tower of light per team or player behind the stage. A tower is three displays (body, lamp on top, name), so it costs nothing and
 * grows smoothly. The tower of a player gets his head on top as soon as he has a name.
 */
final class ScoreTowers {

    private static final double LAMP = 0.5;

    /** Who a tower is for. @param head the player whose head goes on top, null for a team */
    record Climber(String id, String name, ChatColor color, int points, UUID head) {

        static Climber of(KMCTeam t) { return new Climber(t.getId(), t.getDisplayName(), t.getColor(), t.getPoints(), null); }

        String label() { return color + "§l" + name; }
    }

    private static final class Tower {
        final Climber who;
        final int place;
        final Location foot;
        BlockDisplay body, lamp;
        TextDisplay name;
        ItemDisplay head;
        double height;

        Tower(Climber who, int place, Location foot) { this.who = who; this.place = place; this.foot = foot; }
    }

    final TowerPlan plan;
    private final Map<String, Tower> towers = new HashMap<>();

    /** @param standings who climbs, the best one first; @param stage looks at the audience */
    ScoreTowers(List<Climber> standings, Location stage, double behind) {
        plan = new TowerPlan(standings.size());
        List<Integer> columns = new ArrayList<>();
        for (int i = 0; i < standings.size(); i++) columns.add(i);
        Collections.shuffle(columns, new Random());                              // the place in the row must not give anything away
        for (int i = 0; i < standings.size(); i++) {
            Location foot = CeremonyCameras.ahead(stage, -behind, plan.side(columns.get(i)));
            foot.setPitch(0);
            Tower t = new Tower(standings.get(i), i + 1, foot);
            spawn(t);
            towers.put(t.who.id(), t);
        }
    }

    private void spawn(Tower t) {
        t.body = block(t.foot, Material.LIGHT_GRAY_CONCRETE);
        t.lamp = block(t.foot, Material.SEA_LANTERN);
        t.name = t.foot.getWorld().spawn(t.foot, TextDisplay.class, d -> {
            base(d);
            d.setBillboard(Display.Billboard.VERTICAL);
            d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            d.setShadowed(true);
            d.setText("§7§l?");
        });
        shape(t, 0.2, 0);
    }

    private static BlockDisplay block(Location at, Material m) {
        return at.getWorld().spawn(at, BlockDisplay.class, d -> { base(d); d.setBlock(m.createBlockData()); });
    }

    static void base(Display d) {
        d.setPersistent(false);
        d.setBrightness(new Display.Brightness(15, 15));                         // it is night, but this has to be seen
        d.setViewRange(4);
    }

    /** Lets a tower grow or shrink to {@code height} in {@code ticks} ticks; the client draws everything in between. */
    private void shape(Tower t, double height, int ticks) {
        t.height = height;
        float w = (float) plan.width(), h = (float) height, l = w * 1.25f;
        set(t.body, new Vector3f(-w / 2, 0, -w / 2), new Vector3f(w, h, w), ticks);
        set(t.lamp, new Vector3f(-l / 2, h, -l / 2), new Vector3f(l, (float) LAMP, l), ticks);
        float size = (float) Math.min(1.9, plan.spacing() * 0.55);
        float on = h + (float) LAMP;
        if (t.head != null) { set(t.head, new Vector3f(0, on + w * 0.5f, 0), new Vector3f(w * 1.9f), ticks); on += w; }
        set(t.name, new Vector3f(0, on + 0.3f, 0), new Vector3f(size), ticks);
    }

    static void set(Display d, Vector3f at, Vector3f size, int ticks) {
        if (!d.isValid()) return;
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(ticks);
        d.setTransformation(new Transformation(at, new Quaternionf(), size, new Quaternionf()));
    }

    /** Everybody starts to climb at once; each tower gets the height and the time it stops at, all with the same speed. */
    void grow() { towers.values().forEach(t -> shape(t, plan.height(t.place), plan.stop(t.place) - TowerPlan.START)); }

    /** The first three have stopped and stay a secret, with a golden edge around them. */
    void mystery() {
        for (Tower t : towers.values()) {
            if (t.place > TowerPlan.MYSTERY || !t.body.isValid()) continue;
            t.body.setBlock(Material.WHITE_CONCRETE.createBlockData());
            t.body.setGlowColorOverride(Color.fromRGB(0xFFC933));
            t.body.setGlowing(true);
            t.name.setText("§6§l?");
        }
    }

    /** The tower gets its colours and its name, and a place on the podium gets its own height too. */
    void reveal(Climber who, boolean fireworks) {
        Tower t = towers.get(who.id());
        if (t == null || !t.body.isValid()) return;
        t.body.setGlowing(false);
        t.body.setBlock(concrete(who.color()).createBlockData());
        t.name.setText((t.place == 1 ? "§6§l★ " : "§f§l" + t.place + ". ") + who.label() + (t.place == 1 ? " §6§l★" : "") + "\n§e" + who.points());
        if (who.head() != null && t.head == null) t.head = head(t.foot, who.head());
        double to = plan.revealed(t.place);
        if (Math.abs(to - t.height) > 0.1) shape(t, to, t.place == 1 ? 50 : 24);
        else if (t.head != null) shape(t, t.height, 0);
        if (fireworks) salute(who.id());
    }

    private static ItemDisplay head(Location at, UUID player) {
        ItemStack it = new ItemStack(Material.PLAYER_HEAD);
        if (it.getItemMeta() instanceof SkullMeta m) { m.setOwningPlayer(Bukkit.getOfflinePlayer(player)); it.setItemMeta(m); }
        Location l = at.clone();
        l.setYaw(at.getYaw() + 180);                                             // a head on display looks backwards
        return l.getWorld().spawn(l, ItemDisplay.class, d -> { base(d); d.setItemStack(it); });
    }

    /** Everything sinks into the ground again. */
    void sink(int ticks) { towers.values().forEach(t -> { t.name.setText(""); shape(t, 0.01, ticks); }); }

    /** One shell in the colour of this tower from its top. */
    void salute(String id) {
        Tower t = towers.get(id);
        if (t != null) Fireworks.shell("peony", t.foot.clone().add(0, t.height + 1, 0), 10, 6, Fireworks.hex(List.of(t.who.color())) + ",white");
    }

    void remove() {
        for (Tower t : towers.values()) { t.body.remove(); t.lamp.remove(); t.name.remove(); if (t.head != null) t.head.remove(); }
        towers.clear();
    }

    static Material concrete(ChatColor c) {
        return switch (c == null ? ChatColor.WHITE : c) {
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
}
