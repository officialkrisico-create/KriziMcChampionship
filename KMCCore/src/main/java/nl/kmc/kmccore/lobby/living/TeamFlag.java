package nl.kmc.kmccore.lobby.living;

import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.fx.Boxes;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.BlockDisplay;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** A big flag of loose blocks that waves on a pole: the colour of the team with its logo (its first letter until it drew one). It can be hoisted. */
public final class TeamFlag {

    static final int WIDE = 9, TALL = 5;
    private static final double CELL = 0.62, GAP = 0.06;
    /** Ticks between two positions of the cloth. */
    public static final int STEP = 4;

    /** A vertical run of cells of one colour: {@code from} the top row; no colour = the colour of the team. */
    record Run(int column, int from, int cells, org.bukkit.DyeColor colour) { }

    private final Location foot;
    private final float facing;
    private final List<Run> runs;
    private final List<BlockDisplay> cloth = new ArrayList<>();
    private final BlockDisplay pole, knob;
    private double pole0 = -1, high, want;

    public TeamFlag(Location foot, KMCTeam team, double height) {
        this.foot = foot.clone();
        this.facing = (float) Math.toRadians(-foot.getYaw());
        this.high = this.want = height;
        Material color = Boxes.concrete(team.getColor());
        runs = runs(nl.kmc.kmccore.KMCCore.getInstance().getTeamLogos().of(team));
        pole = tagged(Boxes.block(foot, Material.STRIPPED_SPRUCE_LOG));
        knob = tagged(Boxes.block(foot, Material.GOLD_BLOCK));
        for (Run r : runs) cloth.add(tagged(Boxes.block(foot, r.colour == null ? color : Material.valueOf(r.colour.name() + "_CONCRETE"))));
    }

    private static BlockDisplay tagged(BlockDisplay d) { d.addScoreboardTag(Figure.TAG); return d; }

    /** The cloth in as few blocks as possible: cells under each other of one colour are one block. The logo is in the middle. */
    static List<Run> runs(nl.kmc.kmccore.style.Logo logo) {
        List<Run> out = new ArrayList<>();
        int edge = (WIDE - nl.kmc.kmccore.style.Logo.WIDE) / 2;
        for (int x = 0; x < WIDE; x++) for (int y = 0; y < TALL; ) {
            var c = colour(logo, x - edge, y);
            int n = 1;
            while (y + n < TALL && colour(logo, x - edge, y + n) == c) n++;
            out.add(new Run(x, y, n, c));
            y += n;
        }
        return out;
    }

    private static org.bukkit.DyeColor colour(nl.kmc.kmccore.style.Logo logo, int x, int y) { return x < 0 || x >= nl.kmc.kmccore.style.Logo.WIDE ? null : logo.at(x, y); }

    public boolean alive() { return Boxes.there(pole); }

    public double height() { return want; }

    /** The flag goes there by itself, a little every step. */
    public void hoist(double height) { want = height; }

    /** At once, for instance at the foot of the pole before it is hoisted. */
    public void at(double height) { high = want = height; }

    /** Call every {@link #STEP} ticks. {@code poleHeight} is how long the pole is (0 = as long as the flag hangs high). */
    public void wave(int tick, double poleHeight) {
        high += Math.max(-0.12, Math.min(0.12, want - high));
        double top = Math.max(poleHeight, high);
        if (Math.abs(top - pole0) > 0.001) {
            pole0 = top;
            Boxes.put(pole, 0, top / 2, 0, new Quaternionf(), 0.28, top, 0.28, STEP);
            Boxes.put(knob, 0, top + 0.15, 0, new Quaternionf().rotateY(0.78f), 0.45, 0.45, 0.45, STEP);
        }
        Quaternionf q = new Quaternionf().rotateY(facing);
        for (int i = 0; i < runs.size(); i++) {
            Run r = runs.get(i);
            double far = r.column + 1, t = tick * 0.19 - r.column * 0.75, side = Math.sin(t) * 0.07 * far, slope = Math.cos(t) * 0.07 * far * 0.75 / CELL + Math.sin(t) * 0.07 / CELL;
            double sag = 0.012 * far * far * CELL, h = r.cells * CELL - GAP;
            Vector3f at = q.transform(new Vector3f((float) ((r.column + 0.5) * CELL + 0.16), 0, (float) side));
            Boxes.put(cloth.get(i), at.x, high - 0.1 - sag - r.from * CELL - h / 2, at.z, new Quaternionf(q).rotateY((float) Math.atan(slope)), CELL - GAP, h, 0.14, STEP);
        }
    }

    public Location foot() { return foot.clone(); }

    public int size() { return cloth.size() + 2; }

    public void remove() { pole.remove(); knob.remove(); cloth.forEach(BlockDisplay::remove); cloth.clear(); }
}
