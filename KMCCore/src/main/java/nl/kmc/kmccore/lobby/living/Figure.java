package nl.kmc.kmccore.lobby.living;

import nl.kmc.kmccore.fx.Boxes;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.BlockDisplay;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** A model of {@link Piece}s that stands somewhere, and can turn, rise and grow as one thing. */
public final class Figure {

    /** On everything of the lobby and the opening, so that what is left behind can be found again. */
    public static final String TAG = "kmc_living";

    private final List<Piece> pieces;
    private final List<BlockDisplay> parts = new ArrayList<>();
    private final double size;
    private final float facing;

    /** @param at the middle of the underside; the model looks the way {@code at} looks */
    public Figure(Location at, List<Piece> pieces, Material team, double size) {
        this.pieces = pieces;
        this.size = size;
        this.facing = (float) Math.toRadians(-at.getYaw());
        for (Piece p : pieces) {
            BlockDisplay d = Boxes.block(at, p.in(team));
            d.addScoreboardTag(TAG);
            parts.add(d);
        }
    }

    public int size() { return parts.size(); }

    public boolean alive() { return !parts.isEmpty() && Boxes.there(parts.get(0)); }

    /** The whole thing, turned {@code turn} radians, {@code up} blocks higher and {@code grow} times its size, in {@code ticks}. */
    public void pose(double turn, double up, double grow, int ticks) { for (int i = 0; i < parts.size(); i++) pose(i, turn, up, grow, ticks); }

    /** One piece of it: a model that builds itself piece by piece. */
    public void pose(int i, double turn, double up, double grow, int ticks) {
        Piece p = pieces.get(i);
        double k = size * Math.max(0.001, grow);
        Quaternionf all = new Quaternionf().rotateY(facing + (float) turn);
        Vector3f o = all.transform(new Vector3f((float) (p.x() * k), (float) ((p.y() + p.h() / 2) * k), (float) (p.z() * k)));
        Quaternionf own = new Quaternionf(all).rotateY((float) Math.toRadians(p.ry())).rotateX((float) Math.toRadians(p.rx())).rotateZ((float) Math.toRadians(p.rz()));
        Boxes.put(parts.get(i), o.x, up + o.y, o.z, own, p.w() * k, p.h() * k, p.d() * k, ticks);
    }

    public void remove() { parts.forEach(BlockDisplay::remove); parts.clear(); }
}
