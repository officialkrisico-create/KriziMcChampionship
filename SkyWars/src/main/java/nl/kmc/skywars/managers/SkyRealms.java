package nl.kmc.skywars.managers;

import nl.kmc.game.api.ArenaSketch;
import nl.kmc.game.api.Scenery;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.util.noise.SimplexNoiseGenerator;

import java.util.ArrayList;
import java.util.List;

import static org.bukkit.Material.*;

/**
 * The arena of SkyWars for eight teams of four: eight floating islands, each a world of its own (blossom, desert, winter,
 * jungle, nether, end, mushrooms, sea), eight small rocks with a chest on the way and an old sky temple in the middle, all
 * above a sea of clouds. The islands only differ in looks: size, height, chests, distances and starting places are the same.
 */
public final class SkyRealms {

    public static final int RING = 48, STONES = 27, MIDDLE = 14;
    private static final int ISLE = 8;

    /** An island of a team, or a small rock: the middle of it and where its players start. */
    public record Isle(String id, Location middle, List<Location> starts) { }

    private final ArenaSketch s;
    private final Scenery scenery;
    private final List<Isle> islands = new ArrayList<>(), rocks = new ArrayList<>();

    public SkyRealms(Location middle) {
        s = new ArenaSketch(middle);
        scenery = new Scenery(middle.getWorld(), 4711);
    }

    public List<Isle> islands() { return islands; }
    public List<Isle> rocks() { return rocks; }
    public Location middle() { return s.stand(0, 1, 0); }

    public Location build() {
        s.clear(RING + 16, -30, 24);
        clouds();
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i;
            island(i, (int) Math.round(Math.cos(a) * RING), (int) Math.round(Math.sin(a) * RING), Math.cos(a), Math.sin(a));
            double b = a + Math.PI / 8;
            rock(i, (int) Math.round(Math.cos(b) * STONES), (int) Math.round(Math.sin(b) * STONES));
        }
        temple();
        return s.stand(0, 1, 8);
    }

    private int wx(int x) { return s.at(x, 0, 0).getBlockX(); }
    private int wz(int z) { return s.at(0, 0, z).getBlockZ(); }

    private void isle(int x, int z, int r, Material[] top, Material... under) { scenery.isle(wx(x), s.y(0), wz(z), r, top, under); }

    // ── The islands of the teams ──────────────────────────────────────────────

    /** {@code ux, uz}: the direction away from the middle; the landmark stands on that side, the chests left, right and in front of it. */
    private void island(int nr, int x, int z, double ux, double uz) {
        Material[][] top = {{GRASS_BLOCK, GRASS_BLOCK, PINK_WOOL, MOSS_BLOCK}, {SMOOTH_SANDSTONE, SANDSTONE, SMOOTH_SANDSTONE}, {SNOW_BLOCK, SNOW_BLOCK, PACKED_ICE},
                {MOSS_BLOCK, GRASS_BLOCK, MOSSY_COBBLESTONE}, {CRIMSON_NYLIUM, NETHERRACK, CRIMSON_NYLIUM}, {END_STONE, END_STONE, END_STONE_BRICKS}, {MYCELIUM, MYCELIUM, PODZOL},
                {PRISMARINE, PRISMARINE_BRICKS, SMOOTH_SANDSTONE}};
        Material[][] under = {{DIRT, DIRT, STONE, CALCITE}, {SANDSTONE, CUT_SANDSTONE, TERRACOTTA}, {SNOW_BLOCK, PACKED_ICE, BLUE_ICE}, {DIRT, MOSSY_COBBLESTONE, STONE},
                {NETHERRACK, BLACKSTONE, BASALT}, {END_STONE, PURPUR_BLOCK, OBSIDIAN}, {DIRT, BROWN_MUSHROOM_BLOCK, STONE}, {PRISMARINE, DARK_PRISMARINE, DARK_PRISMARINE}};
        isle(x, z, ISLE, top[nr], under[nr]);
        s.disc(x, 0, z, 4.3, top[nr][0]);                                  // the same solid ground for every team
        landmark(nr, new Spot(x, z, ux, uz));
        for (double[] c : new double[][]{{0, 5.2}, {0, -5.2}, {-5.2, 0}}) {   // left, right and at the front
            Spot p = new Spot(x, z, ux, uz);
            int cx = p.x(c[0], c[1]), cz = p.z(c[0], c[1]);
            s.set(cx, 0, cz, top[nr][0]);
            for (int h = 1; h < 4; h++) s.set(cx, h, cz, AIR);
            s.set(cx, 1, cz, CHEST);
        }
        List<Location> starts = new ArrayList<>();
        for (int[] d : new int[][]{{2, 2}, {-2, 2}, {2, -2}, {-2, -2}}) {
            for (int h = 1; h < 4; h++) for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++)
                if (s.block(x + d[0] + a, h, z + d[1] + b).getType() != CHEST) s.set(x + d[0] + a, h, z + d[1] + b, AIR);
            s.set(x + d[0], 0, z + d[1], top[nr][0]);
            starts.add(s.stand(x + d[0], 1, z + d[1]));
        }
        islands.add(new Isle("eiland" + (nr + 1), s.stand(x, 1, z), starts));
    }

    /** Places on an island, seen from its middle: {@code out} away from the arena, {@code side} along the ring. */
    private record Spot(int cx, int cz, double ux, double uz) {
        int x(double out, double side) { return cx + (int) Math.round(ux * out - uz * side); }
        int z(double out, double side) { return cz + (int) Math.round(uz * out + ux * side); }
    }

    private void pillar(Spot p, double out, double side, int from, int to, Material m) { int x = p.x(out, side), z = p.z(out, side); s.box(x, from, z, x, to, z, m); }

    private void landmark(int nr, Spot p) {
        switch (nr) {
            case 0 -> {                                                     // a red gate between two blossom trees
                for (int k = -1; k <= 1; k += 2) { pillar(p, 5, k * 2.6, 1, 6, RED_CONCRETE); tree(p, 5.5, k * 5.5, CHERRY_LOG, CHERRY_LEAVES); }
                for (double k = -4; k <= 4; k += 0.5) { pillar(p, 5, k, 7, 7, BLACK_CONCRETE); if (Math.abs(k) <= 3) pillar(p, 5, k, 5, 5, RED_CONCRETE); }
                pillar(p, 5, 0, 6, 6, PEARLESCENT_FROGLIGHT);
            }
            case 1 -> {                                                     // an obelisk on a stepped foot, two broken columns
                int x = p.x(5.5, 0), z = p.z(5.5, 0);
                s.box(x - 2, 1, z - 2, x + 2, 1, z + 2, CUT_SANDSTONE);
                s.box(x - 1, 2, z - 1, x + 1, 8, z + 1, SMOOTH_SANDSTONE);
                s.box(x - 1, 5, z - 1, x + 1, 5, z + 1, ORANGE_TERRACOTTA);
                s.box(x, 9, z, x, 10, z, HONEYCOMB_BLOCK);
                pillar(p, 3.5, 6, 1, 4, CHISELED_SANDSTONE); pillar(p, 3.5, -6, 1, 2, CHISELED_SANDSTONE);
                pillar(p, 3.5, 6, 5, 5, OCHRE_FROGLIGHT);
            }
            case 2 -> {                                                     // a snow dome with a light in it and fir trees
                int x = p.x(5, 0), z = p.z(5, 0);
                ball(x, 0, z, 3.4, 2.4, SNOW_BLOCK, true);
                s.set(x, 1, z, SEA_LANTERN);
                pillar(p, 2, 0, 1, 2, AIR);
                fir(p, 5.5, 5.5); fir(p, 5.5, -5.5);
                for (int k = 0; k < 4; k++) pillar(p, 7, k - 1.5, 1, 3 + (k * 7) % 5, k % 2 == 0 ? BLUE_ICE : PACKED_ICE);
            }
            case 3 -> {                                                     // a jungle giant with an overgrown wall
                int x = p.x(5.5, 1), z = p.z(5.5, 1);
                s.box(x, 1, z, x + 1, 9, z + 1, JUNGLE_LOG);
                crown(x, 10, z, 4.4, 2.3, JUNGLE_LEAVES);
                for (int k = 0; k < 6; k++) pillar(p, 5, -2 - k * 0.9, 1, 1 + (k * 5) % 4, k % 2 == 0 ? MOSSY_STONE_BRICKS : MOSSY_COBBLESTONE);
                pillar(p, 5, -4, 5, 5, VERDANT_FROGLIGHT);
            }
            case 4 -> {                                                     // giant fungi and glowing basalt
                for (int k = -1; k <= 1; k += 2) {
                    int x = p.x(5, k * 4.5), z = p.z(5, k * 4.5), h = k > 0 ? 7 : 5;
                    s.box(x, 1, z, x, h, z, CRIMSON_STEM);
                    ball(x, h, z, 3, 1.4, NETHER_WART_BLOCK, false);
                    s.set(x + 1, h, z + 1, SHROOMLIGHT); s.set(x - 2, h, z, SHROOMLIGHT);
                }
                for (int k = 0; k < 5; k++) pillar(p, 7, k - 2, 1, 2 + (k * 7) % 6, k == 2 ? SHROOMLIGHT : POLISHED_BASALT);
            }
            case 5 -> {                                                     // a dark spire with a purple light and rings
                int x = p.x(5, 0), z = p.z(5, 0);
                s.box(x - 1, 1, z - 1, x + 1, 5, z + 1, OBSIDIAN);
                s.box(x, 6, z, x, 10, z, CRYING_OBSIDIAN);
                s.set(x, 11, z, PEARLESCENT_FROGLIGHT);
                s.hoop(x, 8, z, 3.3, 1, PURPUR_BLOCK);
                for (int k = -1; k <= 1; k += 2) { pillar(p, 4, k * 5.6, 1, 4, PURPUR_PILLAR); pillar(p, 4, k * 5.6, 5, 5, PEARLESCENT_FROGLIGHT); }
            }
            case 6 -> {                                                     // two giant mushrooms
                for (int k = -1; k <= 1; k += 2) {
                    int x = p.x(5.2, k * 4), z = p.z(5.2, k * 4), h = k > 0 ? 8 : 5;
                    s.box(x, 1, z, x, h, z, MUSHROOM_STEM);
                    ball(x, h, z, 3.3, k > 0 ? 2.4 : 1.6, k > 0 ? RED_MUSHROOM_BLOCK : BROWN_MUSHROOM_BLOCK, false);
                    if (k > 0) for (int[] d : new int[][]{{2, 1, 1}, {-1, 2, 0}, {0, 1, -2}, {-2, 1, 1}, {1, 2, 1}}) if (!s.block(x + d[0], h + d[1], z + d[2]).isEmpty()) s.set(x + d[0], h + d[1], z + d[2], WHITE_CONCRETE);
                    s.set(x + 1, h - 1, z, OCHRE_FROGLIGHT);
                }
            }
            default -> {                                                    // a shell of prismarine with a pearl
                for (int k = -4; k <= 4; k++) { int high = 7 - k * k / 4; pillar(p, 6 + Math.abs(k) * -0.2, k, 1, high, k % 2 == 0 ? DARK_PRISMARINE : PRISMARINE_BRICKS); pillar(p, 6 + Math.abs(k) * -0.2, k, high, high, SEA_LANTERN); }
                int x = p.x(4, 0), z = p.z(4, 0);
                ball(x, 2, z, 1.3, 1.3, WHITE_CONCRETE, false);
                s.set(x, 2, z, SEA_LANTERN);
                pillar(p, 3.5, 6, 1, 3, PRISMARINE); pillar(p, 3.5, -6, 1, 3, PRISMARINE);
                pillar(p, 3.5, 6, 4, 4, SEA_LANTERN); pillar(p, 3.5, -6, 4, 4, SEA_LANTERN);
            }
        }
    }

    private void tree(Spot p, double out, double side, Material log, Material leaves) { scenery.tree(wx(p.x(out, side)), s.y(1), wz(p.z(out, side)), log, leaves); }

    private void fir(Spot p, double out, double side) {
        int x = p.x(out, side), z = p.z(out, side);
        for (int h = 2; h <= 8; h++) crown(x, h, z, Math.max(0.6, 2.9 - (h - 2) * 0.45 - (h % 2) * 0.5), 0.4, SPRUCE_LEAVES);
        s.box(x, 1, z, x, 6, z, SPRUCE_LOG);
        s.set(x, 9, z, SNOW_BLOCK);
    }

    /** Leaves that never fall, in the shape of a flattened ball. */
    private void crown(int x, int h, int z, double r, double high, Material leaves) {
        var data = (org.bukkit.block.data.type.Leaves) leaves.createBlockData();
        data.setPersistent(true);
        int n = (int) Math.ceil(r), m = (int) Math.ceil(high);
        for (int a = -n; a <= n; a++) for (int b = -n; b <= n; b++) for (int c = -m; c <= m; c++)
            if ((a * a + b * b) / (r * r) + c * c / (high * high) <= 1 && s.block(x + a, h + c, z + b).isEmpty()) s.block(x + a, h + c, z + b).setBlockData(data, false);
    }

    /** The upper half of a flattened ball. */
    private void ball(int x, int h, int z, double r, double high, Material m, boolean hollow) {
        int n = (int) Math.ceil(r), up = (int) Math.ceil(high);
        for (int a = -n; a <= n; a++) for (int b = -n; b <= n; b++) for (int c = 0; c <= up; c++) {
            double d = (a * a + b * b) / (r * r) + c * c / (high * high);
            if (d <= 1.05 && (!hollow || c > 0)) s.set(x + a, h + c, z + b, hollow && d < 0.45 ? AIR : m);
        }
    }

    // ── On the way and in the middle ──────────────────────────────────────────

    private void rock(int nr, int x, int z) {
        isle(x, z, 3, new Material[]{STONE, MOSSY_COBBLESTONE, ANDESITE}, STONE, ANDESITE, DEEPSLATE);
        s.box(x - 1, 0, z - 1, x + 1, 0, z + 1, STONE_BRICKS);
        s.set(x, 0, z, nr % 2 == 0 ? SEA_LANTERN : OCHRE_FROGLIGHT);
        s.set(x + (x > 0 ? 1 : -1), 1, z + (z > 0 ? 1 : -1), CHEST);
        rocks.add(new Isle("rots" + (nr + 1), s.stand(x, 1, z), List.of()));
    }

    /** An old temple: a round floor with a star of light, twelve columns, a broken ring on top and a floating crystal. */
    private void temple() {
        isle(0, 0, 15, new Material[]{GRASS_BLOCK, MOSS_BLOCK, GRASS_BLOCK}, DIRT, STONE, STONE, DEEPSLATE);
        for (int x = -13; x <= 13; x++) for (int z = -13; z <= 13; z++) {
            double d = Math.hypot(x, z), a = Math.atan2(z, x);
            if (d > 12.6) continue;
            boolean star = d > 1.5 && d < 5 + 5 * Math.pow(Math.abs(Math.cos(4 * a)), 6);
            s.set(x, 0, z, d < 1.5 ? SEA_LANTERN : d > 11.6 ? CHISELED_STONE_BRICKS : star ? QUARTZ_BLOCK : (x + z) % 3 == 0 ? MOSSY_STONE_BRICKS : STONE_BRICKS);
            if (star && (int) d % 4 == 3) s.set(x, 0, z, OCHRE_FROGLIGHT);
        }
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * i / 12 + Math.PI / 12;
            int x = (int) Math.round(Math.cos(a) * 11), z = (int) Math.round(Math.sin(a) * 11), high = i % 3 == 1 ? 3 + i % 4 : 8;
            s.box(x, 1, z, x, high, z, QUARTZ_PILLAR);
            s.set(x, 1, z, CHISELED_QUARTZ_BLOCK);
            if (high == 8) s.set(x, 9, z, CHISELED_QUARTZ_BLOCK);
        }
        for (int k = 0; k < 220; k++) {
            double a = Math.PI * 2 * k / 220;
            if (Math.sin(a * 4 + 1) > 0.55) continue;                       // time has eaten pieces of the ring
            for (double r = 10.4; r <= 11.6; r += 0.6) s.set((int) Math.round(Math.cos(a) * r), 10, (int) Math.round(Math.sin(a) * r), k % 40 < 3 ? OCHRE_FROGLIGHT : SMOOTH_QUARTZ);
        }
        for (int h = 0; h <= 8; h++) {                                      // the crystal
            double r = 2.6 - Math.abs(h - 3.5) * 0.55;
            s.disc(0, 11 + h, 0, Math.max(0, r), h % 3 == 1 ? PEARLESCENT_FROGLIGHT : h % 2 == 0 ? MAGENTA_STAINED_GLASS : PURPLE_STAINED_GLASS);
        }
        for (int t = 0; t < 4; t++) {
            var q = s.turn(t);
            q.set(6, 1, 0, CHEST);
            q.set(5, 1, 5, CHEST);
            q.box(7, 1, 2, 7, 2, 3, MOSSY_STONE_BRICKS);                    // cover beside the chests
            q.box(2, 1, 7, 3, 1, 7, MOSSY_STONE_BRICKS);
        }
    }

    /** Clouds deep below, so you look down on a white sea with holes in it. */
    private void clouds() {
        var noise = new SimplexNoiseGenerator(12);
        int half = RING + 16;
        for (int x = -half; x <= half; x++) for (int z = -half; z <= half; z++) {
            double n = noise.noise(x / 22.0, z / 22.0) + 0.4 * noise.noise(x / 9.0, z / 9.0);
            if (n < 0.12) continue;
            int thick = (int) Math.round((n - 0.12) * 4);
            for (int h = 0; h <= thick; h++) s.set(x, -28 + h, z, h == thick ? WHITE_WOOL : LIGHT_GRAY_WOOL);
        }
    }
}
