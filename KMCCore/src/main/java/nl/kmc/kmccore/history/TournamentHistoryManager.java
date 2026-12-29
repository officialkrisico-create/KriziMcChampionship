package nl.kmc.kmccore.history;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.models.PlayerData;

import java.sql.*;
import java.util.*;
import java.util.logging.Level;

/**
 * Persists tournament results to a {@code tournament_history} table so
 * players can look back at past events.
 *
 * <p>Each completed tournament gets:
 * <ul>
 *   <li>One row in {@code tournament_history} (id, ended_at, team_winner_id)</li>
 *   <li>One row per player in {@code tournament_player_results} —
 *       capturing their per-tournament points/kills/wins/rank</li>
 * </ul>
 *
 * <p>Stats reset is handled separately by TournamentManager.endTournament().
 * This manager just records the snapshot before reset happens.
 */
public class TournamentHistoryManager {

    private final KMCCore plugin;

    public TournamentHistoryManager(KMCCore plugin) {
        this.plugin = plugin;
    }

    /**
     * Record a completed tournament. Call this from
     * {@code TournamentManager.endTournament()} BEFORE stats are reset.
     *
     * @param startedAtMs   epoch ms when the tournament started
     * @param totalRounds   how many rounds were configured
     */
    public void recordTournamentEnd(long startedAtMs, int totalRounds) {
        // Determine winning team (the top of the points table)
        List<KMCTeam> teamsByPoints = new ArrayList<>(plugin.getTournamentManager().getFinalStandings());
        KMCTeam winner = teamsByPoints.isEmpty() ? null : teamsByPoints.get(0);

        // Get sorted player list
        List<PlayerData> playersByPoints = plugin.getPlayerDataManager().getLeaderboard();

        long endedAt = System.currentTimeMillis();
        String winnerId = winner != null ? winner.getId() : null, winnerName = winner != null ? winner.getDisplayName() : null;
        int winnerPoints = winner != null ? winner.getPoints() : 0;
        // The scores are reset right after this, while the rows are written in the background: copy them now.
        record Row(String uuid, String name, int points, int kills, int wins) { }
        List<Row> rows = playersByPoints.stream()
                .map(pd -> new Row(pd.getUuid().toString(), pd.getName(), pd.getPoints(), pd.getKills(), pd.getWins())).toList();

        record TeamRow(String id, String name, int points, int wins, String members) { }
        List<TeamRow> teamRows = teamsByPoints.stream().filter(t -> !t.getMembers().isEmpty()).map(t -> new TeamRow(t.getId(), t.getDisplayName(),
                t.getPoints(), t.getWins(), String.join(", ", t.getMembers().stream().map(nl.kmc.kmccore.util.PlayerNames::orShort).toList()))).toList();
        plugin.getDatabaseManager().write("the tournament result", c -> {
            long historyId;
            try (PreparedStatement ps = c.prepareStatement("""
                    INSERT INTO tournament_history
                    (started_at, ended_at, team_winner_id, team_winner_name,
                     team_winner_points, total_rounds, total_players)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, startedAtMs);
                ps.setLong(2, endedAt);
                ps.setString(3, winnerId);
                ps.setString(4, winnerName);
                ps.setInt(5, winnerPoints);
                ps.setInt(6, totalRounds);
                ps.setInt(7, rows.size());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("no id for the tournament");
                    historyId = keys.getLong(1);
                }
            }
            try (PreparedStatement ps = c.prepareStatement("""
                    INSERT INTO tournament_player_results
                    (tournament_id, uuid, name, rank, points, kills, wins)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """)) {
                for (int i = 0; i < rows.size(); i++) {
                    Row r = rows.get(i);
                    ps.setLong(1, historyId);
                    ps.setString(2, r.uuid());
                    ps.setString(3, r.name());
                    ps.setInt(4, i + 1);
                    ps.setInt(5, r.points());
                    ps.setInt(6, r.kills());
                    ps.setInt(7, r.wins());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO tournament_team_results (tournament_id, team_id, name, rank, points, wins, members) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                for (int i = 0; i < teamRows.size(); i++) {
                    TeamRow r = teamRows.get(i);
                    ps.setLong(1, historyId);
                    ps.setString(2, r.id());
                    ps.setString(3, r.name());
                    ps.setInt(4, i + 1);
                    ps.setInt(5, r.points());
                    ps.setInt(6, r.wins());
                    ps.setString(7, r.members());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        });

        // Fire achievement hooks for everyone
        for (int i = 0; i < playersByPoints.size(); i++) {
            PlayerData pd = playersByPoints.get(i);
            int rank = i + 1;
            UUID uuid = pd.getUuid();
            boolean teamWon = winner != null && winner.getId().equals(pd.getTeamId());
            nl.kmc.kmccore.tournament.EventEndSequence.afterPodium(() -> plugin.getAchievementManager().onTournamentEnd(uuid, rank, teamWon));
        }

        plugin.getLogger().info("Tournament recorded, winner: " + (winnerName != null ? winnerName : "none"));
    }

    // ----------------------------------------------------------------
    // Queries
    // ----------------------------------------------------------------

    /** Get all past tournaments, most-recent first. */
    public List<TournamentRecord> getRecentTournaments(int limit) {
        List<TournamentRecord> out = new ArrayList<>();
        plugin.getDatabaseManager().read("the tournament history", c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT id, started_at, ended_at, team_winner_id, team_winner_name, "
                    + "team_winner_points, total_rounds, total_players "
                    + "FROM tournament_history ORDER BY ended_at DESC LIMIT ?")) {
                ps.setInt(1, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        TournamentRecord r = new TournamentRecord();
                        r.id              = rs.getLong("id");
                        r.startedAtMs     = rs.getLong("started_at");
                        r.endedAtMs       = rs.getLong("ended_at");
                        r.winnerTeamId    = rs.getString("team_winner_id");
                        r.winnerTeamName  = rs.getString("team_winner_name");
                        r.winnerPoints    = rs.getInt("team_winner_points");
                        r.totalRounds     = rs.getInt("total_rounds");
                        r.totalPlayers    = rs.getInt("total_players");
                        out.add(r);
                    }
                }
            }
            return null;
        }, null);
        return out;
    }

    /** Get a specific player's tournament history. */
    public List<PlayerResult> getPlayerHistory(UUID uuid, int limit) {
        List<PlayerResult> out = new ArrayList<>();
        plugin.getDatabaseManager().read("a player history", c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT r.tournament_id, r.rank, r.points, r.kills, r.wins, "
                    + "h.ended_at, h.team_winner_name "
                    + "FROM tournament_player_results r "
                    + "JOIN tournament_history h ON r.tournament_id = h.id "
                    + "WHERE r.uuid = ? ORDER BY h.ended_at DESC LIMIT ?")) {
                ps.setString(1, uuid.toString());
                ps.setInt(2, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        PlayerResult pr = new PlayerResult();
                        pr.tournamentId = rs.getLong("tournament_id");
                        pr.rank          = rs.getInt("rank");
                        pr.points        = rs.getInt("points");
                        pr.kills         = rs.getInt("kills");
                        pr.wins          = rs.getInt("wins");
                        pr.endedAtMs     = rs.getLong("ended_at");
                        pr.winningTeam   = rs.getString("team_winner_name");
                        out.add(pr);
                    }
                }
            }
            return null;
        }, null);
        return out;
    }

    /** One tournament of a team. */
    public record TeamResult(long tournamentId, String name, int rank, int points, int wins, String members, long endedAtMs) { }

    /** What a team did in earlier tournaments, most recent first. */
    public List<TeamResult> getTeamHistory(String teamId, int limit) {
        return plugin.getDatabaseManager().read("a team history", c -> {
            List<TeamResult> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT r.*, h.ended_at FROM tournament_team_results r "
                    + "JOIN tournament_history h ON r.tournament_id = h.id WHERE r.team_id = ? ORDER BY h.ended_at DESC LIMIT ?")) {
                ps.setString(1, teamId);
                ps.setInt(2, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) out.add(new TeamResult(rs.getLong("tournament_id"), rs.getString("name"), rs.getInt("rank"),
                            rs.getInt("points"), rs.getInt("wins"), rs.getString("members"), rs.getLong("ended_at")));
                }
            }
            return out;
        }, List.of());
    }

    // ----------------------------------------------------------------
    // Result types
    // ----------------------------------------------------------------

    public static class TournamentRecord {
        public long   id;
        public long   startedAtMs;
        public long   endedAtMs;
        public String winnerTeamId;
        public String winnerTeamName;
        public int    winnerPoints;
        public int    totalRounds;
        public int    totalPlayers;
    }

    public static class PlayerResult {
        public long   tournamentId;
        public int    rank;
        public int    points;
        public int    kills;
        public int    wins;
        public long   endedAtMs;
        public String winningTeam;
    }
}
