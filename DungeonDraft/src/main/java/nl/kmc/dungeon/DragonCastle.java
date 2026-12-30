package nl.kmc.dungeon;

import nl.kmc.game.api.ArenaSketch;
import org.bukkit.Location;
import org.bukkit.Material;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.bukkit.Material.*;

/**
 * The arena of Dungeon Draft: a castle with eight identical runs side by side. Teams choose their route in a courtyard under the
 * open sky, with a dragon as big as the gate on the roof above them. Every room has its own walls, light and floor and a picture on
 * the far wall that says where you are. Rooms are built at the offsets of the configuration; an unknown room gets the look of its kind.
 */
final class DragonCastle {

    static final int LANES = 8, SPACING = 12;
    /** Height of the ceiling of a room, and how deep a pit goes. */
    private static final int CEILING = 8, PIT = -6, GROUND = -8;

    /** Walls, pillars, coloured glass, light behind it, two floors, roof, and a picture of nine by seven with its blocks (. = wall). */
    private record Look(Material wall, Material pillar, Material glass, Material light, Material floor, Material floor2, Material roof, String art, Material a, Material b, Material c) { }

    private static final Map<String, Look> LOOKS = new HashMap<>();
    static {
        LOOKS.put("armory", new Look(STONE_BRICKS, SPRUCE_LOG, ORANGE_STAINED_GLASS, SHROOMLIGHT, SPRUCE_PLANKS, POLISHED_ANDESITE, RED_TERRACOTTA,
                "a.......a,.a.....a.,..a...a..,...a.a...,.b..a..b.,..ba.ab..,.b.b.b.b.", IRON_BLOCK, GOLD_BLOCK, IRON_BLOCK));
        LOOKS.put("bridge", new Look(MOSSY_STONE_BRICKS, OAK_LOG, LIME_STAINED_GLASS, SEA_LANTERN, STONE_BRICKS, MOSSY_COBBLESTONE, GREEN_TERRACOTTA,
                "aaaaaaaaa,aa.aaa.aa,a...a...a,.........,bb..b..bb,b.b...b.b,cc..c..cc", LIGHT_BLUE_CONCRETE, OAK_PLANKS, MOSS_BLOCK));
        LOOKS.put("vault", new Look(POLISHED_DEEPSLATE, GOLD_BLOCK, YELLOW_STAINED_GLASS, OCHRE_FROGLIGHT, YELLOW_TERRACOTTA, SMOOTH_SANDSTONE, YELLOW_CONCRETE,
                "...aaa...,..acbca..,.acbcbca.,.abbbbba.,.acbcbca.,..acbca..,...aaa...", GOLD_BLOCK, YELLOW_CONCRETE, OCHRE_FROGLIGHT));
        LOOKS.put("spikes", new Look(DEEPSLATE_BRICKS, POLISHED_BLACKSTONE, RED_STAINED_GLASS, SHROOMLIGHT, DEEPSLATE_TILES, CRACKED_DEEPSLATE_TILES, GRAY_CONCRETE,
                "bbbbbbbbb,a.a.a.a.a,a.a.a.a.a,.........,.a.a.a.a.,aaaaaaaaa,bbbbbbbbb", IRON_BLOCK, REDSTONE_BLOCK, IRON_BLOCK));
        LOOKS.put("riddle", new Look(WHITE_CONCRETE, QUARTZ_PILLAR, MAGENTA_STAINED_GLASS, SEA_LANTERN, SMOOTH_QUARTZ, LIGHT_BLUE_CONCRETE, MAGENTA_CONCRETE,
                "...aaa...,..a...a..,......a..,.....a...,....a....,.........,....a....", MAGENTA_CONCRETE, SEA_LANTERN, SEA_LANTERN));
        LOOKS.put("gauntlet", new Look(CUT_SANDSTONE, STRIPPED_OAK_LOG, WHITE_STAINED_GLASS, OCHRE_FROGLIGHT, SMOOTH_SANDSTONE, OAK_PLANKS, ORANGE_TERRACOTTA,
                "..aaaaa..,.abbbbba.,.abaaaba.,.abacaba.,.abaaaba.,.abbbbba.,..aaaaa..", RED_CONCRETE, WHITE_CONCRETE, YELLOW_CONCRETE));
        LOOKS.put("crypt", new Look(CRACKED_DEEPSLATE_BRICKS, BONE_BLOCK, CYAN_STAINED_GLASS, VERDANT_FROGLIGHT, SOUL_SOIL, DEEPSLATE_TILES, CYAN_TERRACOTTA,
                "..aaaaa..,.aaaaaaa.,.abbabba.,.abbabba.,.aaabaaa.,..aaaaa..,..a.a.a..", BONE_BLOCK, VERDANT_FROGLIGHT, BONE_BLOCK));
        LOOKS.put("chasm", new Look(BLACKSTONE, BASALT, PURPLE_STAINED_GLASS, PEARLESCENT_FROGLIGHT, POLISHED_BLACKSTONE_BRICKS, GILDED_BLACKSTONE, PURPLE_TERRACOTTA,
                "....a....,...aba...,..abcba..,...aba...,....a....,.a.....a.,aba...aba", AMETHYST_BLOCK, PURPLE_STAINED_GLASS, PEARLESCENT_FROGLIGHT));
        LOOKS.put("warden", new Look(POLISHED_BLACKSTONE_BRICKS, OBSIDIAN, RED_STAINED_GLASS, SHROOMLIGHT, BLACK_CONCRETE, RED_NETHER_BRICKS, BLACK_CONCRETE,
                "a.......a,aa.aaa.aa,.aaaaaaa.,.abbabba.,.aaaaaaa.,..acaca..,..a.a.a..", COAL_BLOCK, SHROOMLIGHT, BONE_BLOCK));
        LOOKS.put("spider_nest", new Look(TUFF_BRICKS, DARK_OAK_LOG, GREEN_STAINED_GLASS, VERDANT_FROGLIGHT, ROOTED_DIRT, MOSS_BLOCK, BLACK_TERRACOTTA,
                "a...a...a,.a..a..a.,..aaaaa..,aaa.b.aaa,..aaaaa..,.a..a..a.,a...a...a", WHITE_WOOL, REDSTONE_BLOCK, WHITE_WOOL));
        LOOKS.put("lava_run", new Look(NETHER_BRICKS, POLISHED_BASALT, ORANGE_STAINED_GLASS, SHROOMLIGHT, RED_NETHER_BRICKS, MAGMA_BLOCK, ORANGE_CONCRETE,
                "....a....,...aa....,...aba.a.,.a.abaaa.,.aabcbba.,..abcba..,...aaa...", ORANGE_CONCRETE, YELLOW_CONCRETE, OCHRE_FROGLIGHT));
        LOOKS.put("hoard", new Look(DARK_PRISMARINE, GOLD_BLOCK, LIME_STAINED_GLASS, VERDANT_FROGLIGHT, GOLD_BLOCK, YELLOW_TERRACOTTA, LIME_TERRACOTTA,
                ".........,..aaaaa..,.aabcbaa.,aabbcbbaa,.aabcbaa.,..aaaaa..,.........", LIME_CONCRETE, YELLOW_CONCRETE, BLACK_CONCRETE));
        LOOKS.put("pressure", new Look(CUT_COPPER, IRON_BLOCK, RED_STAINED_GLASS, SEA_LANTERN, POLISHED_ANDESITE, GRAY_CONCRETE, WAXED_CUT_COPPER,
                "...a.a...,..aaaaa..,.aa...aa.,..a.b.a..,.aa...aa.,..aaaaa..,...a.a...", IRON_BLOCK, REDSTONE_BLOCK, IRON_BLOCK));
        LOOKS.put("echo_hall", new Look(BLUE_TERRACOTTA, QUARTZ_PILLAR, LIGHT_BLUE_STAINED_GLASS, SEA_LANTERN, BLUE_CONCRETE, LIGHT_BLUE_CONCRETE, BLUE_CONCRETE,
                "...aaaaa.,...a...a.,...a...a.,...a...a.,.aaa.aaa.,.aaa.aaa.,.........", SEA_LANTERN, SEA_LANTERN, SEA_LANTERN));
        LOOKS.put("husk_pit", new Look(SANDSTONE, CHISELED_SANDSTONE, ORANGE_STAINED_GLASS, OCHRE_FROGLIGHT, SMOOTH_SANDSTONE, CUT_SANDSTONE, SANDSTONE,
                "......aa.,......aa.,...b.....,..bbb....,.bbcbb...,bbbcbbb..,bbbcbbbbb", OCHRE_FROGLIGHT, ORANGE_TERRACOTTA, BLACK_CONCRETE));
        LOOKS.put("ravager", new Look(DARK_OAK_PLANKS, POLISHED_BLACKSTONE, RED_STAINED_GLASS, SHROOMLIGHT, COARSE_DIRT, BROWN_TERRACOTTA, BROWN_TERRACOTTA,
                "c.......c,cc.....cc,.ccaaacc.,..abaab..,..aaaaa..,..aaaaa..,...cac...", GRAY_CONCRETE, REDSTONE_BLOCK, BONE_BLOCK));
    }

    private static Look look(String id, DungeonLogic.RoomType type) {
        Look own = LOOKS.get(id);
        return own != null ? own : LOOKS.get(switch (type) {
            case COMBAT -> "armory"; case PARKOUR -> "bridge"; case TRAP -> "spikes"; case TREASURE -> "vault"; case PUZZLE -> "riddle"; case BOSS -> "warden";
        });
    }

    private final ArenaSketch s;
    private final List<DungeonLogic.RoomDef> rooms;
    private final Random r = new Random(9);
    /** Where the runs begin (x) and end. */
    private final int x0, end;
    private static final int SIDE = LANES * SPACING / 2;

    DragonCastle(Location middle, List<DungeonLogic.RoomDef> rooms) {
        s = new ArenaSketch(middle);
        this.rooms = rooms.stream().filter(q -> q.at() != null).toList();
        int far = 14;
        for (var q : this.rooms) far = Math.max(far, q.at()[0] + 14);
        x0 = -far / 2;
        end = x0 + far;
    }

    /** The middle of a run across its width. */
    static int lane(int i) { return -SIDE + i * SPACING + SPACING / 2; }

    /** The corner a lane starts from. */
    Location corner(int i) { return s.block(x0, 1, lane(i)).getLocation(); }

    void build() {
        for (int x = x0 - 34; x <= end + 16; x++) for (int z = -SIDE - 24; z <= SIDE + 24; z++) for (int h = GROUND - 1; h <= 40; h++) if (!s.block(x, h, z).isEmpty()) s.set(x, h, z, AIR);
        ground();
        for (int i = 0; i < LANES; i++) { courtyard(i); for (var q : rooms) room(q, lane(i)); }
        for (var q : rooms) roof(q);
        facade();
        dragon();
        towers();
    }

    // ── Outside ───────────────────────────────────────────────────────────────

    private void ground() {
        for (int x = x0 - 30; x <= end + 12; x++) for (int z = -SIDE - 20; z <= SIDE + 20; z++) {
            int out = Math.max(Math.max(x0 - 2 - x, x - end - 1), Math.abs(z) - SIDE - 1);
            if (out <= 0) { if (out == 0 || x < x0 + 14) s.box(x, GROUND, z, x, -1, z, DEEPSLATE_BRICKS); continue; }
            double wave = Math.sin(x * 0.21) + Math.cos(z * 0.17);
            boolean moat = out >= 4 && out <= 10;
            s.set(x, GROUND - 1, z, BLACKSTONE);
            if (moat) { s.set(x, GROUND, z, (int) (wave * 3 + x) % 7 == 0 ? MAGMA_BLOCK : LAVA); continue; }
            s.set(x, GROUND, z, wave > 0.8 ? COARSE_DIRT : wave < -0.9 ? GRAVEL : PODZOL);
            if (out > 13 && r.nextInt(46) == 0) deadTree(x, z);
            else if (out > 12 && r.nextInt(60) == 0) { s.box(x, GROUND + 1, z, x, GROUND + 2, z, STONE_BRICKS); s.set(x, GROUND + 3, z, OCHRE_FROGLIGHT); }
        }
    }

    private void deadTree(int x, int z) {
        int high = 6 + r.nextInt(5);
        s.box(x, GROUND + 1, z, x, GROUND + high, z, DARK_OAK_LOG);
        for (int k = 0; k < 4; k++) { int h = GROUND + high - k * 2 + 1, dx = k % 2 == 0 ? (k == 0 ? 1 : -1) : 0, dz = k % 2 == 0 ? 0 : (k == 1 ? 1 : -1); if (h > GROUND + 2) { s.set(x + dx, h, z + dz, DARK_OAK_WOOD); s.set(x + dx * 2, h + 1, z + dz * 2, DARK_OAK_WOOD); } }
    }

    /** Where a team waits and chooses; the first room starts behind the gate. */
    private void courtyard(int i) {
        int z = lane(i);
        for (int x = 0; x <= 12; x++) for (int b = -4; b <= 4; b++) {
            double d = Math.hypot(x - 6, b);
            if (x % 3 == 0 && b % 3 == 0) s.set(x0 + x, 5, z + b, LIGHT);
            s.set(x0 + x, 0, z + b, d < 1.2 ? GOLD_BLOCK : d < 2.4 ? RED_NETHER_BRICKS : d > 3.4 && d < 4.4 ? POLISHED_BLACKSTONE_BRICKS : (x + b & 1) == 0 ? POLISHED_ANDESITE : STONE_BRICKS);
        }
        for (int side = -1; side <= 1; side += 2) {
            for (int x = -1; x <= 11; x++) {
                s.box(x0 + x, 0, z + side * 5, x0 + x, 2, z + side * 5, STONE_BRICKS);
                s.box(x0 + x, 0, z + side * 6, x0 + x, 3, z + side * 6, DEEPSLATE_BRICKS);
                if (Math.floorMod(x, 6) == 0) { s.box(x0 + x, 3, z + side * 5, x0 + x, 4, z + side * 5, POLISHED_BLACKSTONE); s.set(x0 + x, 5, z + side * 5, SHROOMLIGHT); }
            }
        }
        for (int b = -6; b <= 6; b++) { s.box(x0 - 1, 0, z + b, x0 - 1, 1, z + b, STONE_BRICKS); if (Math.floorMod(b, 3) != 1) s.box(x0 - 1, 2, z + b, x0 - 1, 3, z + b, DEEPSLATE_BRICKS); else s.set(x0 - 1, 2, z + b, IRON_BARS); }
    }

    private void facade() {
        int x = x0 + 13;
        for (int z = -SIDE - 1; z <= SIDE + 1; z++) for (int h = 0; h <= 17; h++) {
            boolean band = h == 9 || h == 15;
            s.set(x - 1, h, z, band ? POLISHED_BLACKSTONE : r.nextInt(7) == 0 ? CRACKED_DEEPSLATE_BRICKS : DEEPSLATE_BRICKS);
            if (h > CEILING) s.set(x, h, z, DEEPSLATE_BRICKS);
            if (h == 17 && Math.floorMod(z, 4) < 2) s.box(x - 1, 18, z, x, 19, z, DEEPSLATE_BRICKS);
        }
        for (int i = 0; i < LANES; i++) {
            int z = lane(i);
            for (int b = -3; b <= 3; b++) for (int h = 1; h <= 7; h++) {
                double d = Math.hypot(b, Math.max(0, h - 4));
                if (d > 3.6) continue;
                s.set(x - 1, h, z + b, d > 2.5 && (Math.abs(b) == 3 || h > 4) ? POLISHED_BLACKSTONE : b == 0 || h == 4 || Math.abs(b) == 2 ? DARK_OAK_LOG : SHROOMLIGHT);
            }
            // a high window above the gate, and a banner on both sides
            for (int h = 10; h <= 14; h++) for (int b = -1; b <= 1; b++) { s.set(x - 1, h, z + b, h == 14 && b != 0 ? DEEPSLATE_BRICKS : RED_STAINED_GLASS); s.set(x, h, z + b, SHROOMLIGHT); }
            for (int b = -4; b <= 4; b += 8) { s.box(x - 1, 10, z + b, x - 1, 14, z + b, RED_WOOL); s.set(x - 1, 12, z + b, GOLD_BLOCK); }
        }
    }

    private void towers() {
        for (int side = -1; side <= 1; side += 2) {
            tower(x0 + 13, side * (SIDE + 3), 6, 27);
            tower(x0 - 3, side * (SIDE + 3), 4, 12);
            for (int x = x0 + 55; x < end - 10; x += 42) tower(x, side * (SIDE + 3), 4, 17);
            tower(end, side * (SIDE + 3), 6, 23);
        }
    }

    private void tower(int x, int z, int size, int high) {
        int in = z < 0 ? 1 : -1;
        for (int h = GROUND; h <= high; h++) for (int a = -size; a <= size; a++) for (int b = -size; b <= size; b++) {
            double d = Math.hypot(a, b);
            if (d > size + 0.3 || Math.abs(z + b) <= SIDE && x + a > x0 - 1 && h <= CEILING + 1) continue;             // never inside a room
            boolean window = h > 0 && Math.floorMod(h, 7) == 3 && (a == 0 || b == 0) && d > size - 1.2;
            if (d > size - 1.6 || h == high) s.set(x + a, h, z + b, window ? SHROOMLIGHT : h >= high - 1 ? POLISHED_BLACKSTONE_BRICKS : r.nextInt(8) == 0 ? COBBLED_DEEPSLATE : DEEPSLATE_BRICKS);
        }
        for (int k = 0; k <= size * 2.4; k++) s.disc(x, high + 1 + k, z, (size + 1.6) * (1 - k / (size * 2.4 + 1)), k == 0 ? POLISHED_BLACKSTONE : RED_NETHER_BRICKS);
        s.box(x, high + 2 + (int) (size * 2.4), z, x, high + 4 + (int) (size * 2.4), z, IRON_BARS);
        s.box(x, high + 4 + (int) (size * 2.4), z, x, high + 5 + (int) (size * 2.4), z + in * 2, RED_WOOL);
    }

    // ── The rooms ─────────────────────────────────────────────────────────────

    private void room(DungeonLogic.RoomDef q, int laneZ) {
        Look l = look(q.id(), q.type());
        int x1 = x0 + q.at()[0], z = laneZ + q.at()[2];
        boolean pit = q.type() == DungeonLogic.RoomType.PARKOUR;
        int low = pit ? PIT : 0;
        for (int x = -1; x <= 13; x++) for (int side = -1; side <= 1; side += 2) for (int h = low; h <= CEILING; h++) {
            boolean pillar = Math.floorMod(x, 4) == 0, window = !pillar && h >= 3 && h <= 6 && !(h == 6 && Math.floorMod(x, 4) != 2) && x > 0 && x < 12;
            s.set(x1 + x, h, z + side * 5, pillar ? l.pillar : window ? l.glass : h == 1 || h == CEILING ? l.floor2 == LAVA ? l.wall : l.floor : l.wall);
            s.set(x1 + x, h, z + side * 6, window ? l.light : l.wall);
        }
        String[] art = l.art.split(",");
        for (int b = -5; b <= 5; b++) for (int h = low; h <= CEILING; h++) {
            char c = Math.abs(b) <= 4 && h >= 1 && h <= 7 ? art[7 - h].charAt(b + 4) : '.';
            s.set(x1 + 13, h, z + b, c == 'a' ? l.a : c == 'b' ? l.b : c == 'c' ? l.c : l.wall);
            if (q.at()[0] > 14 || pit) if (s.block(x1 - 1, h, z + b).isEmpty()) s.set(x1 - 1, h, z + b, l.wall);
            if (q.at()[0] <= 14) s.set(x1 - 1, h, z + b, l.wall);
        }
        for (int x = 0; x <= 12; x++) for (int b = -4; b <= 4; b++) {
            if (!pit) {
                boolean rim = Math.abs(b) == 4 || x == 0 || x == 12;
                s.set(x1 + x, 0, z + b, rim ? l.floor2 : (Math.floorDiv(x, 2) + Math.floorDiv(b, 2) & 1) == 0 ? l.floor : l.floor2);
                s.set(x1 + x, -1, z + b, DEEPSLATE);
            }
            boolean beam = x % 4 == 0;
            s.set(x1 + x, CEILING, z + b, beam ? l.pillar : Math.abs(b) == 2 && x % 4 == 2 ? l.light : l.wall);
            if (x % 3 == 0 && b % 3 == 0) s.set(x1 + x, 5, z + b, LIGHT);
        }
        if (pit) stones(q.id(), l, x1, z);
    }

    /** The floor of a parkour room: pieces with gaps above a pit. A fall is noticed before anybody reaches the bottom. */
    private void stones(String id, Look l, int x1, int z) {
        for (int x = 0; x <= 12; x++) for (int b = -4; b <= 4; b++) {
            s.set(x1 + x, PIT - 1, z + b, BLACKSTONE);
            s.set(x1 + x, PIT, z + b, id.equals("bridge") ? (x + b) % 4 == 0 ? SEA_LANTERN : BLUE_STAINED_GLASS : id.equals("chasm") ? r.nextInt(6) == 0 ? AMETHYST_BLOCK : BLACK_CONCRETE : LAVA);
        }
        int[][] parts = switch (id) {                                          // x from, x to, half the width
            case "chasm" -> new int[][]{{0, 2, 2}, {4, 5, 1}, {8, 9, 1}, {11, 12, 2}};
            case "lava_run" -> new int[][]{{0, 1, 2}, {3, 4, 1}, {6, 7, 1}, {9, 9, 1}, {11, 12, 2}};
            default -> new int[][]{{0, 2, 2}, {4, 5, 2}, {7, 9, 2}, {11, 12, 2}};
        };
        for (int i = 0; i < parts.length; i++) for (int x = parts[i][0]; x <= parts[i][1]; x++) for (int b = -parts[i][2]; b <= parts[i][2]; b++) {
            s.set(x1 + x, 0, z + b, i == parts.length - 1 ? GOLD_BLOCK : (x + b & 1) == 0 ? l.floor : l.floor2 == MAGMA_BLOCK ? POLISHED_BLACKSTONE_BRICKS : l.floor2);
            if (b == 0) s.box(x1 + x, -2, z, x1 + x, -1, z, l.pillar);
        }
    }

    /** One long roof over the same room of all lanes, in the colour of the room. */
    private void roof(DungeonLogic.RoomDef q) {
        Look l = look(q.id(), q.type());
        int x1 = x0 + q.at()[0];
        for (int x = -1; x <= 12; x++) for (int z = -SIDE - 1; z <= SIDE + 1; z++) {
            int up = CEILING + 1 + Math.min(x + 1, 12 - x) * 3 / 4;
            boolean top = x == 5 || x == 6;
            s.set(x1 + x, up, z, top ? POLISHED_BLACKSTONE : Math.floorMod(z, 12) == 0 ? l.pillar : l.roof);
            if (Math.abs(z) == SIDE + 1) for (int h = CEILING + 1; h < up; h++) s.set(x1 + x, h, z, top && h == up - 2 ? l.light : l.wall);
            if (top && Math.floorMod(z, 12) == 6 && x == 5) { s.box(x1 + x, up + 1, z, x1 + x, up + 2, z, BRICKS); s.set(x1 + x, up + 3, z, SHROOMLIGHT); }
        }
    }

    // ── The dragon ────────────────────────────────────────────────────────────

    private static final Material SKIN = RED_CONCRETE, DARK = RED_NETHER_BRICKS, BELLY = ORANGE_TERRACOTTA;

    private void dragon() {
        int bx = x0 + 34;
        // the tail lies over the roofs
        for (double t = 0; t <= 1; t += 0.004) {
            double x = bx + 6 + t * 74, z = Math.sin(t * 6) * 13 * t, w = 5.4 * Math.pow(1 - t, 0.8) + 0.9;
            s.blob(x, 15.5 + w * 0.7, z, w, w, w, SKIN);
        }
        for (double t = 0; t < 1; t += 0.035) { double x = bx + 6 + t * 74, z = Math.sin(t * 6) * 13 * t, w = 5.4 * Math.pow(1 - t, 0.8) + 0.9; s.blob(x, 15.5 + w * 1.7 + 0.6, z, 1.2, 1.6 - t, 0.6, GOLD_BLOCK); }
        s.blob(bx, 21, 0, 13, 7.4, 8.4, SKIN);
        s.blob(bx - 6, 19.5, 0, 9, 6, 8, BELLY);
        s.blob(bx + 1, 22, 0, 12, 7, 8.8, SKIN);
        for (int k = -9; k <= 9; k += 3) s.blob(bx + k, 29 - k * k * 0.03, 0, 1.2, 1.8, 0.7, GOLD_BLOCK);
        // neck: up out of the body and down again over the edge of the gate
        for (double t = 0; t <= 1; t += 0.02) {
            double x = bx - 9 - t * 12, h = 23 + Math.sin(t * Math.PI) * 6 - t * 1, w = 4.8 - t * 1.4;
            s.blob(x, h, 0, w, w, w, SKIN);
            if (t > 0.1 && t < 0.95 && Math.round(t * 50) % 7 == 0) s.blob(x + 1, h + w + 0.8, 0, 0.9, 1.6, 0.6, GOLD_BLOCK);
        }
        // head: looks down into the courtyards with its mouth open
        int hx = x0 + 9;
        s.blob(hx + 2, 22.5, 0, 5.4, 4, 4.6, SKIN);
        s.blob(hx - 5, 21.5, 0, 6, 2.2, 3.4, SKIN);
        s.blob(hx - 3.5, 16.6, 0, 6, 1.5, 3, DARK);
        s.blob(hx + 1, 18.5, 0, 2.6, 2.4, 3, DARK);
        s.blob(hx - 1.5, 18.8, 0, 2.6, 1.1, 2, SHROOMLIGHT);
        s.blob(hx - 4, 18.2, 0, 1.6, 0.8, 1.2, OCHRE_FROGLIGHT);
        for (int side = -1; side <= 1; side += 2) {
            for (int k = 0; k < 4; k++) { s.box(hx - 9 + k * 2, 18, side * (k == 0 ? 2 : 3), hx - 9 + k * 2, 19, side * (k == 0 ? 2 : 3), BONE_BLOCK); if (k > 0) s.set(hx - 9 + k * 2, 17, side * 2, BONE_BLOCK); }
            s.blob(hx - 0.5, 24.3, side * 3.9, 1.7, 1.3, 0.9, OCHRE_FROGLIGHT);
            s.set(hx - 1, 24, side * 5, BLACK_CONCRETE); s.set(hx - 1, 25, side * 5, BLACK_CONCRETE);
            s.blob(hx - 0.5, 26.2, side * 3.6, 2.4, 0.8, 1.2, DARK);
            s.blob(hx - 9.5, 23, side * 1.5, 0.9, 0.7, 0.7, BLACK_CONCRETE);
            for (double t = 0; t <= 1; t += 0.04) s.blob(hx + 4 + t * 9, 25.5 + t * 5, side * (3 + t * 3.4), 1.5 - t, 1.5 - t, 1.5 - t, BONE_BLOCK);
            // a claw on the battlements
            for (double t = 0; t <= 1; t += 0.04) s.blob(bx - 6 - t * 14, 19.5 - Math.abs(t - 0.4) * 1.5, side * (8 + t * 3), 2.6 - t * 0.7, 2.6 - t * 0.7, 2.4 - t * 0.7, SKIN);
            for (int k = -1; k <= 1; k++) s.box(x0 + 11, 16, side * 11 + k * 2, x0 + 13, 18, side * 11 + k * 2, k == 0 ? BONE_BLOCK : BONE_BLOCK);
            wing(bx, side);
        }
    }

    /** Half open: three long bones with a skin between them that hangs in curves. */
    private void wing(int bx, int side) {
        for (double u = 0; u <= 1; u += 0.008) for (double v = 0; v <= 1; v += 0.012) {
            double z = 7 + u * 33, front = bx - 5 + u * 3 - Math.sin(u * Math.PI) * 5, depth = (24 - u * 13) * (0.86 + 0.14 * Math.abs(Math.cos(u * Math.PI * 3))), h = 24 + Math.sin(u * 2.4) * 6 - v * 5.5 * u - v * 2;
            boolean bone = v < 0.05 || Math.abs(u * 3 - Math.round(u * 3)) < 0.05 && u > 0.1;
            s.set((int) Math.round(front + v * depth), (int) Math.round(h), (int) Math.round(side * z), bone ? DARK : v > 0.5 ? ORANGE_CONCRETE : BELLY);
            if (v < 0.05) s.blob(front, h, side * z, 1.4 - u * 0.5, 1.4 - u * 0.5, 1.4, SKIN);
        }
        s.blob(bx - 2, 30, side * 39.5, 0.9, 2.2, 0.9, BONE_BLOCK);
    }
}
