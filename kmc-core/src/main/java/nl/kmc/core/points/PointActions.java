package nl.kmc.core.points;

import nl.kmc.core.domain.PointAward.Reason;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Everything a player can do for points, per game. The amounts are the defaults: `actions.<game>.<key>` in points.yml wins. The labels are in the
 * language files under `act.<game>.<key>`. A test keeps the three equal.
 */
public final class PointActions {

    public record Action(String game, String key, int points, Reason reason) {
        /** How this action is written in the ledger. */
        public String id() { return game + "." + key; }
    }

    /** Games where a team plays as one: the end place pays the team, and the members share it. */
    public static final Set<String> TEAM_GAMES = Set.of("blockball", "laser_logic", "dungeon_draft", "crafting_countdown", "bingo_teams");

    private static final Map<String, Action> ALL = new LinkedHashMap<>();

    static {
        add("hole_in_the_wall", "wall", 1, Reason.SURVIVAL_BONUS);
        add("hole_in_the_wall", "streak10", 3, Reason.SURVIVAL_BONUS);
        add("hole_in_the_wall", "last", 20, Reason.BONUS);
        add("hole_in_the_wall", "close", 3, Reason.BONUS);
        add("hole_in_the_wall", "hard", 3, Reason.SURVIVAL_BONUS);

        add("block_party", "floor", 2, Reason.SURVIVAL_BONUS);
        add("block_party", "outlast", 4, Reason.SURVIVAL_BONUS);
        add("block_party", "clutch", 3, Reason.BONUS);
        add("block_party", "last", 15, Reason.BONUS);
        add("block_party", "early", 1, Reason.OBJECTIVE);
        add("block_party", "event", 2, Reason.SURVIVAL_BONUS);

        add("spleef_teams", "drop", 8, Reason.KILL);
        add("spleef_teams", "outlast", 4, Reason.SURVIVAL_BONUS);
        add("spleef_teams", "blocks", 1, Reason.OBJECTIVE);
        add("spleef_teams", "last", 20, Reason.BONUS);
        add("spleef_teams", "top", 5, Reason.SURVIVAL_BONUS);
        add("spleef_teams", "fallen", 3, Reason.SURVIVAL_BONUS);

        add("tnt_tag", "blast", 4, Reason.SURVIVAL_BONUS);
        add("tnt_tag", "tag", 1, Reason.OBJECTIVE);
        add("tnt_tag", "late", 3, Reason.BONUS);
        add("tnt_tag", "buzzer", 5, Reason.BONUS);
        add("tnt_tag", "last", 20, Reason.BONUS);
        add("tnt_tag", "untouched", 2, Reason.SURVIVAL_BONUS);
        add("tnt_tag", "twice", 5, Reason.SURVIVAL_BONUS);
        add("tnt_tag", "event", 3, Reason.SURVIVAL_BONUS);

        add("pyro_panic", "round", 5, Reason.SURVIVAL_BONUS);
        add("pyro_panic", "gold", 8, Reason.BONUS);
        add("pyro_panic", "survivor", 15, Reason.BONUS);
        add("pyro_panic", "outlast", 4, Reason.SURVIVAL_BONUS);
        add("pyro_panic", "brave", 1, Reason.SURVIVAL_BONUS);
        add("pyro_panic", "memory", 5, Reason.SURVIVAL_BONUS);
        add("pyro_panic", "double", 4, Reason.SURVIVAL_BONUS);

        add("chaos_carousel", "spin", 6, Reason.SURVIVAL_BONUS);
        add("chaos_carousel", "push", 15, Reason.KILL);
        add("chaos_carousel", "survivor", 20, Reason.BONUS);
        add("chaos_carousel", "outlast", 4, Reason.SURVIVAL_BONUS);
        add("chaos_carousel", "secret", 4, Reason.SURVIVAL_BONUS);
        add("chaos_carousel", "three", 3, Reason.SURVIVAL_BONUS);
        add("chaos_carousel", "back", 10, Reason.BONUS);
        add("chaos_carousel", "ghost", 3, Reason.KILL);

        add("knockout_kings", "knockout", 6, Reason.KILL);
        add("knockout_kings", "assist", 2, Reason.ASSIST);
        add("knockout_kings", "hill", 1, Reason.OBJECTIVE);
        add("knockout_kings", "late", 5, Reason.SURVIVAL_BONUS);
        add("knockout_kings", "win", 20, Reason.BONUS);
        add("knockout_kings", "perfect", 8, Reason.BONUS);
        add("knockout_kings", "king", 5, Reason.KILL);
        add("knockout_kings", "double", 5, Reason.KILL);
        add("knockout_kings", "comeback", 3, Reason.BONUS);

        add("team_skywars", "kill", 8, Reason.KILL);
        add("team_skywars", "assist", 3, Reason.ASSIST);
        add("team_skywars", "outlast", 4, Reason.SURVIVAL_BONUS);
        add("team_skywars", "contract1", 5, Reason.OBJECTIVE);
        add("team_skywars", "contract", 2, Reason.OBJECTIVE);
        add("team_skywars", "last", 10, Reason.BONUS);
        add("team_skywars", "first", 10, Reason.KILL);
        add("team_skywars", "middle", 5, Reason.OBJECTIVE);
        add("team_skywars", "void", 3, Reason.KILL);

        add("quake_craft", "kill", 2, Reason.KILL);
        add("quake_craft", "headshot", 1, Reason.KILL);
        add("quake_craft", "first", 10, Reason.KILL);
        add("quake_craft", "double", 3, Reason.KILL);
        add("quake_craft", "triple", 6, Reason.KILL);
        add("quake_craft", "streak5", 5, Reason.KILL);
        add("quake_craft", "streak10", 15, Reason.KILL);
        add("quake_craft", "revenge", 2, Reason.KILL);
        add("quake_craft", "bounty", 5, Reason.KILL);
        add("quake_craft", "win", 20, Reason.BONUS);
        add("quake_craft", "far", 1, Reason.KILL);
        add("quake_craft", "air", 1, Reason.KILL);

        add("tgttos", "across", 10, Reason.OBJECTIVE);
        add("tgttos", "top1", 20, Reason.OBJECTIVE);
        add("tgttos", "top2", 15, Reason.OBJECTIVE);
        add("tgttos", "top3", 12, Reason.OBJECTIVE);
        add("tgttos", "top4", 10, Reason.OBJECTIVE);
        add("tgttos", "top5", 8, Reason.OBJECTIVE);
        add("tgttos", "team1", 25, Reason.OBJECTIVE);
        add("tgttos", "team2", 20, Reason.OBJECTIVE);
        add("tgttos", "team3", 15, Reason.OBJECTIVE);
        add("tgttos", "team4", 10, Reason.OBJECTIVE);
        add("tgttos", "team5", 5, Reason.OBJECTIVE);
        add("tgttos", "halfway", 3, Reason.OBJECTIVE);
        add("tgttos", "knock", 4, Reason.KILL);
        add("tgttos", "clean", 5, Reason.BONUS);
        add("tgttos", "late", 3, Reason.BONUS);

        add("skybound_sprint", "checkpoint", 3, Reason.OBJECTIVE);
        add("skybound_sprint", "shortcut", 8, Reason.OBJECTIVE);
        add("skybound_sprint", "bonus", 5, Reason.OBJECTIVE);
        add("skybound_sprint", "finish", 8, Reason.OBJECTIVE);
        add("skybound_sprint", "first", 5, Reason.OBJECTIVE);
        add("skybound_sprint", "clean", 1, Reason.BONUS);
        add("skybound_sprint", "split", 10, Reason.OBJECTIVE);
        add("skybound_sprint", "few", 15, Reason.BONUS);

        add("adventure_escape", "lap", 6, Reason.OBJECTIVE);
        add("adventure_escape", "finish", 8, Reason.OBJECTIVE);
        add("adventure_escape", "fastest", 25, Reason.OBJECTIVE);
        add("adventure_escape", "checkpoint", 1, Reason.OBJECTIVE);
        add("adventure_escape", "overtake", 1, Reason.OBJECTIVE);
        add("adventure_escape", "clean", 4, Reason.BONUS);
        add("adventure_escape", "faster", 3, Reason.OBJECTIVE);
        add("adventure_escape", "lead", 8, Reason.OBJECTIVE);
        add("adventure_escape", "charge", 6, Reason.BONUS);

        add("formula_mc", "lap", 5, Reason.OBJECTIVE);
        add("formula_mc", "grid1", 20, Reason.OBJECTIVE);
        add("formula_mc", "grid2", 10, Reason.OBJECTIVE);
        add("formula_mc", "grid3", 5, Reason.OBJECTIVE);
        add("formula_mc", "fastest", 25, Reason.OBJECTIVE);
        add("formula_mc", "qualified", 4, Reason.OBJECTIVE);
        add("formula_mc", "finish", 8, Reason.OBJECTIVE);
        add("formula_mc", "gained", 3, Reason.OBJECTIVE);
        add("formula_mc", "boost", 1, Reason.OBJECTIVE);
        add("formula_mc", "slipstream", 3, Reason.OBJECTIVE);
        add("formula_mc", "clean", 4, Reason.BONUS);
        add("formula_mc", "lead", 8, Reason.OBJECTIVE);
        add("formula_mc", "lastcorner", 5, Reason.BONUS);

        add("blockball", "win", 12, Reason.OBJECTIVE);
        add("blockball", "goal", 5, Reason.OBJECTIVE);
        add("blockball", "assist", 3, Reason.ASSIST);
        add("blockball", "save", 2, Reason.OBJECTIVE);
        add("blockball", "decisive", 4, Reason.BONUS);
        add("blockball", "long", 5, Reason.BONUS);
        add("blockball", "cleansheet", 8, Reason.OBJECTIVE);
        add("blockball", "narrow", 4, Reason.OBJECTIVE);
        add("blockball", "motm", 4, Reason.BONUS);

        add("laser_logic", "easy", 20, Reason.OBJECTIVE);
        add("laser_logic", "medium", 35, Reason.OBJECTIVE);
        add("laser_logic", "hard", 55, Reason.OBJECTIVE);
        add("laser_logic", "expert", 80, Reason.OBJECTIVE);
        add("laser_logic", "first", 10, Reason.BONUS);
        add("laser_logic", "nohint", 5, Reason.BONUS);
        add("laser_logic", "fast", 8, Reason.BONUS);
        add("laser_logic", "nohint3", 15, Reason.BONUS);
        add("laser_logic", "everyone", 5, Reason.ASSIST);

        add("dungeon_draft", "room", 35, Reason.OBJECTIVE);
        add("dungeon_draft", "heavy", 45, Reason.OBJECTIVE);
        add("dungeon_draft", "boss", 70, Reason.OBJECTIVE);
        add("dungeon_draft", "route", 40, Reason.OBJECTIVE);
        add("dungeon_draft", "fast", 5, Reason.BONUS);
        add("dungeon_draft", "lives", 1, Reason.SURVIVAL_BONUS);
        add("dungeon_draft", "flawless", 5, Reason.SURVIVAL_BONUS);
        add("dungeon_draft", "hardest", 8, Reason.BONUS);
        add("dungeon_draft", "chest", 5, Reason.OBJECTIVE);
        add("dungeon_draft", "first", 6, Reason.BONUS);

        add("crafting_countdown", "order", 8, Reason.OBJECTIVE);
        add("crafting_countdown", "value", 1, Reason.OBJECTIVE);
        add("crafting_countdown", "speed", 1, Reason.BONUS);
        add("crafting_countdown", "streak", 1, Reason.BONUS);
        add("crafting_countdown", "first", 6, Reason.BONUS);
        add("crafting_countdown", "golden", 20, Reason.BONUS);
        add("crafting_countdown", "everyone", 4, Reason.ASSIST);

        add("bingo_teams", "square", 10, Reason.OBJECTIVE);
        add("bingo_teams", "rank1", 6, Reason.OBJECTIVE);
        add("bingo_teams", "rank2", 4, Reason.OBJECTIVE);
        add("bingo_teams", "rank3", 2, Reason.OBJECTIVE);
        add("bingo_teams", "line", 30, Reason.OBJECTIVE);
        add("bingo_teams", "card", 120, Reason.OBJECTIVE);
        add("bingo_teams", "corners", 15, Reason.OBJECTIVE);
        add("bingo_teams", "firstline", 25, Reason.BONUS);
        add("bingo_teams", "hard", 5, Reason.BONUS);
        add("bingo_teams", "late", 3, Reason.BONUS);
        add("bingo_teams", "everyone", 15, Reason.ASSIST);
    }

    private PointActions() { }

    private static void add(String game, String key, int points, Reason reason) { ALL.put(game + "." + key, new Action(game, key, points, reason)); }

    public static Collection<Action> all() { return ALL.values(); }

    /** The action, or null when it does not exist. */
    public static Action get(String game, String key) { return ALL.get(game + "." + key); }

    /** What kind of points a ledger reason stands for: "hole_in_the_wall.wall" is SURVIVAL_BONUS, "PLACEMENT" is itself. */
    public static String kind(String ledgerReason) {
        Action a = ledgerReason == null ? null : ALL.get(ledgerReason);
        return a == null ? ledgerReason : a.reason().name();
    }

    public static boolean isTeamGame(String gameId) { return TEAM_GAMES.contains(gameId); }
}
