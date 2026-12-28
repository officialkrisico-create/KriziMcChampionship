package nl.kmc.spleef.managers;

import java.util.ArrayList;
import java.util.List;

/** The special shovels: which blocks go together with the one that is dug. No Bukkit. */
public enum ShovelShape {
    /** The block and the four beside it. */ CROSS,
    /** The block and the two behind it, in the direction the digger looks. */ LINE,
    /** A patch of 3 by 3. */ SQUARE;

    public static ShovelShape parse(String s) {
        for (ShovelShape t : values()) if (t.name().equalsIgnoreCase(s)) return t;
        return null;
    }

    /** The OTHER cells {x, z} that go with (x, z); {@code yaw} is the look direction in Minecraft degrees. */
    public List<int[]> extra(int x, int z, float yaw) {
        List<int[]> out = new ArrayList<>();
        switch (this) {
            case CROSS -> { for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) out.add(new int[]{x + d[0], z + d[1]}); }
            case SQUARE -> { for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (dx != 0 || dz != 0) out.add(new int[]{x + dx, z + dz}); }
            case LINE -> {
                int side = Math.floorMod(Math.round(yaw / 90f), 4);          // 0 = +z, 1 = -x, 2 = -z, 3 = +x
                int dx = side == 1 ? -1 : side == 3 ? 1 : 0, dz = side == 0 ? 1 : side == 2 ? -1 : 0;
                out.add(new int[]{x + dx, z + dz});
                out.add(new int[]{x + 2 * dx, z + 2 * dz});
            }
        }
        return out;
    }
}
