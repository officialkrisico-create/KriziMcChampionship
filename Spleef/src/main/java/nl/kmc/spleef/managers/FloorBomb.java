package nl.kmc.spleef.managers;

import java.util.ArrayList;
import java.util.List;

/** The floor bomb: which cells of the floor it takes away. Pure geometry, no Minecraft types. */
public final class FloorBomb {

    private FloorBomb() { }

    /** The cells {x, z} of a square patch with the given radius around (cx, cz): radius 1 = 3x3. */
    public static List<int[]> cells(int cx, int cz, int radius) {
        int r = Math.max(0, Math.min(radius, 5));
        List<int[]> out = new ArrayList<>();
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) out.add(new int[]{cx + dx, cz + dz});
        return out;
    }

    /** True when the cell's block is far enough from the thrower ({@code safe} blocks, measured from the cell centre), so a bomb never drops the thrower. */
    public static boolean spares(int cellX, int cellZ, double playerX, double playerZ, double safe) {
        double dx = cellX + 0.5 - playerX, dz = cellZ + 0.5 - playerZ;
        return dx * dx + dz * dz < safe * safe;
    }
}
