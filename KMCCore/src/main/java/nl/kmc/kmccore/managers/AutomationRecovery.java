package nl.kmc.kmccore.managers;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * The state of the tournament just before the running game launched, kept in {@code recovery.yml} so a crash or restart in the middle of
 * a game can be undone: {@code /kmcauto recover} rolls back to that moment and plays the game again. The file exists only while a game
 * is running; it is removed as soon as the game has ended or the tournament is stopped. No server needed, so it is unit-testable.
 */
public final class AutomationRecovery {

    private AutomationRecovery() { }

    /** Writes the state. Returns false when the file could not be written. */
    public static boolean save(File file, AutomationManager.PreGameState s) {
        YamlConfiguration y = new YamlConfiguration();
        y.set("game", s.gameId());
        y.set("snapshot", s.snapshotLabel());
        y.set("tournament-data", s.tournamentData());
        y.set("games-this-round", s.gamesThisRound());
        y.set("games-played-total", s.gamesPlayedTotal());
        y.set("round", s.round());
        y.set("rep-game", s.repGameId());
        y.set("repetition", s.repetition());
        y.set("max-repetitions", s.maxRepetitions());
        y.set("golden-active", s.goldenActive());
        y.set("golden-multiplier", s.goldenMultiplier());
        y.set("finale", s.finale());
        y.set("finale-teams", s.finaleTeams());
        y.set("ledger-entries", s.ledgerEntries());
        y.set("ledger-highlights", s.ledgerHighlights());
        y.set("ledger-game-seq", s.ledgerGameSeq());
        y.set("saved-at", System.currentTimeMillis());
        try {
            File parent = file.getParentFile();
            if (parent != null) parent.mkdirs();
            y.save(file);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /** The saved state, or null when there is none (or the file is unreadable). */
    public static AutomationManager.PreGameState load(File file) {
        if (file == null || !file.isFile()) return null;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        String game = y.getString("game");
        String snapshot = y.getString("snapshot");
        if (game == null || snapshot == null) return null;
        List<String> teams = y.getStringList("finale-teams");
        return new AutomationManager.PreGameState(game, snapshot, y.getString("tournament-data"),
                y.getInt("games-this-round"), y.getInt("games-played-total"), y.getInt("round"),
                y.getString("rep-game"), y.getInt("repetition"), y.getInt("max-repetitions", 1),
                y.getBoolean("golden-active"), y.getDouble("golden-multiplier"),
                y.getBoolean("finale"), teams == null ? List.of() : List.copyOf(teams),
                y.getInt("ledger-entries"), y.getInt("ledger-highlights"), y.getInt("ledger-game-seq"));
    }

    /** Removes the file (the game ended normally, or the tournament was stopped on purpose). */
    public static void clear(File file) {
        if (file != null && file.isFile() && !file.delete()) file.deleteOnExit();
    }
}
