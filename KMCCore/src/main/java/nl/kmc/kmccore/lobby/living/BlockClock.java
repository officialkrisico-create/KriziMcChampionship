package nl.kmc.kmccore.lobby.living;

import nl.kmc.kmccore.fx.Boxes;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.BlockDisplay;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;

/** A clock of blocks that counts down to the next game: every block that has to change spins round. */
public final class BlockClock {

    static final int COLUMNS = 17, ROWS = 5;
    private static final double CELL = 0.8;

    private final Location at;
    private final float facing;
    private final BlockDisplay[][] cells = new BlockDisplay[COLUMNS][ROWS];
    private final BlockDisplay board, frame;
    private Set<Pixels.Cell> lit = Set.of();
    private String shown = "";
    private Material color;

    /** @param at the middle of the underside of the board, looking at the players */
    public BlockClock(Location at) {
        this.at = at.clone();
        facing = (float) Math.toRadians(-at.getYaw());
        frame = box(Material.GOLD_BLOCK, 0, ROWS * CELL / 2 + 0.5, -0.35, COLUMNS * CELL + 1.6, ROWS * CELL + 1.6, 0.3);
        board = box(Material.BLACK_CONCRETE, 0, ROWS * CELL / 2 + 0.5, -0.2, COLUMNS * CELL + 1, ROWS * CELL + 1, 0.35);
        for (int x = 0; x < COLUMNS; x++) for (int y = 0; y < ROWS; y++) { cells[x][y] = box(Material.YELLOW_CONCRETE, 0, 0, 0, 0.001, 0.001, 0.001); }
    }

    private BlockDisplay box(Material m, double x, double y, double z, double w, double h, double d) {
        BlockDisplay b = Boxes.block(at, m);
        b.addScoreboardTag(Figure.TAG);
        put(b, x, y, z, 0, w, h, d, 0);
        return b;
    }

    private void put(BlockDisplay b, double x, double y, double z, double spin, double w, double h, double d, int ticks) {
        Quaternionf q = new Quaternionf().rotateY(facing);
        Vector3f o = q.transform(new Vector3f((float) x, (float) y, (float) z));
        Boxes.put(b, o.x, o.y, o.z, q.rotateX((float) spin), w, h, d, ticks);
    }

    public boolean alive() { return Boxes.there(board); }

    static String time(int seconds) { return String.format("%02d:%02d", Math.min(99, seconds / 60), seconds % 60); }

    /** Which cells burn for this text, in the middle of the board. */
    static Set<Pixels.Cell> cells(String text) {
        int from = (COLUMNS - Pixels.width(text)) / 2;
        Set<Pixels.Cell> out = new HashSet<>();
        for (Pixels.Cell c : Pixels.cells(text)) if (c.x() + from >= 0 && c.x() + from < COLUMNS) out.add(new Pixels.Cell(c.x() + from, c.y()));
        return out;
    }

    /** @param seconds until the next game, or below 0 when nothing is coming */
    public void show(int seconds) {
        String text = seconds < 0 ? "KMC" : time(seconds);
        if (text.equals(shown)) return;
        shown = text;
        Material m = seconds < 0 ? Material.GOLD_BLOCK : seconds <= 10 ? Material.RED_CONCRETE : seconds <= 30 ? Material.ORANGE_CONCRETE : Material.YELLOW_CONCRETE;
        Set<Pixels.Cell> now = cells(text);
        for (int x = 0; x < COLUMNS; x++) for (int y = 0; y < ROWS; y++) {
            Pixels.Cell c = new Pixels.Cell(x, y);
            boolean was = lit.contains(c), is = now.contains(c);
            if (is && m != color || is && !was) cells[x][y].setBlock(m.createBlockData());
            if (was == is) continue;
            double s = is ? CELL * 0.86 : 0.001;
            put(cells[x][y], (x - (COLUMNS - 1) / 2.0) * CELL, (ROWS - 1 - y + 0.5) * CELL + 0.5, 0.15, is ? Math.PI : 0, s, s, is ? 0.45 : 0.001, 6);
        }
        lit = now;
        color = m;
        if (seconds >= 0 && seconds <= 10) at.getWorld().playSound(at, Sound.BLOCK_NOTE_BLOCK_HAT, 2f, 1.2f);
    }

    public int size() { return COLUMNS * ROWS + 2; }

    public void remove() { board.remove(); frame.remove(); for (BlockDisplay[] row : cells) for (BlockDisplay d : row) d.remove(); }
}
