package nl.kmc.kmccore.arena;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.generator.ChunkGenerator;

import java.util.Random;

/**
 * A generator that makes nothing: every chunk is empty air, with no terrain, caves, structures or decoration (a
 * {@link ChunkGenerator} that generates nothing is exactly a void world). The spawn is fixed so the server never
 * searches for ground that is not there.
 */
public final class VoidGenerator extends ChunkGenerator {

    private final int spawnY;

    public VoidGenerator(int spawnY) { this.spawnY = spawnY; }

    @Override
    public Location getFixedSpawnLocation(World world, Random random) {
        return new Location(world, 0.5, spawnY, 0.5);
    }
}
