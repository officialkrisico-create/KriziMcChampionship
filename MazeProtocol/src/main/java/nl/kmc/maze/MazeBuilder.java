package nl.kmc.maze;

import nl.kmc.game.api.arcade.TemporaryBlocks;
import nl.kmc.maze.MazeLayout.Cell;
import nl.kmc.maze.MazeLayout.Dir;
import nl.kmc.maze.MazeLayout.Edge;
import nl.kmc.maze.MazeLayout.Gate;
import nl.kmc.maze.MazeLayout.GateType;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Turns a {@link MazeLayout} into blocks inside a team's plot. The plot is first filled solid and the maze is
 * carved out of it: each cell is a 3 x 3 x 3 room, walls are one block thick, a floor is 4 blocks high (the slab
 * between two floors is the ceiling of the lower and the floor of the upper). Every change goes through
 * {@link TemporaryBlocks}, so the plot is restored exactly when the game ends.
 */
final class MazeBuilder {

    static final int PITCH = 4;
    static final int FLOOR_H = 4;

    private MazeBuilder() { }

    /** A team's plot: its minimum corner at the level of the bottom floor slab. */
    record Plot(World world, int ox, int oy, int oz) {
        int sizeX(MazeLayout m) { return m.w * PITCH + 1; }
        int sizeZ(MazeLayout m) { return m.d * PITCH + 1; }
        int sizeY(MazeLayout m) { return m.floors * FLOOR_H + 1; }
        int baseY(int f) { return oy + f * FLOOR_H; }
        int cellX(int x) { return ox + x * PITCH + 2; }
        int cellZ(int z) { return oz + z * PITCH + 2; }

        /** Where a player stands in the middle of a cell. */
        Location stand(Cell c) { return new Location(world, cellX(c.x()) + 0.5, baseY(c.f()) + 1, cellZ(c.z()) + 0.5); }

        boolean contains(Location l, MazeLayout m) {
            return l.getWorld() == world && l.getX() >= ox && l.getX() < ox + sizeX(m) && l.getY() >= oy && l.getY() < oy + sizeY(m) + 2
                    && l.getZ() >= oz && l.getZ() < oz + sizeZ(m);
        }

        /** The cell a location is in, or null outside the maze. */
        Cell cellAt(Location l, MazeLayout m) {
            if (!contains(l, m)) return null;
            int x = Math.floorDiv((int) Math.floor(l.getX()) - ox, PITCH), z = Math.floorDiv((int) Math.floor(l.getZ()) - oz, PITCH);
            int f = Math.floorDiv((int) Math.floor(l.getY()) - oy, FLOOR_H);
            x = Math.min(x, m.w - 1); z = Math.min(z, m.d - 1); f = Math.min(f, m.floors - 1);
            return m.inside(f, x, z) ? new Cell(f, x, z) : null;
        }

        Block block(int x, int y, int z) { return world.getBlockAt(x, y, z); }
    }

    /** The 3 x 3 blocks of the passage between two neighbouring cells. */
    static List<Block> opening(Plot pl, Cell a, Cell b) {
        List<Block> out = new ArrayList<>(9);
        int y0 = pl.baseY(a.f()) + 1;
        if (a.z() == b.z()) {
            int x = pl.ox() + Math.max(a.x(), b.x()) * PITCH, z0 = pl.oz() + a.z() * PITCH + 1;
            for (int dz = 0; dz < 3; dz++) for (int dy = 0; dy < 3; dy++) out.add(pl.block(x, y0 + dy, z0 + dz));
        } else {
            int z = pl.oz() + Math.max(a.z(), b.z()) * PITCH, x0 = pl.ox() + a.x() * PITCH + 1;
            for (int dx = 0; dx < 3; dx++) for (int dy = 0; dy < 3; dy++) out.add(pl.block(x0 + dx, y0 + dy, z));
        }
        return out;
    }

    static Material plugMaterial(GateType t) {
        return switch (t) {
            case KEY -> Material.RED_STAINED_GLASS;
            case CODE -> Material.PURPLE_STAINED_GLASS;
            case SWITCHES -> Material.CYAN_STAINED_GLASS;
            case PLATES -> Material.LIME_STAINED_GLASS;
            case POWER -> Material.YELLOW_STAINED_GLASS;
            case TIMED -> Material.ORANGE_STAINED_GLASS;
            case BRIDGE -> Material.BLUE_STAINED_GLASS;
        };
    }

    /** What the builder placed that the game needs to know about. */
    record Built(Map<Integer, List<Block>> gatePlugs, Map<Cell, List<Block>> secretPlugs) { }

    static Built build(TemporaryBlocks tb, Plot pl, MazeLayout m) {
        int sx = pl.sizeX(m), sy = pl.sizeY(m), sz = pl.sizeZ(m);
        for (int x = 0; x < sx; x++)
            for (int y = 0; y < sy; y++)
                for (int z = 0; z < sz; z++) tb.set(pl.block(pl.ox() + x, pl.oy() + y, pl.oz() + z), Material.STONE_BRICKS);

        // rooms
        for (int f = 0; f < m.floors; f++)
            for (int x = 0; x < m.w; x++)
                for (int z = 0; z < m.d; z++)
                    for (int dx = 1; dx <= 3; dx++) for (int dz = 1; dz <= 3; dz++) for (int dy = 1; dy <= 3; dy++)
                        tb.set(pl.block(pl.ox() + x * PITCH + dx, pl.baseY(f) + dy, pl.oz() + z * PITCH + dz), Material.AIR);

        Set<Edge> gateEdges = new HashSet<>();
        for (Gate g : m.gates) gateEdges.add(g.edge);
        Map<Cell, List<Block>> secretPlugs = new HashMap<>();

        // passages (not the gates, not the secret walls)
        for (int f = 0; f < m.floors; f++)
            for (int x = 0; x < m.w; x++)
                for (int z = 0; z < m.d; z++) {
                    Cell c = new Cell(f, x, z);
                    for (Dir d : new Dir[]{Dir.E, Dir.S}) {
                        if (!m.open(c, d)) continue;
                        Cell n = c.step(d);
                        if (m.isSecretRoom(c) || m.isSecretRoom(n) || gateEdges.contains(Edge.of(c, n))) continue;
                        for (Block b : opening(pl, c, n)) tb.set(b, Material.AIR);
                    }
                }
        for (var en : m.secret.entrySet()) {
            Cell room = en.getKey();
            List<Block> plug = opening(pl, room, room.step(en.getValue()));
            for (Block b : plug) tb.set(b, Material.CRACKED_STONE_BRICKS);
            secretPlugs.put(room, plug);
        }

        // gates
        Map<Integer, List<Block>> plugs = new HashMap<>();
        for (Gate g : m.gates) {
            List<Block> blocks = opening(pl, g.edge.a(), g.edge.b());
            for (Block b : blocks) tb.set(b, plugMaterial(g.type));
            plugs.put(g.index, blocks);
        }

        // lights in the ceiling of every room, then the markers on the floors
        for (int f = 0; f < m.floors; f++)
            for (int x = 0; x < m.w; x++)
                for (int z = 0; z < m.d; z++) tb.set(pl.block(pl.cellX(x), pl.baseY(f) + FLOOR_H, pl.cellZ(z)), Material.SEA_LANTERN);
        tb.set(pl.block(pl.cellX(m.start.x()), pl.baseY(m.start.f()), pl.cellZ(m.start.z())), Material.LIME_CONCRETE);
        tb.set(pl.block(pl.cellX(m.exit.x()), pl.baseY(m.exit.f()), pl.cellZ(m.exit.z())), Material.GOLD_BLOCK);
        for (int[] l : m.lifts) {
            tb.set(pl.block(pl.cellX(l[1]), pl.baseY(l[0]), pl.cellZ(l[2])), Material.LIGHT_BLUE_GLAZED_TERRACOTTA);
            tb.set(pl.block(pl.cellX(l[1]), pl.baseY(l[0] + 1), pl.cellZ(l[2])), Material.LIGHT_BLUE_GLAZED_TERRACOTTA);
        }
        return new Built(plugs, secretPlugs);
    }
}
