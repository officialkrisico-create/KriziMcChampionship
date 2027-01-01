package nl.kmc.kmccore.show;

import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.fx.FxMath;
import nl.kmc.kmccore.lobby.living.Figure;
import nl.kmc.kmccore.lobby.living.Miniatures;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** The next game as a film poster as high as a house: a board that turns over piece by piece, the game itself on a shelf in front, and lamps around it. */
public final class GamePoster {

    static final int WIDE = 9, TALL = 13, BAND = 4;
    private static final double CELL = 0.56, STEP = 2;

    /** The words on it, per player. */
    public record Words(Function<Player, String> top, Function<Player, String> title, Function<Player, String> line, Function<Player, String> fact) { }

    private final Location foot;
    private final float facing;
    private final List<FxMath.Slab> slabs;
    private final List<BlockDisplay> board = new ArrayList<>(), lamps = new ArrayList<>();
    private final List<TextDisplay> texts = new ArrayList<>();
    private final BlockDisplay back, shelf;
    private final Figure model;
    private final org.bukkit.plugin.Plugin plugin;
    private final Words words;
    private int age;

    /** @param foot the middle of the underside; the poster looks the way {@code foot} looks */
    public GamePoster(org.bukkit.plugin.Plugin plugin, Location foot, GameStyle style, Words words) {
        this.plugin = plugin;
        this.words = words;
        this.foot = foot.clone();
        this.foot.setPitch(0);
        this.facing = (float) Math.toRadians(-foot.getYaw());
        Material[] m = {style.dark(), style.main(), style.light(), Material.BLACK_CONCRETE};
        slabs = FxMath.merge(grid(style));
        back = tag(Boxes.block(foot, Material.POLISHED_BLACKSTONE));
        shelf = tag(Boxes.block(foot, Material.GOLD_BLOCK));
        for (FxMath.Slab s : slabs) board.add(tag(Boxes.block(foot, m[s.what()])));
        for (int i = 0; i < lampCount(); i++) lamps.add(tag(Boxes.block(foot, Material.SHROOMLIGHT)));
        model = new Figure(at(0, (BAND + 1.3) * CELL, 1.1), Miniatures.of(style.game()), style.light(), 1);
    }

    private static BlockDisplay tag(BlockDisplay d) { d.addScoreboardTag(Figure.TAG); return d; }

    /** The picture, [x][y from below]; 3 is the black band for the words. */
    static int[][] grid(GameStyle style) {
        int[][] g = new int[WIDE][TALL];
        for (int x = 0; x < WIDE; x++) for (int y = 0; y < TALL; y++) g[x][y] = y < BAND || y == TALL - 1 ? 3 : style.cell(x, y, (WIDE - 1) / 2.0, BAND + 4);
        return g;
    }

    private static int lampCount() { return 2 * (WIDE / 2 + 1) + 2 * (TALL / 2); }

    private Location at(double side, double up, double front) {
        Vector3f v = new Quaternionf().rotateY(facing).transform(new Vector3f((float) side, (float) up, (float) front));
        Location l = foot.clone().add(v.x, v.y, v.z);
        l.setYaw(foot.getYaw());
        return l;
    }

    private void put(Display d, double side, double up, double front, double w, double h, double deep, double turn, int ticks) {
        Quaternionf all = new Quaternionf().rotateY(facing);
        Vector3f v = all.transform(new Vector3f((float) side, (float) up, (float) front));
        Boxes.put(d, v.x, v.y, v.z, all.rotateY((float) turn), w, h, deep, ticks);
    }

    private TextDisplay text(double up, double size, Player p, String s) {
        TextDisplay t = foot.getWorld().spawn(at(0, up, 0.32), TextDisplay.class, d -> {
            Boxes.common(d);
            d.addScoreboardTag(Figure.TAG);
            d.setVisibleByDefault(false);
            d.setBillboard(Display.Billboard.FIXED);
            d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            d.setLineWidth((int) (WIDE * CELL / size * 40) - 4);
            d.setText(s);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f((float) size), new Quaternionf()));
        });
        p.showEntity(plugin, t);
        texts.add(t);
        return t;
    }

    /** Call every two ticks. */
    public void tick() {
        {
            if (age == 2) {
                put(back, 0, TALL * CELL / 2, -0.12, WIDE * CELL + 0.5, TALL * CELL + 0.5, 0.16, 0, 10);
                foot.getWorld().playSound(foot, Sound.BLOCK_PISTON_EXTEND, 1.6f, 0.6f);
            }
            // the board turns over, a wave from the bottom left to the top right
            for (int i = 0; i < slabs.size(); i++) {
                FxMath.Slab s = slabs.get(i);
                int start = 12 + (s.x() + s.z()) * 2 / 2 * 2, t = age - start;
                double x = (s.x() + s.w() / 2.0 - WIDE / 2.0) * CELL, y = (s.z() + s.d() / 2.0) * CELL;
                if (t == 0) put(board.get(i), x, y, 0, 0.05, s.d() * CELL, 0.05, Math.PI / 2, 0);
                if (t == 2) put(board.get(i), x, y, 0, s.w() * CELL, s.d() * CELL, 0.12, 0, 10);
                if (t == 2 && i % 4 == 0) foot.getWorld().playSound(foot, Sound.BLOCK_WOODEN_TRAPDOOR_CLOSE, 0.7f, 0.9f + s.z() * 0.06f);
            }
            if (age == 44) put(shelf, 0, (BAND + 1.2) * CELL, 0.95, 2.6, 0.12, 2, 0, 8);
            if (age == 50) { model.pose(0, 0, 0.05, 0); foot.getWorld().playSound(foot, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 0.7f); }
            if (age == 52) model.pose(Math.PI * 1.9, 0, 1.15, 12);
            if (age == 64) model.pose(Math.PI * 2, 0, 1, 6);
            if (age > 72 && age % 20 == 0) model.pose(Math.sin(age * 0.02) * 0.5, 0.05 + 0.05 * Math.sin(age * 0.05), 1, 20);
            if (age == 56) words();
            if (age >= 40 && age % 8 == 0) lamps();
        }
        age += (int) STEP;
    }

    private void words() {
        for (Player p : foot.getWorld().getPlayers()) {
            text((TALL - 0.93) * CELL, 1.25, p, words.top.apply(p));
            String title = words.title.apply(p);
            double size = Math.min(3.1, 30.0 / Math.max(6, org.bukkit.ChatColor.stripColor(title).length()));
            text(2.55 * CELL, size, p, title);
            text(1.72 * CELL, 0.95, p, words.line.apply(p));
            String fact = words.fact.apply(p);
            if (fact != null && !fact.isBlank()) text(0.35 * CELL, 0.9, p, fact);
        }
        foot.getWorld().playSound(foot, Sound.BLOCK_ANVIL_LAND, 0.35f, 1.5f);
    }

    /** The lamps run around the board: the even and the odd ones in turn. */
    private void lamps() {
        int i = 0;
        double w = WIDE * CELL / 2 + 0.25, h = TALL * CELL;
        boolean odd = age / 8 % 2 == 0;
        for (int k = 0; k <= WIDE / 2; k++) for (int s = 0; s < 2; s++) lamp(i++, (k * 2 - WIDE / 2.0 + 0.5) * CELL, s == 0 ? -0.25 : h + 0.25, odd == (k % 2 == 0));
        for (int k = 0; k < TALL / 2; k++) for (int s = 0; s < 2; s++) lamp(i++, s == 0 ? -w : w, (k * 2 + 1.5) * CELL, odd == (k % 2 == 1));
    }

    private void lamp(int i, double x, double y, boolean on) {
        lamps.get(i).setBlock((on ? Material.SHROOMLIGHT : Material.GRAY_CONCRETE).createBlockData());
        if (age < 50) put(lamps.get(i), x, y, 0.05, 0.3, 0.3, 0.3, 0, 4);
    }

    public int size() { return board.size() + lamps.size() + texts.size() + model.size() + 2; }

    public void remove() {
        board.forEach(BlockDisplay::remove);
        lamps.forEach(BlockDisplay::remove);
        texts.forEach(TextDisplay::remove);
        back.remove();
        shelf.remove();
        model.remove();
    }
}
