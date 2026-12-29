package nl.kmc.game.api;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.type.Leaves;

import java.util.Random;

import static nl.kmc.game.api.TestArenaKit.fill;

/** Things that make a generated arena look like a place: islands, trees, lamps, gates. The same seed always gives the same arena. */
public final class Scenery {

    private final World w;
    private final Random rnd;

    public Scenery(World w, long seed) { this.w = w; this.rnd = new Random(seed); }

    /** A round floating island: rough edge, and it gets thinner and rougher towards the bottom. */
    public void isle(int cx, int cy, int cz, int r, Material[] top, Material[] under) {
        double p1 = rnd.nextDouble() * 6, p2 = rnd.nextDouble() * 6;
        for (int a = -r - 2; a <= r + 2; a++) for (int b = -r - 2; b <= r + 2; b++) {
            double ang = Math.atan2(b, a), edge = r + 0.7 * Math.sin(3 * ang + p1) + 0.5 * Math.sin(5 * ang + p2), d = Math.sqrt(a * a + b * b) / edge;
            if (d > 1) continue;
            w.getBlockAt(cx + a, cy, cz + b).setType(top[rnd.nextInt(top.length)], false);
            int deep = (int) Math.round((1 - d * d) * r * 1.1 + rnd.nextDouble() * 2);
            for (int h = 1; h <= deep; h++) w.getBlockAt(cx + a, cy - h, cz + b).setType(under[Math.min(under.length - 1, (h - 1 + rnd.nextInt(2)) / 3)], false);
        }
    }

    public void tree(int x, int y, int z, Material log, Material leaves) {
        int h = 4 + rnd.nextInt(2);
        Leaves data = (Leaves) leaves.createBlockData();
        data.setPersistent(true);
        for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) for (int c = h - 2; c <= h + 1; c++)
            if (a * a + b * b + (c - h + 1) * (c - h + 1) * 1.5 <= 6.5) w.getBlockAt(x + a, y + c, z + b).setBlockData(data, false);
        fill(w, x, y, z, x, y + h - 1, z, log);
    }

    public void lamp(int x, int y, int z, Material fence, Material light) {
        fill(w, x, y, z, x, y + 2, z, fence);
        w.getBlockAt(x, y + 3, z).setType(light, false);
    }

    /** Two posts and a beam across a track that runs along x. */
    public void gate(int x, int y, int z, int half, int high, Material m) {
        for (int s = -1; s <= 1; s += 2) fill(w, x, y, z + s * half, x, y + high - 1, z + s * half, m);
        fill(w, x, y + high - 1, z - half, x, y + high - 1, z + half, m);
    }
}
