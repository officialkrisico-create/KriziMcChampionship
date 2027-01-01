package nl.kmc.formula.managers;

import nl.kmc.formula.models.Circuit;
import org.bukkit.Location;
import org.bukkit.Material;

import static org.bukkit.Material.*;

/**
 * The other circuit of Formula MC: a race right through a shopping mall. Past the shop windows of the long gallery, between the shelves of the
 * supermarket, round the fountain under the glass dome, along the giant toys, and through the car park in the cellar light back to the start.
 */
public final class Mall extends Track {

    private static final int STRAIGHT = 38, ROOF = 20;
    static final double[][] BENDS = {{0, 38}, {14, 38}, {28, 38}, {44, 37}, {56, 32}, {62, 22}, {60, 10}, {49, 2}, {36, 3}, {26, 10}, {15, 15}, {2, 15}, {-9, 8}, {-13, -3}, {-8, -14}, {3, -20}, {16, -19}, {28, -16}, {41, -17}, {53, -19},
            {63, -26}, {63, -38}, {53, -45}, {38, -44}, {24, -41}, {10, -42}, {-6, -44}, {-22, -43}, {-38, -44}, {-53, -44}, {-64, -37}, {-65, -25}, {-56, -17}, {-43, -17}, {-34, -9}, {-35, 3}, {-45, 10}, {-58, 14}, {-65, 24}, {-60, 35}, {-46, 38}, {-30, 38}, {-15, 38}};
    private static final Material[] SHIRTS = {RED_WOOL, YELLOW_WOOL, LIGHT_BLUE_WOOL, LIME_WOOL, WHITE_WOOL, ORANGE_WOOL, PINK_WOOL, PURPLE_WOOL};

    public Mall(Location middle) { super(middle, BENDS, -80, 80, -62, 58); }

    private static boolean carPark(int x, int z) { return x < -22 && z < -8; }
    private static boolean market(int x, int z) { return x > 24 && z > -12 && z < 29; }

    public Location build() {
        clear(-3, ROOF + 16);
        floorAndRoof();
        road();
        fountain();
        shelves();
        cars();
        shops();
        toys();
        return spot(-10, 9, 24, 0.5, 1);
    }

    private void floorAndRoof() {
        for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
            boolean wall = x == x1 || x == x2 || z == z1 || z == z2, beam = Math.floorMod(x, 10) == 0 || Math.floorMod(z, 10) == 0;
            s.set(x, -1, z, GRAY_CONCRETE);
            s.set(x, 0, z, carPark(x, z) ? GRAY_CONCRETE : market(x, z) ? (x + z & 1) == 0 ? WHITE_CONCRETE : LIGHT_BLUE_CONCRETE : (Math.floorDiv(x, 2) + Math.floorDiv(z, 2) & 1) == 0 ? POLISHED_DIORITE : SMOOTH_QUARTZ);
            if (wall) { s.box(x, 1, z, x, ROOF, z, Math.floorMod(x + z, 10) < 2 ? WHITE_CONCRETE : LIGHT_BLUE_STAINED_GLASS); s.set(x, 7, z, PINK_CONCRETE); s.set(x, 13, z, CYAN_CONCRETE); continue; }
            if (Math.hypot(x - 8, z + 2) < 17) continue;                                  // the dome comes here
            if (carPark(x, z)) { s.set(x, 9, z, beam ? YELLOW_CONCRETE : GRAY_CONCRETE); if (Math.floorMod(x, 10) == 5 && Math.floorMod(z, 6) < 2) s.set(x, 8, z, SEA_LANTERN); }
            s.set(x, ROOF, z, beam ? WHITE_CONCRETE : LIGHT_BLUE_STAINED_GLASS);
            if (Math.floorMod(x, 10) == 0 && Math.floorMod(z, 10) == 0) { s.set(x, ROOF - 1, z, SEA_LANTERN); s.set(x, ROOF - 2, z, REDSTONE_LAMP); }
            if (Math.floorMod(x, 10) == 5 && Math.floorMod(z, 5) == 0) s.set(x, ROOF - 1, z, REDSTONE_LAMP);
        }
        for (int x = -24; x <= 40; x++) for (int z = -34; z <= 30; z++) {                   // a dome of glass above the fountain
            double d = Math.hypot(x - 8, z + 2);
            if (d >= 17.6) continue;
            int h = ROOF + (int) Math.round(Math.sqrt(Math.max(0, 17.6 * 17.6 - d * d)) * 0.7), down = ROOF + (int) Math.round(Math.sqrt(Math.max(0, 17.6 * 17.6 - (d + 1) * (d + 1))) * 0.7);
            boolean rib = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(z + 2, x - 8))), 30) < 4 || d < 2;
            for (int y = Math.min(h, down + 1); y <= h; y++) s.set(x, y, z, rib ? WHITE_CONCRETE : LIGHT_BLUE_STAINED_GLASS);
        }
    }

    private void road() {
        Material[] stripe = {PINK_CONCRETE, WHITE_CONCRETE, CYAN_CONCRETE, WHITE_CONCRETE, YELLOW_CONCRETE, WHITE_CONCRETE};
        for (int x = x1 + 1; x < x2; x++) for (int z = z1 + 1; z < z2; z++) {
            double d = d(x, z);
            if (d > WALL) continue;
            int i = at(x, z);
            if (d <= ROAD + 0.6) { s.set(x, 0, z, BLUE_ICE); continue; }
            boolean park = carPark(x, z);
            s.set(x, 1, z, park ? i / 3 % 2 == 0 ? YELLOW_CONCRETE : BLACK_CONCRETE : stripe[i / 4 % stripe.length]);
            if (d < 6.9) s.set(x, 2, z, i % 4 == 0 ? REDSTONE_LAMP : park ? BLACK_STAINED_GLASS : WHITE_STAINED_GLASS);
        }
        for (int z = STRAIGHT - 5; z <= STRAIGHT + 5; z++) s.set(0, 0, z, WHITE_CONCRETE);
        gantry(2, 8, k -> k % 2 == 0 ? BLACK_CONCRETE : SEA_LANTERN);
        for (int i : new int[]{by(44, 37), by(36, 3), by(28, -16), by(-38, -44), by(-35, 3)}) gantry(i, 9, k -> new Material[]{PINK_CONCRETE, YELLOW_CONCRETE, CYAN_CONCRETE}[k / 2 % 3]);
    }

    /** The square in the middle, with water that falls from a golden ball, palms and benches. */
    private void fountain() {
        int cx = 8, cz = -2;
        for (int x = cx - 14; x <= cx + 14; x++) for (int z = cz - 14; z <= cz + 14; z++) if (d(x, z) > WALL + 1) { double q = Math.hypot(x - cx, z - cz); s.set(x, 0, z, q % 4 < 1 ? PINK_TERRACOTTA : q > 9 ? WHITE_CONCRETE : SMOOTH_QUARTZ); }
        s.hoop(cx, 1, cz, 6, 1.2, QUARTZ_BLOCK); s.disc(cx, 0, cz, 5, SEA_LANTERN); s.disc(cx, 1, cz, 4.8, WATER);
        s.box(cx - 1, 1, cz - 1, cx + 1, 6, cz + 1, QUARTZ_PILLAR); s.hoop(cx, 5, cz, 3.5, 1.1, QUARTZ_BLOCK); s.blob(cx, 9, cz, 2.5, 2.5, 2.5, GOLD_BLOCK); s.set(cx, 12, cz, REDSTONE_LAMP);
        for (int k = 0; k < 8; k++) {
            int x = cx + (int) Math.round(Math.cos(k * Math.PI / 4) * 8.6), z = cz + (int) Math.round(Math.sin(k * Math.PI / 4) * 8.6);
            if (d(x, z) < WALL + 1) continue;
            s.set(x, 1, z, TERRACOTTA);
            if (k % 2 == 1) { person(x, 2, z); continue; }
            s.box(x, 2, z, x, 7, z, STRIPPED_JUNGLE_LOG);
            for (int a = 0; a < 8; a++) for (int n = 1; n <= 3; n++) s.set(x + (int) Math.round(Math.cos(a * Math.PI / 4) * n), 8 - n / 3, z + (int) Math.round(Math.sin(a * Math.PI / 4) * n), JUNGLE_LEAVES);
            s.set(x, 8, z, JUNGLE_LEAVES);
        }
    }

    private void person(int x, int h, int z) { s.set(x, h, z, SHIRTS[r.nextInt(SHIRTS.length)]); s.set(x, h + 1, z, HEADS[r.nextInt(HEADS.length)]); }

    /** The supermarket: long shelves full of colour, and tins as tall as a house. */
    private void shelves() {
        Material[] goods = {RED_CONCRETE, MELON, PUMPKIN, HAY_BLOCK, LIME_CONCRETE, YELLOW_CONCRETE, ORANGE_CONCRETE, BEEHIVE, PINK_CONCRETE, BLUE_CONCRETE, DRIED_KELP_BLOCK, HONEYCOMB_BLOCK};
        for (int x = 26; x < x2 - 1; x++) for (int z = -10; z <= 28; z++) {
            if (!market(x, z) || d(x, z) < WALL + 1.2 || Math.floorMod(x, 5) > 1) continue;
            if (Math.floorMod(z, 13) == 6) continue;
            for (int h = 1; h <= 6; h++) s.set(x, h, z, h % 2 == 1 ? WHITE_CONCRETE : goods[r.nextInt(goods.length)]);
            if (Math.floorMod(z, 4) == 0) s.set(x, 7, z, REDSTONE_LAMP);
        }
        for (int[] c : new int[][]{{72, 22, 0}, {45, 20, 1}, {73, 4, 2}}) if (d(c[0], c[1]) > WALL + 5.5) {
            s.box(c[0] - 5, 1, c[1] - 5, c[0] + 5, 8, c[1] + 5, AIR);
            Material m = new Material[]{RED_CONCRETE, LIME_CONCRETE, ORANGE_CONCRETE}[c[2]];
            for (int h = 1; h <= 12; h++) s.disc(c[0], h, c[1], 4.3, h == 1 || h == 12 ? IRON_BLOCK : h > 4 && h < 9 ? WHITE_CONCRETE : m);
        }
    }

    /** The car park: pillars, white lines and parked cars. */
    private void cars() {
        Material[] paint = {RED_CONCRETE, WHITE_CONCRETE, BLUE_CONCRETE, YELLOW_CONCRETE, LIME_CONCRETE, BLACK_CONCRETE, ORANGE_CONCRETE};
        for (int x = x1 + 3; x < -24; x += 5) for (int z = z1 + 3; z < -12; z += 9) {
            boolean free = true;
            for (int a = -1; a <= 4; a++) for (int b = -1; b <= 7; b++) if (d(x + a, z + b) < WALL + 0.8 || !carPark(x + a, z + b) || z + b > -10) free = false;
            if (!free) continue;
            for (int b = 0; b < 7; b++) s.set(x - 1, 0, z + b, WHITE_CONCRETE);
            if (r.nextInt(5) == 0) continue;
            Material m = paint[r.nextInt(paint.length)];
            s.box(x, 1, z, x + 2, 1, z + 5, m); s.box(x, 2, z + 1, x + 2, 2, z + 4, BLACK_STAINED_GLASS); s.box(x, 3, z + 2, x + 2, 3, z + 3, m);
            for (int b : new int[]{1, 4}) { s.set(x, 1, z + b, BLACK_CONCRETE); s.set(x + 2, 1, z + b, BLACK_CONCRETE); }
            s.set(x, 1, z, OCHRE_FROGLIGHT); s.set(x + 2, 1, z, OCHRE_FROGLIGHT); s.set(x, 1, z + 5, REDSTONE_BLOCK); s.set(x + 2, 1, z + 5, REDSTONE_BLOCK);
        }
        for (int x = -75; x < -24; x += 10) for (int z = -55; z < -10; z += 10) if (d(x, z) > WALL + 1) for (int h = 1; h < 9; h++) s.set(x, h, z, h < 4 ? (h & 1) == 0 ? BLACK_CONCRETE : YELLOW_CONCRETE : LIGHT_GRAY_CONCRETE);
    }

    private record Shop(String name, Material wall, Material sign, int thing) { }
    private static final Shop[] SHOPS = {new Shop("KMC SHOP", WHITE_CONCRETE, ORANGE_CONCRETE, 0), new Shop("CREEPER BURGER", BLACK_CONCRETE, RED_CONCRETE, 1), new Shop("DONUT WORLD", PINK_CONCRETE, MAGENTA_CONCRETE, 2),
            new Shop("BLOK & BOEK", BOOKSHELF, BROWN_CONCRETE, 3), new Shop("PIXEL TOYS", YELLOW_CONCRETE, LIME_CONCRETE, 4), new Shop("SNEAKER LAB", LIGHT_GRAY_CONCRETE, BLUE_CONCRETE, 5), new Shop("GELATO", LIGHT_BLUE_CONCRETE, PINK_CONCRETE, 6), new Shop("DIAMONDS", BLACK_CONCRETE, CYAN_CONCRETE, 7)};

    /** Two floors of shops against the outer walls and wherever there is room between the road, with people on the gallery. */
    private void shops() {
        int n = 0;
        for (int x = x1 + 2; x + 10 < x2; x += 11) for (int z = z1 + 2; z + 6 < z2; z += 8) {
            double free = 99;
            boolean other = false;
            for (int a = 0; a < 10; a++) for (int b = 0; b < 7; b++) { free = Math.min(free, d(x + a, z + b)); other |= carPark(x + a, z + b) || market(x + a, z + b) || Math.hypot(x + a - 8, z + b + 2) < 12; }
            if (other || free < WALL + 1.4) continue;
            Shop shop = SHOPS[n++ % SHOPS.length];
            int i = at(x + 5, z + 3);
            boolean south = line[i][1] > z + 3;                                            // the window looks at the road
            int front = south ? z + 6 : z, out = south ? 1 : -1;
            for (int a = 0; a < 10; a++) for (int b = 0; b < 7; b++) {
                boolean edge = a == 0 || a == 9 || b == 0 || b == 6;
                int pz = z + b;
                s.set(x + a, 7, pz, WHITE_CONCRETE);
                if (edge) s.box(x + a, 1, pz, x + a, 6, pz, shop.wall);
                if (pz == front && a > 0 && a < 9) { s.box(x + a, 1, pz, x + a, 4, pz, a == 4 || a == 5 ? AIR : GLASS); s.set(x + a, 5, pz, shop.sign); s.set(x + a, 6, pz, shop.sign); }
                if (edge) s.set(x + a, 8, pz, GLASS);
                else if (r.nextInt(12) == 0) person(x + a, 8, pz);
                else if (!edge && b % 3 == 1 && a % 3 == 1) s.set(x + a, 6, pz, SEA_LANTERN);
            }
            for (int a = 1; a < 9; a += 2) s.set(x + a, 1, south ? z + 2 : z + 4, shop.sign);
            thing(shop.thing, x + 5, 8, z + 3);
            sign(x + 5, 5.5, front + out * 0.62, 0, out, Math.min(1.9, 13.0 / shop.name.length()), shop.name);
            if (n % 3 == 0) flag(x + 1, 15, front, 0, out);
        }
    }

    /** On the roof of every shop stands what it sells, far too big. */
    private void thing(int what, int x, int h, int z) {
        switch (what) {
            case 1 -> { s.disc(x, h, z, 2.6, ORANGE_TERRACOTTA); s.disc(x, h + 1, z, 2.9, LIME_CONCRETE); s.disc(x, h + 2, z, 2.6, BROWN_CONCRETE); s.disc(x, h + 3, z, 2.9, YELLOW_CONCRETE); s.blob(x, h + 4, z, 2.8, 2.2, 2.8, ORANGE_TERRACOTTA); s.disc(x, h + 3, z, 2.9, YELLOW_CONCRETE); }
            case 2 -> { for (double a = 0; a < Math.PI * 2; a += 0.05) s.blob(x + Math.cos(a) * 2.8, h + 4 + Math.sin(a) * 2.8, z, 1.3, 1.3, 1.3, Math.floorMod((int) (a * 9), 5) == 0 ? LIGHT_BLUE_CONCRETE : PINK_CONCRETE); }
            case 3 -> { for (int k = 0; k < 4; k++) s.box(x - 3, h + k * 2, z - 2, x + 2 + k % 2, h + 1 + k * 2, z + 1, new Material[]{RED_CONCRETE, BLUE_CONCRETE, GREEN_CONCRETE, YELLOW_CONCRETE}[k]); }
            case 4 -> { s.blob(x, h + 2, z, 2.6, 2.8, 2.2, BROWN_WOOL); s.blob(x, h + 6, z, 2, 2, 2, BROWN_WOOL); for (int k = -1; k <= 1; k += 2) { s.set(x + k * 2, h + 8, z, BROWN_WOOL); s.set(x + k, h + 7, z - 2, BLACK_CONCRETE); s.set(x + k, h + 7, z + 2, BLACK_CONCRETE); } }
            case 5 -> { s.box(x - 4, h, z - 1, x + 3, h, z + 1, WHITE_CONCRETE); s.box(x - 4, h + 1, z - 1, x + 2, h + 2, z + 1, RED_CONCRETE); s.box(x - 4, h + 3, z - 1, x - 1, h + 5, z + 1, RED_CONCRETE); s.box(x, h + 3, z, x, h + 3, z, WHITE_CONCRETE); }
            case 6 -> { for (int k = 0; k < 5; k++) s.disc(x, h + k, z, 0.5 + k * 0.5, k % 2 == 0 ? ORANGE_TERRACOTTA : BROWN_TERRACOTTA); s.blob(x, h + 6, z, 2.7, 2.2, 2.7, PINK_CONCRETE); s.blob(x, h + 9, z, 1.9, 1.7, 1.9, WHITE_CONCRETE); s.set(x, h + 11, z, RED_CONCRETE); }
            case 7 -> { for (int k = -3; k <= 3; k++) s.disc(x, h + 3 + k, z, Math.max(0.5, 3 - Math.abs(k) * (k > 0 ? 1.1 : 0.9)), DIAMOND_BLOCK); }
            default -> { s.box(x - 2, h, z - 2, x + 2, h + 4, z + 2, ORANGE_CONCRETE); s.box(x - 2, h + 2, z - 2, x + 2, h + 2, z + 2, WHITE_CONCRETE); s.box(x, h, z - 2, x, h + 5, z + 2, WHITE_CONCRETE); }
        }
    }

    /** Toys beside the road on the north side: bricks, a duck and a row of skittles. */
    private void toys() {
        Material[] c = {RED_CONCRETE, YELLOW_CONCRETE, BLUE_CONCRETE, LIME_CONCRETE};
        for (int k = 0; k < 6; k++) {
            int x = -16 + k * 9, z = -31 + k % 2;
            if (d(x, z) < WALL + 4) continue;
            if (k == 2) { s.blob(x, 3, z, 3.3, 2.6, 2.6, YELLOW_CONCRETE); s.blob(x + 2, 7, z, 2, 2, 2, YELLOW_CONCRETE); s.box(x + 4, 7, z, x + 5, 7, z, ORANGE_CONCRETE); s.set(x + 3, 8, z + 1, BLACK_CONCRETE); s.set(x + 3, 8, z - 1, BLACK_CONCRETE); continue; }
            s.box(x - 3, 1, z - 1, x + 2, 3, z + 2, c[k % 4]);
            for (int a = -2; a <= 1; a += 3) for (int b = 0; b <= 1; b++) s.set(x + a, 4, z + b, c[k % 4]);
            s.box(x - 1, 4, z - 1, x + 2, 6, z + 2, c[(k + 1) % 4]); s.set(x, 7, z, c[(k + 1) % 4]); s.set(x + 1, 7, z + 1, c[(k + 1) % 4]);
        }
    }

    public void setUp(Circuit c) {
        setUp(c, 4, STRAIGHT, new double[]{0.13, 0.29, 0.45, 0.62, 0.78, 0.9}, new double[]{0.055, 0.52, 0.67}, new double[]{0.2, 0.38, 0.72, 0.95});
        sign(line[by(44, 37)][0] - 1.8, 10.5, 37, -1, 0, 3, "SUPERMARKT");
        sign(line[by(-38, -44)][0] + 1.8, 10.5, -44, 1, 0, 3, "P  PARKEREN");
        c.setSigns(java.util.List.copyOf(signs()));
        c.setScreen(spot(16, 15, 38, -1, 0));
        c.setPodium(spot(8, 1, 6, 0, 1));
        c.setIndoor(true);
    }
}
