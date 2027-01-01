package nl.kmc.kmccore.style;

import java.util.*;

/**
 * The nicknames the host makes up: whoever did something in a game clearly more often than everybody else gets a name for it. Pure data; the
 * names are {@code style.nick.<id>} and the reasons {@code style.nick-why.<id>} in the language files.
 */
public final class Nicknames {

    /** @param game {@code ""} is every game; {@code least} how often he must have done it, also if nobody else did */
    record Kind(String id, String game, String action, int least) { }

    private static final List<Kind> ALL = new ArrayList<>();

    private static void add(String id, String game, String action, int least) { ALL.add(new Kind(id, game, action, least)); }

    static {
        add("wall", "hole_in_the_wall", "wall", 12);
        add("needle", "hole_in_the_wall", "close", 2);
        add("dancer", "block_party", "early", 4);
        add("cat", "block_party", "clutch", 2);
        add("shovel", "spleef_teams", "drop", 2);
        add("mole", "spleef_teams", "blocks", 4);
        add("hothand", "tnt_tag", "tag", 4);
        add("stopwatch", "tnt_tag", "buzzer", 1);
        add("asbestos", "pyro_panic", "brave", 4);
        add("bouncer", "chaos_carousel", "push", 2);
        add("boomerang", "chaos_carousel", "back", 1);
        add("hammer", "knockout_kings", "knockout", 4);
        add("dethroner", "knockout_kings", "king", 2);
        add("gravity", "team_skywars", "void", 1);
        add("landlord", "team_skywars", "kill", 3);
        add("eye", "quake_craft", "headshot", 3);
        add("sniper", "quake_craft", "far", 2);
        add("chicken", "tgttos", "top1", 1);
        add("bulldozer", "tgttos", "knock", 3);
        add("goat", "skybound_sprint", "shortcut", 2);
        add("drysocks", "skybound_sprint", "clean", 4);
        add("taxi", "adventure_escape", "overtake", 4);
        add("lava", "adventure_escape", "fastest", 1);
        add("leadfoot", "formula_mc", "fastest", 1);
        add("shadow", "formula_mc", "slipstream", 2);
        add("topscorer", "blockball", "goal", 2);
        add("glove", "blockball", "save", 3);
        add("prism", "laser_logic", "first", 2);
        add("chef", "crafting_countdown", "order", 4);
        add("magpie", "bingo_teams", "square", 4);
        add("meteor", "", "death", 5);
        add("unstoppable", "", "kill", 6);
    }

    static List<Kind> all() { return List.copyOf(ALL); }

    public static List<String> ids() { return ALL.stream().map(Kind::id).toList(); }

    /** A new name: who gets it, and which. */
    public record Given(UUID player, String id, int times) { }

    private Nicknames() { }

    /**
     * @param done  action → player → how often, in the game that just ended ("kill" and "death" count in every game)
     * @param taken what everybody is called already: a name is given once, and a player keeps the one he has
     */
    public static Given pick(String game, Map<String, Map<UUID, Integer>> done, Map<UUID, String> taken) {
        Given best = null;
        double most = 0;
        for (Kind k : ALL) {
            if (!k.game.isEmpty() && !k.game.equals(game) || taken.containsValue(k.id)) continue;
            Map<UUID, Integer> who = done.getOrDefault(k.action, Map.of());
            UUID first = null;
            int a = 0, b = 0;
            for (var e : who.entrySet()) {
                if (e.getValue() > a) { b = a; a = e.getValue(); first = e.getKey(); } else b = Math.max(b, e.getValue());
            }
            if (first == null || a < k.least || a == b || taken.containsKey(first)) continue;
            double score = a / (double) k.least + (a - b) / (double) a + (k.game.isEmpty() ? 0 : 1);           // what belongs to the game is more fun
            if (score > most) { most = score; best = new Given(first, k.id, a); }
        }
        return best;
    }
}
