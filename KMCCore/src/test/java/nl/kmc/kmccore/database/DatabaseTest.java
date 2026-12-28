package nl.kmc.kmccore.database;

import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.models.PlayerData;
import org.bukkit.ChatColor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/** The real database code on real files: order, rollback, flushing, backup, migration and the import of the old second database. */
class DatabaseTest {

    @TempDir File dir;
    private DatabaseManager db;

    @AfterEach void close() { if (db != null) db.disconnect(); }

    private File file()  { return new File(dir, "kmccore.db"); }
    private File oldV2() { return new File(dir, "kmc_v2.db"); }

    private DatabaseManager open() {
        DatabaseManager d = new DatabaseManager(file(), oldV2(), Logger.getLogger("DatabaseTest"));
        d.connect();
        return db = d;
    }

    private void reopen() { db.disconnect(); open(); }

    private static void sql(File f, String... statements) throws SQLException {
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + f.getAbsolutePath()); Statement st = c.createStatement()) {
            for (String s : statements) st.execute(s);
        }
    }

    private static long number(File f, String query) throws SQLException {
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + f.getAbsolutePath());
             Statement st = c.createStatement(); var rs = st.executeQuery(query)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private String[] backups() {
        String[] names = new File(dir, "backups").list();
        return names == null ? new String[0] : names;
    }

    // ── Reading and writing ───────────────────────────────────────────────────

    @Test void playerSurvivesARestartWithEveryField() {
        open();
        PlayerData pd = new PlayerData(UUID.randomUUID(), "Speler");
        pd.setTeamId("rood"); pd.setPoints(150); pd.setKills(5); pd.setDeaths(3); pd.setWins(2); pd.setGamesPlayed(9);
        pd.setTotalPlayTimeMinutes(60); pd.setWinStreak(1); pd.setBestWinStreak(4);
        pd.setWinsPerGame(Map.of("skywars", 3, "bingo", 1));
        db.savePlayer(pd);
        reopen();
        PlayerData back = db.loadAllPlayers().getFirst();
        assertEquals(pd.getUuid(), back.getUuid());
        assertEquals("Speler", back.getName());
        assertEquals("rood", back.getTeamId());
        assertArrayEquals(new int[]{150, 5, 3, 2, 9, 60, 1, 4}, new int[]{back.getPoints(), back.getKills(), back.getDeaths(), back.getWins(),
                back.getGamesPlayed(), back.getTotalPlayTimeMinutes(), back.getWinStreak(), back.getBestWinStreak()});
        assertEquals(Map.of("skywars", 3, "bingo", 1), back.getWinsPerGame());
    }

    @Test void aWriteReturnsImmediatelyAndKeepsTheValuesOfThatMoment() throws Exception {
        open();
        CountDownLatch gate = new CountDownLatch(1);
        db.write("a slow write", c -> { try { gate.await(10, TimeUnit.SECONDS); } catch (InterruptedException e) { throw new SQLException(e); } });
        PlayerData pd = new PlayerData(UUID.randomUUID(), "Speler");
        pd.setPoints(10);
        db.savePlayer(pd);      // must not wait for the slow write, or the gate below is never opened
        pd.setPoints(999);      // changed after saving, before it was written
        gate.countDown();
        assertEquals(10, db.loadAllPlayers().getFirst().getPoints());
    }

    @Test void theLastOfManyWritesWinsAndNothingIsLostOnShutdown() {
        open();
        PlayerData pd = new PlayerData(UUID.randomUUID(), "Speler");
        for (int i = 1; i <= 2000; i++) { pd.setPoints(i); db.savePlayer(pd); }
        reopen();
        assertEquals(2000, db.loadAllPlayers().getFirst().getPoints());
        assertEquals(0, db.failedWrites());
    }

    @Test void aFailedWriteIsRolledBackCompletelyAndCounted() {
        open();
        db.write("two statements", c -> {
            try (Statement st = c.createStatement()) {
                st.execute("INSERT INTO teams (id, display_name, color, tag_color) VALUES ('half', 'Half', 'RED', 'RED')");
                st.execute("INSERT INTO does_not_exist VALUES (1)");
            }
        });
        assertTrue(db.loadAllTeams().isEmpty());
        assertEquals(1, db.failedWrites());
        db.saveTeam(new KMCTeam("rood", "Rood", ChatColor.RED, ChatColor.RED));
        assertEquals(Set.of("rood"), db.loadAllTeams().keySet(), "the database keeps working after a failure");
    }

    @Test void aReadInsideTheDatabaseThreadDoesNotDeadlock() {
        open();
        assertTimeoutPreemptively(java.time.Duration.ofSeconds(10), () ->
                assertEquals(0, db.read("outer", c -> db.loadAllPlayers().size(), -1)));
    }

    @Test void afterClosingAWriteFailsInsteadOfHanging() {
        open();
        db.disconnect();
        db.setTournamentValue("active", "true");
        assertEquals(1, db.failedWrites());
        assertFalse(db.ping());
    }

    @Test void deletingATeamAlsoFreesItsPlayers() {
        open();
        db.saveTeam(new KMCTeam("rood", "Rood", ChatColor.RED, ChatColor.RED));
        PlayerData pd = new PlayerData(UUID.randomUUID(), "Speler");
        pd.setTeamId("rood");
        db.savePlayer(pd);
        db.deleteTeam("rood");
        assertTrue(db.loadAllTeams().isEmpty());
        assertNull(db.loadAllPlayers().getFirst().getTeamId());
    }

    @Test void aSoftResetKeepsTheEventNumberAndChampionshipCounters() {
        open();
        String wins = DatabaseManager.CHAMPIONSHIP_WINS + UUID.randomUUID();
        db.setTournamentValue("event_number", "4");
        db.setTournamentValue(wins, "2");
        db.setTournamentValue("current_round", "6");
        db.resetAll(false);
        for (int i = 0; i < 2; i++) {   // in memory, and after a restart
            assertEquals("4", db.getTournamentValue("event_number", "0"));
            assertEquals("2", db.getTournamentValue(wins, "0"));
            assertEquals("1", db.getTournamentValue("current_round", "1"));
            reopen();
        }
        db.resetAll(true);
        reopen();
        assertEquals("0", db.getTournamentValue("event_number", "0"));
    }

    // ── Migration ─────────────────────────────────────────────────────────────

    @Test void aNewDatabaseNeedsNoBackupAndAnUpToDateOneIsLeftAlone() throws SQLException {
        open();
        reopen();
        assertEquals(0, backups().length);
        db.disconnect();
        assertEquals(Schema.MIGRATIONS.getLast().version(), number(file(), "PRAGMA user_version"));
    }

    @Test void aDatabaseOfAnEarlierBuildIsBackedUpAndMigratedWithoutLosingData() throws SQLException {
        String id = UUID.randomUUID().toString();
        sql(file(), "CREATE TABLE players (uuid TEXT PRIMARY KEY, name TEXT NOT NULL, team_id TEXT, points INTEGER DEFAULT 0, kills INTEGER DEFAULT 0, "
                        + "wins INTEGER DEFAULT 0, games_played INTEGER DEFAULT 0, play_time_minutes INTEGER DEFAULT 0, win_streak INTEGER DEFAULT 0, "
                        + "best_win_streak INTEGER DEFAULT 0, wins_per_game TEXT DEFAULT '{}')",     // from before the deaths column
                "INSERT INTO players (uuid, name, points) VALUES ('" + id + "', 'Oud', 75)",
                "CREATE TABLE player_achievements (uuid VARCHAR(36) NOT NULL, achievement_id VARCHAR(64) NOT NULL, unlocked_at BIGINT NOT NULL, PRIMARY KEY (uuid, achievement_id))",
                "INSERT INTO player_achievements VALUES ('" + id + "', 'hat_trick', 1)");
        open();
        PlayerData pd = db.loadAllPlayers().getFirst();
        assertEquals(75, pd.getPoints());
        assertEquals(0, pd.getDeaths());
        db.disconnect();
        assertEquals(1, number(file(), "SELECT COUNT(*) FROM player_achievements"));
        assertEquals(1, backups().length);
        File copy = new File(new File(dir, "backups"), backups()[0]);
        assertEquals(75, number(copy, "SELECT points FROM players"));
        assertEquals(0, number(copy, "PRAGMA user_version"), "the copy is from before the migration");
    }

    @Test void aFailedMigrationChangesNothing() throws SQLException {
        sql(file(), "CREATE TABLE keep (x INTEGER)", "INSERT INTO keep VALUES (7)");
        var broken = List.of(new Database.Migration(1, "broken", c -> {
            try (Statement st = c.createStatement()) { st.execute("DELETE FROM keep"); st.execute("this is not sql"); }
        }));
        assertThrows(SQLException.class, () -> Database.open(file(), broken, Logger.getLogger("DatabaseTest")));
        assertEquals(7, number(file(), "SELECT x FROM keep"));
        assertEquals(0, number(file(), "PRAGMA user_version"));
        assertEquals(1, backups().length);
    }

    @Test void withoutABackupNothingIsMigrated() throws Exception {
        sql(file(), "CREATE TABLE keep (x INTEGER)");
        assertTrue(new File(dir, "backups").createNewFile(), "a file in the way of the folder");
        DatabaseManager d = new DatabaseManager(file(), oldV2(), Logger.getLogger("DatabaseTest"));
        assertThrows(IllegalStateException.class, d::connect);
        assertEquals(0, number(file(), "PRAGMA user_version"));
    }

    @Test void aDatabaseOfANewerBuildIsRefused() throws SQLException {
        sql(file(), "PRAGMA user_version=99");
        DatabaseManager d = new DatabaseManager(file(), oldV2(), Logger.getLogger("DatabaseTest"));
        assertTrue(assertThrows(IllegalStateException.class, d::connect).getMessage().contains("newer build"));
        assertEquals(99, number(file(), "PRAGMA user_version"));
    }

    // ── The old second database ───────────────────────────────────────────────

    private void createOldV2(UUID id) throws SQLException {
        sql(oldV2(), "CREATE TABLE player_achievements (id INTEGER PRIMARY KEY AUTOINCREMENT, player_uuid TEXT NOT NULL, achievement_id TEXT NOT NULL, "
                        + "event_number INTEGER NOT NULL, unlocked_at TEXT NOT NULL, UNIQUE(player_uuid, achievement_id))",
                "CREATE TABLE achievement_progress (player_uuid TEXT NOT NULL, achievement_id TEXT NOT NULL, progress INTEGER NOT NULL DEFAULT 0, "
                        + "target INTEGER NOT NULL DEFAULT 1, PRIMARY KEY(player_uuid, achievement_id))",
                "INSERT INTO player_achievements (player_uuid, achievement_id, event_number, unlocked_at) VALUES ('" + id + "', 'first_kill', 3, '2026-10-01T10:00:00Z')",
                "INSERT INTO achievement_progress VALUES ('" + id + "', 'kills', 42, 0)");
    }

    @Test void theOldSecondDatabaseIsImportedOnceAndKept() throws Exception {
        UUID id = UUID.randomUUID();
        createOldV2(id);
        open();
        assertEquals(Set.of("first_kill"), db.achievementStore().unlockedBy(id).get(5, TimeUnit.SECONDS));
        assertEquals(Map.of("kills", 42), db.achievementStore().countersOf(id).get(5, TimeUnit.SECONDS));
        db.achievementStore().saveCounter(id, "kills", 50);
        db.achievementStore().saveUnlock(id, "veteran", 4, Instant.now());
        reopen();   // must not import again
        assertEquals(Map.of("kills", 50), db.achievementStore().countersOf(id).get(5, TimeUnit.SECONDS));
        assertEquals(Set.of("first_kill", "veteran"), db.achievementStore().unlockedBy(id).get(5, TimeUnit.SECONDS));
        assertEquals(1, number(oldV2(), "SELECT COUNT(*) FROM player_achievements"), "the old file is untouched");
        assertEquals(1, backups().length);
    }

    @Test void aDamagedOldDatabaseDoesNotStopTheServerAndIsTriedAgain() throws Exception {
        java.nio.file.Files.writeString(oldV2().toPath(), "this is not a database, and long enough to be read as a header of one ".repeat(20));
        open();
        assertTrue(db.ping());
        db.disconnect();
        assertTrue(oldV2().delete());
        UUID id = UUID.randomUUID();
        createOldV2(id);
        open();
        assertEquals(Set.of("first_kill"), db.achievementStore().unlockedBy(id).get(5, TimeUnit.SECONDS));
    }
}
