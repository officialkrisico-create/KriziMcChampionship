package nl.kmc.bingo.lands;

import java.util.List;
import java.util.Locale;

/** The 25 lands: every square of the card is one of them, and its item can only be found there. */
public enum Land {
    FOREST("forest", "grass_block", "dirt", 3, true, "OAK_LOG:16<oak_log", "SWEET_BERRIES:8<sweet_berry_bush"),
    CHERRY("cherry_grove", "grass_block", "dirt", 3, false, "CHERRY_LOG:16<cherry_log", "PINK_PETALS:8<pink_petals"),
    DESERT("desert", "sand", "sandstone", 3, false, "CACTUS:6<cactus", "DEAD_BUSH:6<dead_bush"),
    BADLANDS("badlands", "red_sand", "red_sandstone", 2, false, "ORANGE_TERRACOTTA:16<orange_terracotta", "RAW_GOLD:6<gold_ore"),
    SNOW("snowy_plains", "snow_block", "packed_ice", 4, false, "SNOWBALL:16<snow_block", "BLUE_ICE:6<blue_ice"),
    JUNGLE("jungle", "grass_block", "dirt", 4, true, "JUNGLE_LOG:16<jungle_log", "MELON:4<melon"),
    BAMBOO("bamboo_jungle", "podzol", "dirt", 2, false, "BAMBOO:24<bamboo", "BAMBOO_BLOCK:8<bamboo_block"),
    MUSHROOM("mushroom_fields", "mycelium", "dirt", 3, false, "RED_MUSHROOM_BLOCK:12<red_mushroom_block", "BROWN_MUSHROOM:6<brown_mushroom"),
    CRYSTAL("stony_peaks", "calcite", "tuff", 4, false, "AMETHYST_BLOCK:12<amethyst_block", "AMETHYST_CLUSTER:5<amethyst_cluster"),
    VOLCANO("basalt_deltas", "smooth_basalt", "blackstone", 2, false, "MAGMA_BLOCK:10<magma_block", "GILDED_BLACKSTONE:6<gilded_blackstone"),
    CRIMSON("crimson_forest", "crimson_nylium", "netherrack", 3, false, "CRIMSON_STEM:16<crimson_stem", "GLOWSTONE:8<glowstone"),
    WARPED("warped_forest", "warped_nylium", "netherrack", 3, false, "WARPED_STEM:16<warped_stem", "SHROOMLIGHT:6<shroomlight"),
    END("the_end", "end_stone", "end_stone", 3, false, "PURPUR_BLOCK:12<purpur_block", "CHORUS_FRUIT:8<chorus_plant"),
    FARM("plains", "grass_block", "dirt", 0, true, "WHEAT:16<wheat", "CARROT:12<carrots", "POTATO:12<potatoes"),
    PUMPKIN("old_growth_pine_taiga", "podzol", "dirt", 2, false, "PUMPKIN:6<pumpkin", "HAY_BLOCK:6<hay_block"),
    LAGOON("warm_ocean", "sand", "sand", 0, false, "KELP:8<kelp,kelp_plant", "BUBBLE_CORAL_BLOCK:6<bubble_coral_block", "FIRE_CORAL_BLOCK:6<fire_coral_block"),
    TEMPLE("deep_ocean", "dark_prismarine", "prismarine", 0, false, "PRISMARINE_BRICKS:14<prismarine_bricks", "SEA_LANTERN:6<sea_lantern"),
    SWAMP("mangrove_swamp", "mud", "mud", 1, false, "LILY_PAD:6<lily_pad", "MANGROVE_LOG:12<mangrove_log"),
    MINE("windswept_hills", "stone", "stone", 2, false, "COAL:12<coal_ore", "RAW_IRON:8<iron_ore", "RAW_COPPER:12<copper_ore"),
    GEMS("meadow", "grass_block", "stone", 3, true, "DIAMOND:3<diamond_ore", "EMERALD:3<emerald_ore", "LAPIS_LAZULI:8<lapis_ore"),
    BONES("soul_sand_valley", "soul_sand", "soul_soil", 2, false, "BONE_BLOCK:12<bone_block", "SKELETON_SKULL:2<skeleton_skull"),
    SCULK("deep_dark", "sculk", "deepslate", 3, false, "SCULK:16<sculk", "SCULK_SENSOR:3<sculk_sensor"),
    CANDY("cherry_grove", "pink_concrete", "white_concrete", 3, false, "PINK_WOOL:12<pink_wool", "LIME_WOOL:12<lime_wool", "LIGHT_BLUE_WOOL:12<light_blue_wool"),
    HONEY("sunflower_plains", "grass_block", "dirt", 2, true, "HONEYCOMB_BLOCK:10<honeycomb_block", "HONEY_BLOCK:6<honey_block"),
    LIBRARY("plains", "grass_block", "dirt", 1, true, "BOOK:6<bookshelf", "CANDLE:4<candle");

    /** What a square of this land can ask for: the item, how many, and the blocks that give it (one a block). */
    public record Find(String item, int amount, List<String> from) { }

    public final String biome, top, under;
    public final int hills;
    /** Do the seasons change the colour of this land? */
    public final boolean seasons;
    public final List<Find> finds;

    Land(String biome, String top, String under, int hills, boolean seasons, String... finds) {
        this.biome = biome; this.top = top; this.under = under; this.hills = hills; this.seasons = seasons;
        this.finds = java.util.Arrays.stream(finds).map(s -> {
            String[] a = s.split("[:<]");
            return new Find(a[0], Integer.parseInt(a[1]), List.of(a[2].split(",")));
        }).toList();
    }

    public String key() { return "bingo.land." + name().toLowerCase(Locale.ROOT); }

    /** The item that this block gives here, or null. */
    public Find findFrom(String block) {
        for (Find f : finds) if (f.from().contains(block)) return f;
        return null;
    }
}
