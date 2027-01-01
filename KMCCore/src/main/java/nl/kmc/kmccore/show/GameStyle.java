package nl.kmc.kmccore.show;

import nl.kmc.kmccore.lang.Texts;
import org.bukkit.Material;

import java.util.HashMap;
import java.util.Map;

/**
 * How one game presents itself between two games: the colours of its poster, the pattern on it, the line under the title, and the way the
 * world folds shut and open again when everybody goes there.
 */
public record GameStyle(String game, Material dark, Material main, Material light, Motif motif, Move move, String colour, String line) {

    /** The drawing behind the model on the poster. */
    public enum Motif { RAYS, WAVES, GRID, STRIPES, DOTS, BRICKS, RINGS, CHECK, BOLT, ROAD, PEAKS }

    /** How the box around a player closes; it opens the same way back. */
    public enum Move { FOLD, SLIDE, RISE, BLINDS, DROP, SWIRL }

    private static final Map<String, GameStyle> ALL = new HashMap<>();

    private static void add(String game, String dark, String main, String light, Motif motif, Move move, String colour, String line) {
        ALL.put(game, new GameStyle(game, Material.valueOf(dark + "_CONCRETE"), Material.valueOf(main + "_CONCRETE"), Material.valueOf(light + "_CONCRETE"), motif, move, colour, line));
    }

    static {
        add("hole_in_the_wall", "PURPLE", "MAGENTA", "YELLOW", Motif.BRICKS, Move.FOLD, "§d", "De muur wint altijd. Bijna.");
        add("block_party", "BLUE", "MAGENTA", "LIGHT_BLUE", Motif.CHECK, Move.SLIDE, "§b", "Eén verkeerde kleur en het feest is voorbij.");
        add("spleef_teams", "BLUE", "LIGHT_BLUE", "WHITE", Motif.DOTS, Move.DROP, "§b", "Vertrouw de grond niet.");
        add("tnt_tag", "BLACK", "RED", "ORANGE", Motif.RAYS, Move.DROP, "§c", "Hij tikt. Van wie is hij?");
        add("pyro_panic", "BLACK", "ORANGE", "YELLOW", Motif.RAYS, Move.DROP, "§6", "Ze hadden gewoon een vergunning moeten vragen.");
        add("chaos_carousel", "PURPLE", "PINK", "YELLOW", Motif.STRIPES, Move.SWIRL, "§d", "Instappen mag. Uitstappen gaat vanzelf.");
        add("knockout_kings", "RED", "ORANGE", "YELLOW", Motif.RAYS, Move.SWIRL, "§e", "Er is plaats voor één kroon.");
        add("team_skywars", "CYAN", "LIGHT_BLUE", "WHITE", Motif.WAVES, Move.RISE, "§f", "Kijk niet naar beneden.");
        add("quake_craft", "BLACK", "CYAN", "LIGHT_BLUE", Motif.GRID, Move.BLINDS, "§b", "Eén schot. Eén kans.");
        add("tgttos", "BLUE", "CYAN", "LIME", Motif.WAVES, Move.SLIDE, "§a", "De overkant is vlakbij. Dacht je.");
        add("skybound_sprint", "RED", "ORANGE", "WHITE", Motif.STRIPES, Move.RISE, "§6", "Rennen, springen, zwemmen. Vooral dat laatste.");
        add("adventure_escape", "GREEN", "LIME", "YELLOW", Motif.PEAKS, Move.RISE, "§a", "De berg heeft honger.");
        add("formula_mc", "BLACK", "GRAY", "RED", Motif.ROAD, Move.SLIDE, "§c", "Remmen is voor morgen.");
        add("blockball", "GREEN", "LIME", "WHITE", Motif.STRIPES, Move.FOLD, "§a", "Negentig minuten in zes.");
        add("laser_logic", "BLACK", "BLUE", "RED", Motif.GRID, Move.BLINDS, "§c", "Het licht weet de weg. Jij nog niet.");
        add("crafting_countdown", "BROWN", "ORANGE", "WHITE", Motif.CHECK, Move.BLINDS, "§6", "De klant is koning. En erg ongeduldig.");
        add("bingo_teams", "GREEN", "CYAN", "YELLOW", Motif.DOTS, Move.FOLD, "§e", "Eén wereld, vijfentwintig problemen.");
    }

    private static final GameStyle OTHER = new GameStyle("", Material.BLACK_CONCRETE, Material.BLUE_CONCRETE, Material.YELLOW_CONCRETE, Motif.RAYS, Move.FOLD, "§e", "Nu in KMC.");

    public static GameStyle of(String game) { return ALL.getOrDefault(game, OTHER); }

    public static Map<String, GameStyle> all() { return Map.copyOf(ALL); }

    /** The line on the poster, in the language of who is busy now. */
    public String tagline() { return Texts.t(line); }

    /** What is at this place of the poster: 0 dark, 1 main, 2 light. The middle of the picture is (mx, my). */
    public int cell(int x, int y, double mx, double my) {
        double dx = x - mx, dy = y - my, far = Math.hypot(dx, dy), angle = Math.atan2(dy, dx) + Math.PI;
        return switch (motif) {
            case RAYS -> far < 1.6 ? 2 : (int) Math.floor(angle / (Math.PI / 6)) % 2 == 0 ? 1 : 0;
            case RINGS -> (int) Math.floor(far / 1.3) % 3;
            case WAVES -> { double w = y + Math.sin(x * 0.9) * 0.9; yield w < my - 1 ? 0 : (int) Math.floor(w) % 3 == 0 ? 2 : 1; }
            case GRID -> x % 3 == 1 || y % 3 == 1 ? (x % 3 == 1 && y % 3 == 1 ? 2 : 1) : 0;
            case STRIPES -> Math.floorMod(x + y, 4) < 2 ? 1 : Math.floorMod(x + y, 8) < 4 ? 2 : 0;
            case DOTS -> x % 2 == 1 && y % 2 == 1 ? 2 : far < 3.4 ? 1 : 0;
            case BRICKS -> y % 2 == 0 && (x + y / 2 * 2) % 4 == 0 ? 2 : (x + y / 2) % 3 == 0 ? 0 : 1;
            case CHECK -> (x + y) % 2 == 0 ? (x % 4 == 0 ? 2 : 1) : 0;
            case BOLT -> Math.abs(dx - (dy > 0 ? 1 : -1) * 0.8) < 1 ? 2 : 0;
            case ROAD -> { double half = 1 + (my + 5 - y) * 0.35; yield Math.abs(dx) < 0.5 && y % 2 == 0 ? 2 : Math.abs(dx) < half ? 1 : 0; }
            case PEAKS -> { double top = my + 2.5 - Math.abs(dx - 1) * 1.1, low = my - 0.5 - Math.abs(dx + 2.5) * 0.8; yield y > Math.max(top, low) ? 0 : y > top - 1.4 && y <= top ? 2 : 1; }
        };
    }
}
