package nl.kmc.kmccore.fx;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.BlockDisplay;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;

/** A flat picture of a floor in as few pieces as possible, which can be turned round its middle or hung somewhere else. */
public final class Sheet {

    private final List<FxMath.Slab> slabs;
    private final List<BlockDisplay> parts = new ArrayList<>();
    private final double wide, deep, thick;

    /** {@code middle}: the middle of the underside; {@code wide} by {@code deep} is the size of the grid the slabs come from. */
    public Sheet(Location middle, List<FxMath.Slab> slabs, IntFunction<Material> what, double wide, double deep, double thick) {
        this.slabs = slabs; this.wide = wide; this.deep = deep; this.thick = thick;
        for (FxMath.Slab s : slabs) parts.add(Boxes.block(middle, what.apply(s.what())));
    }

    /** Glides to this turn (radians) and this height above the middle it was made at. */
    public void show(double angle, double up, int ticks) {
        Quaternionf q = new Quaternionf().rotateY((float) angle);
        double c = Math.cos(angle), n = Math.sin(angle);
        for (int i = 0; i < parts.size(); i++) {
            var s = slabs.get(i);
            double x = s.x() + s.w() / 2.0 - wide / 2, z = s.z() + s.d() / 2.0 - deep / 2;
            Boxes.put(parts.get(i), x * c + z * n, up + thick / 2, z * c - x * n, q, s.w(), thick, s.d(), ticks);
        }
    }

    public int size() { return parts.size(); }

    public void remove() { parts.forEach(BlockDisplay::remove); parts.clear(); }
}
