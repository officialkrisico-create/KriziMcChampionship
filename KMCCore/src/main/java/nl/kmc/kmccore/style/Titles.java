package nl.kmc.kmccore.style;

import nl.kmc.kmccore.scoring.PlayerStatsLog.Row;

import java.util.*;

/** The titles a player can wear under his name. What he has earned follows from everything he ever played. The texts are {@code style.title.<id>}. */
public final class Titles {

    /** The nickname that the host gave him this tournament. */
    public static final String NICKNAME = "nickname";
    private static final String GAME = "win-";

    private Titles() { }

    /** All titles that do not belong to one game, the easiest first. */
    public static final List<String> GENERAL = List.of("newcomer", "regular", "veteran", "winner", "podium", "allround", "hunter", "collector", "record");

    public static String ofGame(String game) { return GAME + game; }

    /** The game a title belongs to, or null. */
    public static String game(String title) { return title.startsWith(GAME) ? title.substring(GAME.length()) : null; }

    /**
     * @param rows    the results of this player
     * @param records whether he holds the record of at least one game
     */
    public static List<String> earned(List<Row> rows, boolean records) {
        Set<Long> tournaments = new HashSet<>();
        Set<String> played = new HashSet<>();
        Map<String, Integer> won = new TreeMap<>();
        int wins = 0, podium = 0, kills = 0, points = 0;
        for (Row r : rows) {
            tournaments.add(r.tournament());
            played.add(r.gameId());
            points += r.base();
            kills += r.kills();
            if (r.points() <= 0) continue;
            if (r.place() == 1) { wins++; won.merge(r.gameId(), 1, Integer::sum); }
            if (r.place() <= 3) podium++;
        }
        List<String> out = new ArrayList<>();
        out.add("newcomer");
        if (tournaments.size() >= 3) out.add("regular");
        if (rows.size() >= 50) out.add("veteran");
        if (wins >= 1) out.add("winner");
        if (podium >= 10) out.add("podium");
        if (played.size() >= 15) out.add("allround");
        if (kills >= 100) out.add("hunter");
        if (points >= 5000) out.add("collector");
        if (records) out.add("record");
        for (String g : won.keySet()) out.add(ofGame(g));
        return out;
    }
}
