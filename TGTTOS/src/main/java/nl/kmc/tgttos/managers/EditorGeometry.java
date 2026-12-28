package nl.kmc.tgttos.managers;

import java.util.ArrayList;
import java.util.List;

/** Pure geometry for the map editor: the finish box as the game sees it, and points along its edges to draw it. */
public final class EditorGeometry {

    private EditorGeometry() { }

    /** The finish region as {minX, minY, minZ, maxX, maxY, maxZ}: the two corners are block coordinates, so the max side is one block further (like Map.isInFinishRegion). */
    public static double[] finishBox(double x1, double y1, double z1, double x2, double y2, double z2) {
        return new double[]{Math.min(x1, x2), Math.min(y1, y2), Math.min(z1, z2),
                Math.max(x1, x2) + 1, Math.max(y1, y2) + 1, Math.max(z1, z2) + 1};
    }

    /** Points {x, y, z} along the 12 edges of a box, about {@code step} blocks apart (the corners are always included, once). */
    public static List<double[]> edgePoints(double[] box, double step) {
        double s = Math.max(0.25, step);
        List<double[]> out = new ArrayList<>();
        double[] xs = {box[0], box[3]}, ys = {box[1], box[4]}, zs = {box[2], box[5]};
        for (double x : xs) for (double y : ys) for (double z : zs) out.add(new double[]{x, y, z});
        // edges along x, y and z (the end points are the corners already added)
        for (double y : ys) for (double z : zs) for (double x = box[0] + s; x < box[3] - 1e-9; x += s) out.add(new double[]{x, y, z});
        for (double x : xs) for (double z : zs) for (double y = box[1] + s; y < box[4] - 1e-9; y += s) out.add(new double[]{x, y, z});
        for (double x : xs) for (double y : ys) for (double z = box[2] + s; z < box[5] - 1e-9; z += s) out.add(new double[]{x, y, z});
        return out;
    }

    /** The one-line state of a map under construction, for the action bar. */
    public static String summary(int spawns, int checkpoints, boolean finish1, boolean finish2, Integer voidY) {
        return "Spawns " + spawns + " | Checkpoints " + checkpoints + " | Finish " + (finish1 ? "1" : "-") + (finish2 ? "2" : "-")
                + " | Void " + (voidY == null ? "uit" : "Y " + voidY);
    }
}
