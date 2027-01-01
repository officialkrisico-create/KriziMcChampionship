package nl.kmc.bingo.lands;

import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.block.Biome;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Turns the drawing of a {@link LandMap} into chunks, with a calm sea all around it. */
public final class LandsWorld extends ChunkGenerator {

    public final LandMap map;
    private final Map<String, BlockData> data = new ConcurrentHashMap<>();

    public LandsWorld(LandMap map) { this.map = map; }

    public BlockData block(String spec) { return data.computeIfAbsent(spec, Bukkit::createBlockData); }

    @Override
    public void generateNoise(WorldInfo info, Random random, int chunkX, int chunkZ, ChunkData chunk) {
        BlockData bedrock = block("bedrock"), sand = block("sand"), water = block("water");
        for (int i = 0; i < 16; i++) for (int k = 0; k < 16; k++) {
            int x = chunkX * 16 + i, z = chunkZ * 16 + k;
            if (LandMap.squareAt(x, z) < 0) {
                int out = Math.max(Math.abs(x), Math.abs(z)) - Canvas.HALF, bottom = Math.max(LandMap.GROUND - 10, LandMap.GROUND - 1 - out / 2);
                chunk.setBlock(i, Canvas.MIN_Y, k, bedrock);
                for (int y = Canvas.MIN_Y + 1; y < LandMap.GROUND; y++) chunk.setBlock(i, y, k, y <= bottom ? sand : water);
                continue;
            }
            for (int y = Canvas.MIN_Y; y < Canvas.MAX_Y; y++) if (!map.world.empty(x, y, z)) chunk.setBlock(i, y, k, block(map.world.get(x, y, z)));
        }
    }

    @Override public int getBaseHeight(WorldInfo info, Random random, int x, int z, HeightMap map) { return LandMap.GROUND; }

    static Biome biome(String name) { return Registry.BIOME.getOrThrow(NamespacedKey.minecraft(name)); }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo info) {
        Map<String, Biome> known = new HashMap<>();
        for (Land l : Land.values()) known.put(l.biome, biome(l.biome));
        known.put("ocean", biome("ocean"));
        return new BiomeProvider() {
            @Override public Biome getBiome(WorldInfo w, int x, int y, int z) { int s = LandMap.squareAt(x, z); return known.get(s < 0 ? "ocean" : map.land(s).biome); }
            @Override public List<Biome> getBiomes(WorldInfo w) { return List.copyOf(new HashSet<>(known.values())); }
        };
    }
}
