package nl.kmc.kmccore.database;

import nl.kmc.stats.store.AchievementStore;

import java.sql.ResultSet;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** The kmc-stats achievements in {@code kmccore.db}. */
final class SqliteAchievementStore implements AchievementStore {

    private final Database db;

    SqliteAchievementStore(Database db) { this.db = db; }

    @Override
    public CompletableFuture<Set<String>> unlockedBy(UUID player) {
        return db.readAsync(c -> {
            Set<String> out = new HashSet<>();
            try (var ps = c.prepareStatement("SELECT achievement_id FROM stats_achievements WHERE player_uuid = ?")) {
                ps.setString(1, player.toString());
                try (ResultSet rs = ps.executeQuery()) { while (rs.next()) out.add(rs.getString(1)); }
            }
            return out;
        });
    }

    @Override
    public CompletableFuture<Void> saveUnlock(UUID player, String achievementId, int eventNumber, Instant when) {
        return db.write("achievement " + achievementId, c -> {
            try (var ps = c.prepareStatement("INSERT OR IGNORE INTO stats_achievements (player_uuid, achievement_id, event_number, unlocked_at) VALUES (?, ?, ?, ?)")) {
                ps.setString(1, player.toString());
                ps.setString(2, achievementId);
                ps.setInt(3, eventNumber);
                ps.setString(4, when.toString());
                ps.executeUpdate();
            }
        });
    }

    @Override
    public CompletableFuture<Map<String, Integer>> countersOf(UUID player) {
        return db.readAsync(c -> {
            Map<String, Integer> out = new HashMap<>();
            try (var ps = c.prepareStatement("SELECT counter_id, progress FROM stats_counters WHERE player_uuid = ?")) {
                ps.setString(1, player.toString());
                try (ResultSet rs = ps.executeQuery()) { while (rs.next()) out.put(rs.getString(1), rs.getInt(2)); }
            }
            return out;
        });
    }

    @Override
    public CompletableFuture<Void> saveCounter(UUID player, String counterId, int value) {
        return db.write("counter " + counterId, c -> {
            try (var ps = c.prepareStatement("INSERT INTO stats_counters (player_uuid, counter_id, progress) VALUES (?, ?, ?) "
                    + "ON CONFLICT(player_uuid, counter_id) DO UPDATE SET progress = excluded.progress")) {
                ps.setString(1, player.toString());
                ps.setString(2, counterId);
                ps.setInt(3, value);
                ps.executeUpdate();
            }
        });
    }
}
