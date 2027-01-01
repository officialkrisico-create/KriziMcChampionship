package nl.kmc.crafting;

import org.bukkit.Material;

import java.util.ArrayList;
import java.util.List;

import static org.bukkit.Material.*;

/**
 * What a workshop is made of: one list of boxes per part. Part 0 is the shed a team starts with, every finished order adds the next one.
 * After the last part the workshop turns to gold, part by part. Sizes in blocks, places from the delivery block (see {@link Plot}).
 */
final class Blueprint {

    /** The plot behind the delivery block. */
    static final int HALF = 6, FRONT = 2, BACK = 10;

    /** What moves about a box: nothing, the press, a wheel (turns round z), the crane or the globe (turn round y), the belt. */
    enum Move { NONE, PRESS, WHEEL, WHEEL_BACK, CRANE, GLOBE, BELT, LEVEL }

    /** {@code roll} leans the box over (round z), {@code trim} is a box in the colour of the team that turns to gold later. */
    record Box(Material material, double x, double y, double z, double w, double h, double l, double roll, boolean trim, Move move) { }

    /** The point the moving parts turn round. */
    static final double[] WHEEL_1 = {-2.15, 2.0, 2.85}, WHEEL_2 = {-3.45, 3.0, 2.85}, CRANE = {-5.2, 7.2, 3.2}, GLOBE = {0, 12.6, 7};
    static final double[] PLATE = {0, 1.12, 2.7}, FUNNEL = {0, 3.6, 4.6}, BELT_END = {4.4, 1.3, 2.7}, CHIMNEY = {-4.6, 6.6, 6.2};

    static final int PARTS = 11;

    private final List<Box> out = new ArrayList<>();

    static List<Box> part(int n) { Blueprint b = new Blueprint(); b.draw(n); return List.copyOf(b.out); }

    private void box(Material m, double x, double y, double z, double w, double h, double l) { out.add(new Box(m, x, y, z, w, h, l, 0, false, Move.NONE)); }
    private void trim(double x, double y, double z, double w, double h, double l) { out.add(new Box(WHITE_CONCRETE, x, y, z, w, h, l, 0, true, Move.NONE)); }
    private void move(Move v, Material m, double x, double y, double z, double w, double h, double l, double roll) { out.add(new Box(m, x, y, z, w, h, l, roll, false, v)); }

    private void draw(int n) {
        switch (n) {
            case 0 -> {                                                      // the machine: body, funnel, plate and press
                box(POLISHED_DEEPSLATE, 0, 1.4, 4.6, 3.2, 2.8, 2.6);
                trim(0, 0.25, 4.6, 3.5, 0.5, 2.9);
                trim(0, 2.75, 4.6, 3.4, 0.25, 2.8);
                box(IRON_BLOCK, 0, 3.05, 4.6, 1.5, 0.5, 1.5);
                box(IRON_BLOCK, 0, 3.4, 4.6, 2.2, 0.35, 2.2);
                box(BLACK_CONCRETE, 0, 3.52, 4.6, 1.8, 0.14, 1.8);
                box(SMOOTH_STONE, 0, 0.98, 2.7, 2.2, 0.28, 1.3);
                box(POLISHED_BLACKSTONE, -0.85, 0.42, 2.7, 0.3, 0.84, 1);
                box(POLISHED_BLACKSTONE, 0.85, 0.42, 2.7, 0.3, 0.84, 1);
                box(IRON_BLOCK, 0, 3.05, 3, 0.9, 0.5, 1);
                move(Move.PRESS, LIGHT_GRAY_CONCRETE, 0, 2.95, 2.7, 0.35, 1.2, 0.35, 0);
                move(Move.PRESS, ANVIL_LOOK, 0, 2.35, 2.7, 1.5, 0.5, 1.1, 0);
            }
            case 1 -> {                                                      // the belt to the customer
                box(BLACK_CONCRETE, 2.9, 0.98, 2.7, 3.6, 0.2, 1);
                box(IRON_BLOCK, 2.9, 1.02, 2.15, 3.6, 0.34, 0.12);
                box(IRON_BLOCK, 2.9, 1.02, 3.25, 3.6, 0.34, 0.12);
                for (double x : new double[]{1.6, 4.4}) box(POLISHED_BLACKSTONE, x, 0.44, 2.7, 0.25, 0.88, 0.9);
                for (int i = 0; i < 4; i++) move(Move.BELT, YELLOW_CONCRETE, 1.4 + i * 0.9, 1.1, 2.7, 0.16, 0.03, 0.9, 0);
            }
            case 2 -> {                                                      // two wheels that grip into each other
                for (int i = 0; i < 4; i++) move(Move.WHEEL, WAXED_COPPER_BLOCK, WHEEL_1[0], WHEEL_1[1], WHEEL_1[2], 2.3, 0.4, 0.3, i * Math.PI / 4);
                move(Move.WHEEL, IRON_BLOCK, WHEEL_1[0], WHEEL_1[1], WHEEL_1[2] - 0.05, 0.7, 0.7, 0.5, 0.4);
                for (int i = 0; i < 4; i++) move(Move.WHEEL_BACK, GOLD_BLOCK, WHEEL_2[0], WHEEL_2[1], WHEEL_2[2] + 0.05, 1.6, 0.32, 0.28, i * Math.PI / 4 + Math.PI / 8);
                box(POLISHED_DEEPSLATE, -2.6, 1.3, 3.6, 2.2, 0.4, 1.2);
                box(POLISHED_BLACKSTONE, -3.4, 0.6, 3.6, 0.4, 1.2, 0.8);
            }
            case 3 -> {                                                      // the oven with its chimney
                box(BRICKS, -4.6, 1.5, 6.4, 2.6, 3, 2.8);
                trim(-4.6, 3.1, 6.4, 2.9, 0.3, 3.1);
                box(MAGMA_BLOCK, -4.6, 1.2, 4.96, 1.5, 1.1, 0.1);
                for (double x : new double[]{-5, -4.6, -4.2}) box(BLACK_CONCRETE, x, 1.2, 4.9, 0.1, 1.2, 0.1);
                box(DEEPSLATE_BRICKS, -4.6, 4.8, 6.2, 0.9, 3.4, 0.9);
                trim(-4.6, 6.4, 6.2, 1.2, 0.35, 1.2);
            }
            case 4 -> {                                                      // the tank; the paint in it goes up and down
                box(POLISHED_BLACKSTONE, 4.3, 0.3, 6.6, 2.6, 0.6, 2.6);
                box(LIGHT_GRAY_STAINED_GLASS, 4.3, 2.6, 6.6, 2.2, 4, 2.2);
                out.add(new Box(WHITE_CONCRETE, 4.3, 0.65, 6.6, 1.9, 3.2, 1.9, 0, true, Move.LEVEL));
                box(WAXED_COPPER_BLOCK, 4.3, 4.75, 6.6, 2.5, 0.35, 2.5);
                box(WAXED_COPPER_BLOCK, 4.3, 5.05, 6.6, 1.2, 0.3, 1.2);
            }
            case 5 -> {                                                      // pipes from the oven through the machine to the tank
                box(WAXED_CUT_COPPER, -2.4, 2.4, 6.9, 2, 0.45, 0.45);
                box(WAXED_CUT_COPPER, 0, 2.4, 6.9, 3, 0.45, 0.45);
                box(WAXED_CUT_COPPER, 0, 2.4, 6.3, 0.45, 0.45, 1);
                box(WAXED_CUT_COPPER, 1.6, 4, 6.9, 0.45, 3.4, 0.45);
                box(WAXED_CUT_COPPER, 3, 5.6, 6.9, 3.2, 0.45, 0.45);
                box(WAXED_CUT_COPPER, 4.3, 5.4, 6.8, 0.45, 0.6, 0.45);
                for (double x : new double[]{-1.7, 1.6}) box(GOLD_BLOCK, x, 2.4, 6.9, 0.25, 0.65, 0.65);
            }
            case 6 -> {                                                      // the crane swings over the plot
                box(YELLOW_CONCRETE, CRANE[0], 3.5, CRANE[2], 0.55, 7, 0.55);
                box(POLISHED_BLACKSTONE, CRANE[0], 0.15, CRANE[2], 1.3, 0.3, 1.3);
                move(Move.CRANE, YELLOW_CONCRETE, 1.7, 0, 0, 5.6, 0.4, 0.4, 0);
                move(Move.CRANE, POLISHED_BLACKSTONE, -1.2, -0.1, 0, 0.8, 0.8, 0.8, 0);
                move(Move.CRANE, BLACK_CONCRETE, 4, -0.9, 0, 0.08, 1.5, 0.08, 0);
                move(Move.CRANE, BARREL, 4, -1.95, 0, 0.8, 0.8, 0.8, 0);
            }
            case 7 -> {                                                      // the hall on top, with light behind the windows
                for (double x : new double[]{-2.8, 2.8}) for (double z : new double[]{5.6, 9.2}) box(DEEPSLATE_BRICKS, x, 3, z, 0.5, 6, 0.5);
                box(POLISHED_DEEPSLATE, 0, 6.1, 7.4, 6.6, 0.3, 4.4);
                box(STONE_BRICKS, 0, 7.6, 7.4, 6, 2.8, 3.8);
                for (double x : new double[]{-1.9, 0, 1.9}) box(OCHRE_FROGLIGHT, x, 7.7, 5.48, 1.2, 1.4, 0.1);
                trim(0, 6.4, 7.4, 6.2, 0.35, 4);
            }
            case 8 -> {                                                      // the saw-tooth roof with two pipes
                for (double x : new double[]{-2, 0, 2}) out.add(new Box(WHITE_CONCRETE, x, 9.55, 7.4, 2.35, 0.25, 4.1, 0.55, true, Move.NONE));
                for (double x : new double[]{-2.95, -0.95, 1.05}) box(SEA_LANTERN, x + 1.9, 9.45, 7.4, 0.15, 1.15, 3.7);
                for (double x : new double[]{-2.4, 2.4}) box(IRON_BLOCK, x, 10.6, 8.7, 0.6, 2.6, 0.6);
            }
            case 9 -> {                                                      // flags and rows of light
                for (double x : new double[]{-5.8, 5.8}) { box(GOLD_BLOCK, x, 3, 2.4, 0.18, 6, 0.18); trim(x + (x < 0 ? 0.75 : -0.75), 5.2, 2.4, 1.4, 1.5, 0.08); }
                for (int i = 0; i < 6; i++) box(i % 2 == 0 ? OCHRE_FROGLIGHT : VERDANT_FROGLIGHT, -2.5 + i, 6.12, 5.1, 0.35, 0.35, 0.2);
                trim(0, 4.35, 3.35, 3.4, 0.8, 0.2);
                box(GOLD_BLOCK, 0, 4.35, 3.22, 2.8, 0.2, 0.1);
            }
            case 10 -> {                                                     // the golden globe
                box(GOLD_BLOCK, GLOBE[0], 10.8, GLOBE[2], 0.4, 1.6, 0.4);
                for (int i = 0; i < 3; i++) move(Move.GLOBE, GOLD_BLOCK, 0, 0, 0, i == 0 ? 1.9 : 1.35, i == 1 ? 1.9 : 1.35, i == 2 ? 1.9 : 1.35, 0);
                move(Move.GLOBE, OCHRE_FROGLIGHT, 0, 0, 0, 1.6, 1.6, 1.6, 0);
                move(Move.GLOBE, LIGHT_BLUE_STAINED_GLASS, 0, 0, 0, 3.6, 0.15, 3.6, 0.35);
            }
            default -> throw new IllegalArgumentException("part " + n);
        }
    }

    private static final Material ANVIL_LOOK = NETHERITE_BLOCK;

    // ── What the machine does with a thing ────────────────────────────────────

    /** Metal is melted, wood and stone are pressed, the rest is packed. */
    enum Work { MELT, PRESS, PACK }

    static Work work(String item) {
        for (String s : new String[]{"IRON", "GOLD", "DIAMOND", "BUCKET", "SHIELD", "HOPPER", "ANVIL", "CLOCK", "EMERALD", "CROSSBOW", "NETHERITE", "COPPER"}) if (item.contains(s)) return Work.MELT;
        for (String s : new String[]{"BREAD", "CARPET", "BED", "PAINTING", "BOOK", "FIREWORK", "APPLE", "CARROT", "JUKEBOX", "WOOL", "PAPER", "ENCHANTING"}) if (item.contains(s)) return Work.PACK;
        return Work.PRESS;
    }
}
