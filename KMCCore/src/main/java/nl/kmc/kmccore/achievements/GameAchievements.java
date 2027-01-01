package nl.kmc.kmccore.achievements;

import org.bukkit.Material;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Two achievements per game: one for winning it, and one for the thing that game is about. The second one counts an action of
 * {@link nl.kmc.core.points.PointActions}, so a game does not have to know about achievements.
 */
public final class GameAchievements {

    /** @param action the key of the action that counts; @param times how often it has to be done, over all tournaments together */
    record Special(String game, String action, int times) { }

    private static final Map<String, Special> SPECIAL = new LinkedHashMap<>();
    private static final Map<String, Achievement> ALL = new LinkedHashMap<>();

    static {
        game("hole_in_the_wall", "Hole in the Wall", Material.BRICKS, "Human Tetris",
                "streak10", 1, "Wall Dancer", "Haal 10 muren achter elkaar in Hole in the Wall", false, Material.LEATHER_BOOTS);
        game("block_party", "Block Party", Material.JUKEBOX, "Dancing Star",
                "clutch", 5, "Last Second", "Haal 5 keer op het nippertje de goede kleur in Block Party", false, Material.CLOCK);
        game("spleef_teams", "Spleef", Material.SNOW_BLOCK, "Ice Cold",
                "drop", 10, "Trapdoor", "Laat 10 tegenstanders vallen in Spleef", false, Material.DIAMOND_SHOVEL);
        game("tnt_tag", "TNT Tag", Material.TNT, "Bomb Squad",
                "buzzer", 1, "Hot Potato", "Geef de TNT door in de allerlaatste seconde", true, Material.FIRE_CHARGE);
        game("pyro_panic", "Pyro Panic", Material.FIREWORK_ROCKET, "Fireproof",
                "gold", 3, "Golden Shower", "Overleef 3 gouden rondes in Pyro Panic", false, Material.GOLD_INGOT);
        game("chaos_carousel", "Chaos Carousel", Material.SLIME_BLOCK, "Ringmaster",
                "three", 5, "Rule Juggler", "Overleef in Chaos Carousel 5 keer drie regels tegelijk", false, Material.COMPARATOR);
        game("knockout_kings", "Knockout Kings", Material.GOLDEN_HELMET, "King of the Hill",
                "double", 1, "Two Birds", "Sla twee spelers snel achter elkaar van de vloer in Knockout Kings", false, Material.STICK);
        game("team_skywars", "SkyWars", Material.ELYTRA, "Sky Lord",
                "void", 3, "Mind the Gap", "Sla 3 tegenstanders de diepte in bij SkyWars", false, Material.FISHING_ROD);
        game("quake_craft", "Quake Craft", Material.NETHERITE_HOE, "Grid Master",
                "triple", 1, "Railgunner", "Schiet 3 spelers snel achter elkaar in Quake Craft", true, Material.REDSTONE_TORCH);
        game("tgttos", "TGTTOS", Material.OAK_BOAT, "The Other Side",
                "top1", 3, "Chicken Run", "Sta 3 keer als eerste aan de overkant in TGTTOS", true, Material.EGG);
        game("skybound_sprint", "Skybound Sprint", Material.RED_CONCRETE, "Splash Proof",
                "few", 1, "Dry Feet", "Finish Skybound Sprint terwijl je hoogstens 3 keer viel", true, Material.WATER_BUCKET);
        game("adventure_escape", "Adventure Escape", Material.MAP, "Escape Artist",
                "fastest", 1, "Fast Lane", "Loop de snelste ronde van Adventure Escape", true, Material.SUGAR);
        game("formula_mc", "Formula MC", Material.MINECART, "Champagne",
                "grid1", 1, "Pole Position", "Start een race in Formula MC vanaf plek 1", true, Material.ICE);
        game("blockball", "Blockball", Material.TARGET, "World Champion",
                "goal", 10, "Striker", "Maak 10 doelpunten in Blockball", false, Material.SLIME_BALL);
        game("laser_logic", "Laser Logic", Material.BEACON, "Bright Minds",
                "nohint", 5, "No Hints Needed", "Los in Laser Logic 5 puzzels op zonder hint", false, Material.SPYGLASS);
        game("crafting_countdown", "Crafting Countdown", Material.CRAFTING_TABLE, "Master Crafter",
                "golden", 1, "Golden Order", "Lever een gouden bestelling in bij Crafting Countdown", true, Material.GOLD_BLOCK);
        game("bingo_teams", "Bingo", Material.FILLED_MAP, "Full Card",
                "line", 5, "Bingo!", "Maak 5 lijnen vol in Bingo", false, Material.PAPER);
    }

    private GameAchievements() { }

    private static void game(String id, String name, Material winIcon, String winName, String action, int times, String title, String text, boolean rare, Material icon) {
        ALL.put(winId(id), new Achievement(winId(id), winName, "Win " + name, Achievement.Rarity.COMMON, winIcon, 0));
        ALL.put("play_" + id, new Achievement("play_" + id, title, text, rare ? Achievement.Rarity.RARE : Achievement.Rarity.COMMON, icon, times));
        SPECIAL.put(id + "." + action, new Special(id, action, times));
    }

    static String winId(String game) { return "win_" + game; }

    static Map<String, Achievement> all() { return ALL; }

    static Iterable<Special> specials() { return SPECIAL.values(); }

    public static boolean isGame(Achievement a) { return ALL.containsKey(a.getId()); }

    /** The achievement that counts this action, or null. */
    static String forAction(String game, String action) { return SPECIAL.containsKey(game + "." + action) ? "play_" + game : null; }
}
