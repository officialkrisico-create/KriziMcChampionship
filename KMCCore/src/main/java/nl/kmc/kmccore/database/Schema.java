package nl.kmc.kmccore.database;

import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * All tables of {@code kmccore.db}. A released migration never changes: a new column or table is a new entry at the end of
 * {@link #MIGRATIONS}.
 */
final class Schema {

    private Schema() { }

    static final List<Database.Migration> MIGRATIONS = List.of(
            new Database.Migration(1, "base tables", Schema::baseTables),
            new Database.Migration(2, "kmc-stats achievements in the same database", Schema::statsAchievements),
            new Database.Migration(3, "team captains, registrations and results per team", Schema::teams));

    /** Written with IF NOT EXISTS, because databases from before the version number already have (most of) these tables. */
    private static void baseTables(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.execute("""
                CREATE TABLE IF NOT EXISTS players (
                    uuid               TEXT PRIMARY KEY,
                    name               TEXT NOT NULL,
                    team_id            TEXT,
                    points             INTEGER DEFAULT 0,
                    kills              INTEGER DEFAULT 0,
                    wins               INTEGER DEFAULT 0,
                    games_played       INTEGER DEFAULT 0,
                    play_time_minutes  INTEGER DEFAULT 0,
                    win_streak         INTEGER DEFAULT 0,
                    best_win_streak    INTEGER DEFAULT 0,
                    wins_per_game      TEXT DEFAULT '{}',
                    deaths             INTEGER DEFAULT 0
                )""");
            if (!hasColumn(c, "main", "players", "deaths")) st.execute("ALTER TABLE players ADD COLUMN deaths INTEGER DEFAULT 0");
            st.execute("""
                CREATE TABLE IF NOT EXISTS teams (
                    id           TEXT PRIMARY KEY,
                    display_name TEXT NOT NULL,
                    color        TEXT NOT NULL,
                    tag_color    TEXT NOT NULL,
                    points       INTEGER DEFAULT 0,
                    wins         INTEGER DEFAULT 0
                )""");
            st.execute("CREATE TABLE IF NOT EXISTS tournament_state (key TEXT PRIMARY KEY, value TEXT)");
            st.execute("""
                CREATE TABLE IF NOT EXISTS point_awards (
                    id           INTEGER PRIMARY KEY AUTOINCREMENT,
                    player_uuid  TEXT NOT NULL,
                    team_id      TEXT,
                    reason       TEXT NOT NULL,
                    game_id      TEXT,
                    amount       INTEGER NOT NULL,
                    round        INTEGER DEFAULT 1,
                    timestamp    INTEGER NOT NULL
                )""");
            st.execute("CREATE INDEX IF NOT EXISTS idx_awards_player ON point_awards(player_uuid)");
            st.execute("""
                CREATE TABLE IF NOT EXISTS hof_records (
                    category      TEXT PRIMARY KEY,
                    player_uuid   TEXT NOT NULL,
                    player_name   TEXT NOT NULL,
                    value         INTEGER NOT NULL,
                    event_number  INTEGER DEFAULT 0,
                    timestamp     INTEGER NOT NULL
                )""");
            st.execute("""
                CREATE TABLE IF NOT EXISTS player_achievements (
                    uuid VARCHAR(36) NOT NULL,
                    achievement_id VARCHAR(64) NOT NULL,
                    unlocked_at BIGINT NOT NULL,
                    PRIMARY KEY (uuid, achievement_id)
                )""");
            st.execute("""
                CREATE TABLE IF NOT EXISTS achievement_progress (
                    uuid VARCHAR(36) NOT NULL,
                    achievement_id VARCHAR(64) NOT NULL,
                    progress INT NOT NULL DEFAULT 0,
                    PRIMARY KEY (uuid, achievement_id)
                )""");
            st.execute("""
                CREATE TABLE IF NOT EXISTS tournament_history (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    started_at BIGINT NOT NULL,
                    ended_at BIGINT NOT NULL,
                    team_winner_id VARCHAR(64),
                    team_winner_name VARCHAR(128),
                    team_winner_points INT,
                    total_rounds INT,
                    total_players INT
                )""");
            st.execute("""
                CREATE TABLE IF NOT EXISTS tournament_player_results (
                    tournament_id INTEGER NOT NULL,
                    uuid VARCHAR(36) NOT NULL,
                    name VARCHAR(64) NOT NULL,
                    rank INT NOT NULL,
                    points INT NOT NULL,
                    kills INT NOT NULL,
                    wins INT NOT NULL,
                    PRIMARY KEY (tournament_id, uuid)
                )""");
            st.execute("CREATE INDEX IF NOT EXISTS idx_results_player ON tournament_player_results(uuid)");
            st.execute("""
                CREATE TABLE IF NOT EXISTS player_easter_eggs (
                    uuid VARCHAR(36) NOT NULL,
                    egg_id INT NOT NULL,
                    found_at BIGINT NOT NULL,
                    PRIMARY KEY (uuid, egg_id)
                )""");
        }
    }

    /** The achievements of {@code achievement-system: v2}, which used to live in the separate {@code kmc_v2.db}. */
    private static void statsAchievements(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.execute("""
                CREATE TABLE stats_achievements (
                    player_uuid    TEXT    NOT NULL,
                    achievement_id TEXT    NOT NULL,
                    event_number   INTEGER NOT NULL,
                    unlocked_at    TEXT    NOT NULL,
                    PRIMARY KEY (player_uuid, achievement_id)
                )""");
            st.execute("""
                CREATE TABLE stats_counters (
                    player_uuid TEXT    NOT NULL,
                    counter_id  TEXT    NOT NULL,
                    progress    INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY (player_uuid, counter_id)
                )""");
            st.execute("CREATE TABLE kmc_meta (key TEXT PRIMARY KEY, value TEXT NOT NULL)");
        }
    }

    private static void teams(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.execute("ALTER TABLE teams ADD COLUMN captain TEXT");
            st.execute("CREATE TABLE registrations (uuid TEXT PRIMARY KEY, name TEXT NOT NULL, registered_at INTEGER NOT NULL)");
            st.execute("""
                CREATE TABLE tournament_team_results (
                    tournament_id INTEGER NOT NULL,
                    team_id       TEXT    NOT NULL,
                    name          TEXT    NOT NULL,
                    rank          INTEGER NOT NULL,
                    points        INTEGER NOT NULL,
                    wins          INTEGER NOT NULL,
                    members       TEXT    NOT NULL,
                    PRIMARY KEY (tournament_id, team_id)
                )""");
            st.execute("CREATE INDEX idx_team_results ON tournament_team_results(team_id)");
        }
    }

    private static boolean hasColumn(Connection c, String schema, String table, String column) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM pragma_table_info(?, ?) WHERE name = ?")) {
            ps.setString(1, table);
            ps.setString(2, schema);
            ps.setString(3, column);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }

    // ── The old second database ───────────────────────────────────────────────

    private static final String IMPORTED = "kmc_v2_imported";

    /**
     * Takes the achievements over from the {@code kmc_v2.db} of the former KMCCoreV2 plugin, once. Only those were still in use there:
     * players, teams and points have been in {@code kmccore.db} all along. The old file stays where it is. A failure does not stop the
     * server: nothing is marked as done, so the next start tries again.
     */
    static void importOldDatabase(Database db, File old, Logger log) {
        if (!old.isFile()) return;
        boolean done = db.read("the import marker", c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM kmc_meta WHERE key = ?")) {
                ps.setString(1, IMPORTED);
                try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
            }
        }, true);
        if (done) return;
        try {
            int[] rows = new int[2];
            db.importFrom(old, c -> {
                try (Statement st = c.createStatement()) {
                    if (hasColumn(c, "legacy", "player_achievements", "player_uuid"))
                        rows[0] = st.executeUpdate("INSERT OR IGNORE INTO main.stats_achievements (player_uuid, achievement_id, event_number, unlocked_at) "
                                + "SELECT player_uuid, achievement_id, event_number, unlocked_at FROM legacy.player_achievements");
                    if (hasColumn(c, "legacy", "achievement_progress", "player_uuid"))
                        rows[1] = st.executeUpdate("INSERT OR IGNORE INTO main.stats_counters (player_uuid, counter_id, progress) "
                                + "SELECT player_uuid, achievement_id, progress FROM legacy.achievement_progress");
                }
                try (PreparedStatement ps = c.prepareStatement("INSERT INTO main.kmc_meta (key, value) VALUES (?, ?)")) {
                    ps.setString(1, IMPORTED);
                    ps.setString(2, rows[0] + " achievements, " + rows[1] + " counters");
                    ps.executeUpdate();
                }
            });
            log.info("Imported " + rows[0] + " achievement(s) and " + rows[1] + " counter(s) from " + old.getPath()
                    + ". That file is no longer used and was left in place.");
        } catch (SQLException e) {
            log.log(Level.SEVERE, "Could not import " + old.getPath() + "; the next start tries again", e);
        }
    }
}
