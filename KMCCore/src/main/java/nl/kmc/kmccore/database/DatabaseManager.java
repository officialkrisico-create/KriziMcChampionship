package nl.kmc.kmccore.database;

import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.models.HoFRecord;
import nl.kmc.kmccore.models.PlayerData;
import nl.kmc.stats.store.AchievementStore;
import org.bukkit.ChatColor;

import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * What KMC stores, on top of the one {@link Database} ({@code plugins/KMCCore/kmccore.db}).
 *
 * <p>Every {@code save...} takes a copy of the values right away and returns immediately; the {@code load...} methods wait for the disk
 * and are meant for startup and admin actions. The tournament values are kept in memory, so reading them costs nothing.
 * The tables are described in {@link Schema}.
 */
public class DatabaseManager {

    /** Prefix of the counters behind the "most championships" record of the Hall of Fame: like that record, they survive an event. */
    public static final String CHAMPIONSHIP_WINS = "championship_wins:";

    private final File file;
    private final File oldSecondFile;
    private final Logger log;
    private final Map<String, String> state = new ConcurrentHashMap<>();
    private Database db;

    public DatabaseManager(KMCCore plugin) {
        this(new File(plugin.getDataFolder(), plugin.getConfig().getString("database.file", "kmccore.db")),
                new File(new File(plugin.getDataFolder().getParentFile(), "KMCCoreV2"), "kmc_v2.db"), plugin.getLogger());
    }

    DatabaseManager(File file, File oldSecondFile, Logger log) {
        this.file = file;
        this.oldSecondFile = oldSecondFile;
        this.log = log;
    }

    /** @throws IllegalStateException when the database cannot be used; KMCCore must not run without it, or an evening's points are lost */
    public void connect() {
        try {
            db = Database.open(file, Schema.MIGRATIONS, log);
        } catch (SQLException e) {
            throw new IllegalStateException("The database " + file + " cannot be used: " + e.getMessage(), e);
        }
        Schema.importOldDatabase(db, oldSecondFile, log);
        loadState();
        log.info("Database connected.");
    }

    /** Writes everything that is still queued and closes the database. */
    public void disconnect() { if (db != null) db.close(); }

    /** Whether the database still answers (waits for it). */
    public boolean ping() {
        return db.read("the connection check", c -> {
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT 1")) { return rs.next(); }
        }, false);
    }

    /** Writes that failed since the start (each one is in the log). */
    public long failedWrites() { return db.failedWrites(); }

    /** Queues a write of another manager; see {@link Database#write}. */
    public void write(String what, Database.Task task) { db.write(what, task); }

    /** Reads for another manager, waiting for the answer; see {@link Database#read}. */
    public <T> T read(String what, Database.Query<T> query, T fallback) { return db.read(what, query, fallback); }

    /** The storage of the kmc-stats achievements. */
    public AchievementStore achievementStore() { return new SqliteAchievementStore(db); }

    // ----------------------------------------------------------------
    // Players
    // ----------------------------------------------------------------

    public void savePlayer(PlayerData pd) {
        String uuid = pd.getUuid().toString(), name = pd.getName(), teamId = pd.getTeamId();
        int[] n = {pd.getPoints(), pd.getKills(), pd.getWins(), pd.getGamesPlayed(), pd.getTotalPlayTimeMinutes(),
                pd.getWinStreak(), pd.getBestWinStreak()};
        String winsPerGame = serializeWinsPerGame(pd.getWinsPerGame());
        int deaths = pd.getDeaths();
        db.write("player " + name, c -> {
            try (PreparedStatement ps = c.prepareStatement("""
                    INSERT INTO players (uuid, name, team_id, points, kills, wins,
                        games_played, play_time_minutes, win_streak, best_win_streak, wins_per_game, deaths)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT(uuid) DO UPDATE SET
                        name=excluded.name, team_id=excluded.team_id, points=excluded.points,
                        kills=excluded.kills, wins=excluded.wins, games_played=excluded.games_played,
                        play_time_minutes=excluded.play_time_minutes, win_streak=excluded.win_streak,
                        best_win_streak=excluded.best_win_streak, wins_per_game=excluded.wins_per_game,
                        deaths=excluded.deaths""")) {
                ps.setString(1, uuid);
                ps.setString(2, name);
                ps.setString(3, teamId);
                for (int i = 0; i < n.length; i++) ps.setInt(4 + i, n[i]);
                ps.setString(11, winsPerGame);
                ps.setInt(12, deaths);
                ps.executeUpdate();
            }
        });
    }

    public List<PlayerData> loadAllPlayers() {
        return db.read("the players", c -> {
            List<PlayerData> list = new ArrayList<>();
            try (Statement st = c.createStatement();
                 ResultSet rs = st.executeQuery("SELECT * FROM players ORDER BY points DESC")) {
                while (rs.next()) list.add(readPlayerRow(rs));
            }
            return list;
        }, new ArrayList<>());
    }

    private static PlayerData readPlayerRow(ResultSet rs) throws SQLException {
        PlayerData pd = new PlayerData(UUID.fromString(rs.getString("uuid")), rs.getString("name"));
        pd.setTeamId(rs.getString("team_id"));
        pd.setPoints(rs.getInt("points"));
        pd.setKills(rs.getInt("kills"));
        pd.setWins(rs.getInt("wins"));
        pd.setGamesPlayed(rs.getInt("games_played"));
        pd.setTotalPlayTimeMinutes(rs.getInt("play_time_minutes"));
        pd.setWinStreak(rs.getInt("win_streak"));
        pd.setBestWinStreak(rs.getInt("best_win_streak"));
        pd.setWinsPerGame(deserializeWinsPerGame(rs.getString("wins_per_game")));
        pd.setDeaths(rs.getInt("deaths"));
        return pd;
    }

    // ----------------------------------------------------------------
    // Teams
    // ----------------------------------------------------------------

    public void saveTeam(KMCTeam team) {
        String id = team.getId(), name = team.getDisplayName(), color = team.getColor().name(), tag = team.getTagColor().name();
        int points = team.getPoints(), wins = team.getWins();
        String captain = team.getCaptain() != null ? team.getCaptain().toString() : null;
        db.write("team " + id, c -> {
            try (PreparedStatement ps = c.prepareStatement("""
                    INSERT INTO teams (id, display_name, color, tag_color, points, wins, captain)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT(id) DO UPDATE SET
                        display_name=excluded.display_name, color=excluded.color,
                        tag_color=excluded.tag_color, points=excluded.points, wins=excluded.wins, captain=excluded.captain""")) {
                ps.setString(7, captain);
                ps.setString(1, id);
                ps.setString(2, name);
                ps.setString(3, color);
                ps.setString(4, tag);
                ps.setInt(5, points);
                ps.setInt(6, wins);
                ps.executeUpdate();
            }
        });
    }

    /** Deletes a team and takes everyone who was in it out of it. */
    public void deleteTeam(String teamId) {
        if (teamId == null) return;
        db.write("the removal of team " + teamId, c -> {
            update(c, "DELETE FROM teams WHERE id = ?", teamId);
            update(c, "UPDATE players SET team_id = NULL WHERE team_id = ?", teamId);
        });
    }

    // ----------------------------------------------------------------
    // Registrations
    // ----------------------------------------------------------------

    public Map<UUID, String> loadRegistrations() {
        return db.read("the registrations", c -> {
            Map<UUID, String> map = new LinkedHashMap<>();
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT uuid, name FROM registrations ORDER BY registered_at, rowid")) {
                while (rs.next()) map.put(UUID.fromString(rs.getString(1)), rs.getString(2));
            }
            return map;
        }, new LinkedHashMap<>());
    }

    public void saveRegistration(UUID id, String name) {
        long now = System.currentTimeMillis();
        db.write("the registration of " + name, c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT OR IGNORE INTO registrations (uuid, name, registered_at) VALUES (?, ?, ?)")) {
                ps.setString(1, id.toString());
                ps.setString(2, name);
                ps.setLong(3, now);
                ps.executeUpdate();
            }
        });
    }

    /** @param id null = all of them */
    public void deleteRegistration(UUID id) {
        db.write("the registrations", c -> {
            if (id == null) update(c, "DELETE FROM registrations");
            else update(c, "DELETE FROM registrations WHERE uuid = ?", id.toString());
        });
    }

    /** Who was made captain, per team id: set on the teams once their members are known. */
    public Map<String, UUID> loadCaptains() {
        return db.read("the team captains", c -> {
            Map<String, UUID> map = new LinkedHashMap<>();
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT id, captain FROM teams WHERE captain IS NOT NULL")) {
                while (rs.next()) map.put(rs.getString(1), UUID.fromString(rs.getString(2)));
            }
            return map;
        }, new LinkedHashMap<>());
    }

    public Map<String, KMCTeam> loadAllTeams() {
        return db.read("the teams", c -> {
            Map<String, KMCTeam> map = new LinkedHashMap<>();
            try (Statement st = c.createStatement();
                 ResultSet rs = st.executeQuery("SELECT * FROM teams ORDER BY points DESC")) {
                while (rs.next()) {
                    String id = rs.getString("id");
                    KMCTeam t = new KMCTeam(id, rs.getString("display_name"),
                            color(rs.getString("color"), ChatColor.WHITE), color(rs.getString("tag_color"), ChatColor.GRAY));
                    t.setPoints(rs.getInt("points"));
                    t.setWins(rs.getInt("wins"));
                    map.put(id, t);
                }
            }
            return map;
        }, new LinkedHashMap<>());
    }

    // ----------------------------------------------------------------
    // Hall of Fame  (survives all resets)
    // ----------------------------------------------------------------

    public Map<String, HoFRecord> loadAllHoFRecords() {
        return db.read("the Hall of Fame", c -> {
            Map<String, HoFRecord> map = new LinkedHashMap<>();
            try (Statement st = c.createStatement();
                 ResultSet rs = st.executeQuery("SELECT * FROM hof_records")) {
                while (rs.next()) {
                    map.put(rs.getString("category"), new HoFRecord(
                            rs.getString("category"),
                            UUID.fromString(rs.getString("player_uuid")),
                            rs.getString("player_name"),
                            rs.getLong("value"),
                            rs.getInt("event_number"),
                            rs.getLong("timestamp")));
                }
            }
            return map;
        }, new LinkedHashMap<>());
    }

    public void saveHoFRecord(HoFRecord rec) {
        if (rec == null) return;
        String category = rec.getCategory(), uuid = rec.getPlayerUuid().toString(), name = rec.getPlayerName();
        long value = rec.getValue(), timestamp = rec.getTimestamp();
        int event = rec.getEventNumber();
        db.write("Hall of Fame record " + category, c -> {
            try (PreparedStatement ps = c.prepareStatement("""
                    INSERT INTO hof_records (category, player_uuid, player_name, value, event_number, timestamp)
                    VALUES (?, ?, ?, ?, ?, ?)
                    ON CONFLICT(category) DO UPDATE SET
                        player_uuid=excluded.player_uuid, player_name=excluded.player_name,
                        value=excluded.value, event_number=excluded.event_number, timestamp=excluded.timestamp""")) {
                ps.setString(1, category);
                ps.setString(2, uuid);
                ps.setString(3, name);
                ps.setLong(4, value);
                ps.setInt(5, event);
                ps.setLong(6, timestamp);
                ps.executeUpdate();
            }
        });
    }

    /** Clears one category. */
    public void clearHoFRecord(String category) {
        db.write("the removal of Hall of Fame record " + category, c -> update(c, "DELETE FROM hof_records WHERE category = ?", category));
    }

    /** Clears every record, and the championship counters behind one of them. */
    public void clearAllHoFRecords() {
        state.keySet().removeIf(k -> k.startsWith(CHAMPIONSHIP_WINS));
        db.write("the clearing of the Hall of Fame", c -> {
            update(c, "DELETE FROM hof_records");
            update(c, "DELETE FROM tournament_state WHERE key LIKE ?", CHAMPIONSHIP_WINS + "%");
        });
    }

    // ----------------------------------------------------------------
    // Tournament state
    // ----------------------------------------------------------------

    private void loadState() {
        state.clear();
        state.putAll(db.read("the tournament state", c -> {
            Map<String, String> map = new HashMap<>();
            try (Statement st = c.createStatement();
                 ResultSet rs = st.executeQuery("SELECT key, value FROM tournament_state WHERE value IS NOT NULL")) {
                while (rs.next()) map.put(rs.getString("key"), rs.getString("value"));
            }
            return map;
        }, Map.of()));
    }

    public void setTournamentValue(String key, String value) {
        if (value == null) {
            state.remove(key);
            db.write("tournament value " + key, c -> update(c, "DELETE FROM tournament_state WHERE key = ?", key));
            return;
        }
        if (value.equals(state.put(key, value))) return;   // already stored
        db.write("tournament value " + key, c -> update(c, "INSERT INTO tournament_state (key, value) VALUES (?, ?) "
                + "ON CONFLICT(key) DO UPDATE SET value = excluded.value", key, value));
    }

    public String getTournamentValue(String key, String def) { return state.getOrDefault(key, def); }

    /**
     * Soft reset: clears the scores of the event, but keeps the players, the event number and the championship counters.
     * Full wipe: also removes the players and all tournament state. The Hall of Fame records survive both.
     */
    public void resetAll(boolean fullWipe) {
        state.keySet().removeIf(k -> fullWipe || !(k.equals("event_number") || k.startsWith(CHAMPIONSHIP_WINS)));
        db.write("the reset", c -> {
            if (fullWipe) {
                update(c, "DELETE FROM players");
                update(c, "DELETE FROM tournament_state");
            } else {
                update(c, "UPDATE players SET points = 0, kills = 0, wins = 0, win_streak = 0, games_played = 0, deaths = 0");
                update(c, "DELETE FROM tournament_state WHERE key <> 'event_number' AND key NOT LIKE ?", CHAMPIONSHIP_WINS + "%");
            }
            update(c, "UPDATE teams SET points = 0, wins = 0");
            update(c, "DELETE FROM point_awards");
        });
    }

    // ----------------------------------------------------------------
    // Helpers
    // ----------------------------------------------------------------

    private static void update(Connection c, String sql, String... args) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) ps.setString(i + 1, args[i]);
            ps.executeUpdate();
        }
    }

    private static ChatColor color(String raw, ChatColor fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        try { return ChatColor.valueOf(raw.toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException e) { return fallback; }
    }

    private static String serializeWinsPerGame(Map<String, Integer> map) {
        if (map == null || map.isEmpty()) return "";
        StringJoiner out = new StringJoiner("|");
        map.forEach((game, wins) -> out.add(game + ":" + wins));
        return out.toString();
    }

    private static Map<String, Integer> deserializeWinsPerGame(String raw) {
        Map<String, Integer> map = new HashMap<>();
        if (raw == null || raw.isBlank()) return map;
        for (String part : raw.split("\\|")) {
            String[] kv = part.split(":");
            if (kv.length != 2) continue;
            try { map.put(kv[0], Integer.parseInt(kv[1])); }
            catch (NumberFormatException ignored) { }   // the '{}' default of an old row
        }
        return map;
    }
}
