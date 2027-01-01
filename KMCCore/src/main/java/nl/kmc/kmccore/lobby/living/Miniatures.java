package nl.kmc.kmccore.lobby.living;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Every game as a little arena of three by three blocks: the monument of a played game in the lobby, and the islands that rise in the opening. */
public final class Miniatures {

    private static final Map<String, List<Piece>> ALL = new HashMap<>();

    private static void add(String game, String model) { ALL.put(game, Piece.model(model)); }

    static {
        add("team_skywars", """
                GRASS_BLOCK 0 1.5 0 1.4 0.35 1.4
                DIRT 0 1.15 0 1 0.35 1
                OAK_LOG 0 1.85 0 0.2 0.7 0.2
                OAK_LEAVES 0 2.35 0 0.9 0.6 0.9
                GRASS_BLOCK -1.15 0.7 0.6 0.7 0.3 0.7
                CHEST -1.15 1 0.6 0.35 0.35 0.35
                GRASS_BLOCK 1.1 0.9 -0.6 0.7 0.3 0.7
                WHITE_WOOL 0.5 1.2 -0.3 0.7 0.1 0.2 0 30 0
                TNT 1.1 1.2 -0.6 0.3 0.3 0.3""");
        add("tgttos", """
                SANDSTONE -1.2 0 0 0.6 1 2.4
                GOLD_BLOCK 1.2 0 0 0.6 1.3 2.4
                WATER 0 0 0 1.8 0.3 2.4
                LIME_CONCRETE -0.55 0.7 0.5 0.4 0.15 0.4
                LIGHT_BLUE_CONCRETE 0 0.85 -0.2 0.4 0.15 0.4
                MAGENTA_CONCRETE 0.55 1 0.4 0.4 0.15 0.4
                WHITE_CONCRETE 1.2 1.3 0 0.5 0.45 0.35
                YELLOW_CONCRETE 1.2 1.5 0.25 0.16 0.12 0.16
                RED_CONCRETE 1.2 1.75 0 0.12 0.14 0.3""");
        add("quake_craft", """
                BLACK_CONCRETE 0 0 0 2.8 0.3 2.8
                CYAN_CONCRETE 0 0.3 0 2.5 0.04 0.1
                CYAN_CONCRETE 0 0.3 0 0.1 0.04 2.5
                GRAY_CONCRETE -0.8 0.3 -0.8 0.6 1.6 0.6
                ORANGE_CONCRETE -0.8 1.9 -0.8 0.7 0.08 0.7
                GRAY_CONCRETE 0.8 0.3 0.8 0.6 1 0.6
                CYAN_CONCRETE 0.8 1.3 0.8 0.7 0.08 0.7
                REDSTONE_BLOCK 0 1.5 0 0.09 0.09 2.9 12 45 0""");
        add("adventure_escape", """
                STONE 0 0 0 2.6 0.6 2.6
                STONE -0.4 0.6 -0.3 1.6 0.8 1.6
                GRASS_BLOCK -0.4 1.4 -0.3 1.6 0.15 1.6
                STONE -0.6 1.5 -0.5 0.8 0.9 0.8
                SNOW_BLOCK -0.6 2.4 -0.5 0.84 0.2 0.84
                ORANGE_CONCRETE 0.9 0.65 0.9 0.5 0.1 1.5 0 50 0
                SLIME_BLOCK 0.9 0.6 -0.9 0.5 0.3 0.5
                RED_CONCRETE -0.6 2.6 -0.5 0.06 0.7 0.06
                YELLOW_CONCRETE -0.35 2.95 -0.5 0.5 0.3 0.05""");
        add("skybound_sprint", """
                YELLOW_CONCRETE -1 0 0.8 0.7 0.5 0.7
                RED_CONCRETE -0.2 0.5 0.9 0.5 0.15 0.5
                BLUE_CONCRETE 0.7 0.9 0.6 0.5 0.15 0.5
                RED_CONCRETE 0.9 1.3 -0.3 0.5 0.15 0.5
                BLUE_CONCRETE 0.2 1.7 -0.9 0.5 0.15 0.5
                YELLOW_CONCRETE -0.7 1.9 -0.7 0.8 0.2 0.8
                WHITE_CONCRETE -0.7 2.1 -0.7 0.15 0.8 0.15
                RED_CONCRETE -0.7 2.5 -0.7 1.6 0.16 0.16 0 25 0
                WATER 0 0 0 2.6 0.15 2.6""");
        add("spleef_teams", """
                SNOW_BLOCK -0.7 1.6 -0.7 1.3 0.2 1.3
                SNOW_BLOCK 0.7 1.6 -0.7 1.3 0.2 1.3
                SNOW_BLOCK -0.7 1.6 0.7 1.3 0.2 1.3
                PACKED_ICE 0 0.8 0 2.7 0.2 2.7
                MAGMA_BLOCK 0 0 0 2.7 0.3 2.7
                IRON_BLOCK 0.8 1.15 0.8 0.35 0.45 0.1 20 30 0
                STRIPPED_OAK_LOG 0.8 1.6 0.95 0.1 0.9 0.1 20 30 0""");
        add("bingo_teams", """
                GRASS_BLOCK 0 0 0 2.4 0.3 1.6
                WHITE_CONCRETE 0 0.6 0 2.2 2.2 0.15
                RED_CONCRETE -0.7 2.05 0.1 0.6 0.6 0.1
                YELLOW_CONCRETE 0 1.4 0.1 0.6 0.6 0.1
                LIME_CONCRETE 0.7 0.75 0.1 0.6 0.6 0.1
                LIGHT_BLUE_CONCRETE 0.7 2.05 0.1 0.6 0.6 0.1
                LIGHT_GRAY_CONCRETE -0.7 0.75 0.1 0.6 0.6 0.1
                LIGHT_GRAY_CONCRETE -0.7 1.4 0.1 0.6 0.6 0.1
                LIGHT_GRAY_CONCRETE 0.7 1.4 0.1 0.6 0.6 0.1""");
        add("tnt_tag", """
                RED_CONCRETE 0 0 0 2.6 0.25 2.6
                TNT 0 0.3 0 1.5 1.5 1.5 0 20 0
                BLACK_CONCRETE 0 1.8 0 0.12 0.5 0.12 0 0 20
                SHROOMLIGHT -0.15 2.25 0 0.3 0.3 0.3 45 45 0
                ORANGE_CONCRETE 1 0.25 1 0.3 0.5 0.3
                ORANGE_CONCRETE -1 0.25 1 0.3 0.5 0.3
                ORANGE_CONCRETE 1 0.25 -1 0.3 0.5 0.3
                ORANGE_CONCRETE -1 0.25 -1 0.3 0.5 0.3""");
        add("block_party", """
                BLACK_CONCRETE 0 0 0 2.8 0.2 2.8
                MAGENTA_CONCRETE -0.9 0.2 -0.9 0.85 0.15 0.85
                CYAN_CONCRETE 0 0.2 -0.9 0.85 0.15 0.85
                YELLOW_CONCRETE 0.9 0.2 -0.9 0.85 0.15 0.85
                LIME_CONCRETE -0.9 0.2 0 0.85 0.15 0.85
                ORANGE_CONCRETE 0.9 0.2 0 0.85 0.15 0.85
                BLUE_CONCRETE -0.9 0.2 0.9 0.85 0.15 0.85
                RED_CONCRETE 0 0.2 0.9 0.85 0.15 0.85
                LIGHT_GRAY_CONCRETE 0 2.3 0 0.05 0.7 0.05
                GLASS 0 1.5 0 0.9 0.9 0.9 35 45 0
                DIAMOND_BLOCK 0 1.6 0 0.7 0.7 0.7""");
        add("hole_in_the_wall", """
                LIGHT_BLUE_CONCRETE 0 0 0 2.6 0.3 2.6
                LIME_CONCRETE -1 0.3 -0.6 0.7 2.2 0.3
                LIME_CONCRETE 1 0.3 -0.6 0.7 2.2 0.3
                LIME_CONCRETE 0 1.8 -0.6 1.4 0.7 0.3
                LIME_CONCRETE 0.4 0.3 -0.6 0.5 0.7 0.3
                PINK_CONCRETE -0.2 0.3 0.6 0.35 0.8 0.25
                PINK_CONCRETE -0.2 1.1 0.6 0.35 0.35 0.35""");
        add("formula_mc", """
                GRAY_CONCRETE 0 0 0 2.6 0.2 2.6
                WHITE_CONCRETE 1.15 0.2 0 0.25 0.1 2.6
                RED_CONCRETE -1.15 0.2 0 0.25 0.1 2.6
                RED_CONCRETE 0 0.45 0 0.5 0.3 1.7
                RED_CONCRETE 0 0.4 1 1.1 0.1 0.3
                RED_CONCRETE 0 0.95 -0.85 1.1 0.1 0.35
                BLACK_CONCRETE 0.5 0.25 0.6 0.3 0.45 0.45
                BLACK_CONCRETE -0.5 0.25 0.6 0.3 0.45 0.45
                BLACK_CONCRETE 0.5 0.25 -0.6 0.3 0.5 0.5
                BLACK_CONCRETE -0.5 0.25 -0.6 0.3 0.5 0.5
                YELLOW_CONCRETE 0 0.75 -0.05 0.25 0.25 0.25""");
        add("knockout_kings", """
                QUARTZ_BLOCK 0 0 0 2.6 0.4 2.6
                RED_CONCRETE 0 0.4 0 1.6 0.06 1.6 0 45 0
                IRON_BLOCK 1.1 0.4 1.1 0.15 0.9 0.15
                IRON_BLOCK -1.1 0.4 1.1 0.15 0.9 0.15
                IRON_BLOCK 1.1 0.4 -1.1 0.15 0.9 0.15
                IRON_BLOCK -1.1 0.4 -1.1 0.15 0.9 0.15
                GOLD_BLOCK 0 1.4 0 1.1 0.3 1.1
                GOLD_BLOCK 0.45 1.7 0.45 0.2 0.4 0.2
                GOLD_BLOCK -0.45 1.7 0.45 0.2 0.4 0.2
                GOLD_BLOCK 0.45 1.7 -0.45 0.2 0.4 0.2
                GOLD_BLOCK -0.45 1.7 -0.45 0.2 0.4 0.2""");
        add("crafting_countdown", """
                CRAFTING_TABLE -0.6 0 0.3 1.1 1.1 1.1
                FURNACE 0.7 0 0.2 1 1 1
                SPRUCE_PLANKS 0 0 -0.9 2.6 2.2 0.3
                WHITE_CONCRETE 0 1.3 -0.7 0.9 0.9 0.1
                BLACK_CONCRETE 0 1.7 -0.63 0.08 0.4 0.05
                BLACK_CONCRETE 0.13 1.7 -0.63 0.35 0.08 0.05
                RED_CONCRETE 0 2.2 -0.6 2.8 0.2 0.9 20 0 0""");
        add("chaos_carousel", """
                PINK_CONCRETE 0 0.3 0 2.4 0.25 2.4
                WHITE_CONCRETE 0 0.3 0 2.38 0.27 2.38 0 45 0
                YELLOW_CONCRETE 0 0 0 1 0.3 1
                PURPLE_CONCRETE 0 1.3 0 0.9 0.6 0.9
                PINK_CONCRETE 0 1.9 0 1.1 0.15 1.1 0 45 0
                RED_CONCRETE 0 2.2 0 0.7 0.6 0.5
                WHITE_CONCRETE -0.17 2.5 0.26 0.2 0.16 0.06
                WHITE_CONCRETE 0.17 2.5 0.26 0.2 0.16 0.06
                BLACK_CONCRETE 0 2.3 0.26 0.4 0.07 0.06""");
        add("pyro_panic", """
                BLACKSTONE 0 0 0 2.4 0.9 2.4
                POLISHED_BLACKSTONE_BRICKS 0 0.9 0 2.6 0.15 2.6
                RED_CONCRETE -0.6 1.1 0 0.3 1 0.3 0 0 12
                YELLOW_CONCRETE 0 1.1 0.3 0.3 1.2 0.3
                LIGHT_BLUE_CONCRETE 0.6 1.1 -0.2 0.3 0.9 0.3 0 0 -12
                SHROOMLIGHT 0 2.7 0 0.25 0.25 0.25 45 45 0
                MAGENTA_CONCRETE 0.6 2.5 0.2 0.18 0.18 0.18 45 0 45
                LIME_CONCRETE -0.6 2.6 -0.2 0.18 0.18 0.18 45 0 45""");
        add("laser_logic", """
                DEEPSLATE_TILES 0 0 0 2.6 0.3 2.6
                GOLD_BLOCK -1 0.3 -1 0.4 0.8 0.4
                REDSTONE_BLOCK -0.05 0.8 -1 1.9 0.1 0.1
                LIGHT_BLUE_STAINED_GLASS 0.9 0.3 -1 0.1 1 0.7 0 45 0
                REDSTONE_BLOCK 0.9 0.8 0 0.1 0.1 1.9
                TARGET 0.9 0.3 1 0.7 0.9 0.5""");
        add("blockball", """
                LIME_CONCRETE 0 0 0 1.8 0.2 2.8
                WHITE_CONCRETE 0 0.2 0 1.8 0.03 0.08
                WHITE_CONCRETE -0.5 0.2 -1.25 0.1 0.7 0.1
                WHITE_CONCRETE 0.5 0.2 -1.25 0.1 0.7 0.1
                WHITE_CONCRETE 0 0.85 -1.25 1.1 0.1 0.1
                WHITE_CONCRETE -0.5 0.2 1.25 0.1 0.7 0.1
                WHITE_CONCRETE 0.5 0.2 1.25 0.1 0.7 0.1
                WHITE_CONCRETE 0 0.85 1.25 1.1 0.1 0.1
                WHITE_CONCRETE 0 0.25 0 0.6 0.6 0.6 20 30 0
                BLACK_CONCRETE 0 0.35 0 0.63 0.3 0.3 20 30 0""");
    }

    /** A game without a model of its own (made later, by somebody else) gets a question mark. */
    private static final List<Piece> OTHER = Piece.model("""
            GOLD_BLOCK 0 0.4 0 0.4 0.4 0.4
            GOLD_BLOCK 0 1 0 0.4 0.6 0.4
            GOLD_BLOCK 0.35 1.5 0 0.6 0.4 0.4
            GOLD_BLOCK 0.6 1.8 0 0.4 0.6 0.4
            GOLD_BLOCK 0 2.3 0 1.2 0.4 0.4
            GOLD_BLOCK -0.6 1.9 0 0.4 0.5 0.4""");

    /** The stone it stands on in the lobby. */
    static final List<Piece> PEDESTAL = Piece.model("""
            POLISHED_ANDESITE 0 0 0 3.3 0.3 3.3
            TEAM 0 0.3 0 3 0.15 3
            CHISELED_STONE_BRICKS 0 0.45 0 2.8 0.35 2.8""");

    private Miniatures() { }

    public static List<Piece> of(String gameId) { return ALL.getOrDefault(gameId, OTHER); }

    /** What is shown for a game that has to stay a surprise. */
    public static List<Piece> secret() { return OTHER; }

    public static Set<String> games() { return ALL.keySet(); }
}
