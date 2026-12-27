package nl.kmc.kmccore.managers;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.models.PlayerData;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * In-memory cache and persistence layer for {@link PlayerData}.
 *
 * <p>Everyone KMC has ever stored is read once, at startup, and stays in memory: rankings and names never have to wait for the
 * database. "Loaded" players ({@link #get}) are the ones who joined (or were added to a team) since the start and did not leave.
 */
public class PlayerDataManager {

    private final KMCCore plugin;

    /** Loaded players: UUID → PlayerData. */
    private final Map<UUID, PlayerData> cache = new ConcurrentHashMap<>();

    /** Everyone KMC knows, loaded or not. A loaded player is the same object in both maps. */
    private final Map<UUID, PlayerData> known = new ConcurrentHashMap<>();

    public PlayerDataManager(KMCCore plugin) {
        this.plugin = plugin;
        for (PlayerData pd : plugin.getDatabaseManager().loadAllPlayers()) known.put(pd.getUuid(), pd);
    }

    // ----------------------------------------------------------------
    // Access
    // ----------------------------------------------------------------

    /**
     * Returns the data of a player and marks them as loaded.
     *
     * @return never {@code null} – creates a new record if necessary
     */
    public PlayerData getOrCreate(UUID uuid, String name) {
        if (cache.containsKey(uuid)) {
            PlayerData pd = cache.get(uuid);
            if (name != null) pd.setName(name);  // keep name up-to-date
            return pd;
        }

        PlayerData pd = known.get(uuid);
        if (pd == null) {
            pd = new PlayerData(uuid, name != null ? name : uuid.toString());
        } else if (name != null) {
            pd.setName(name);
        }

        known.put(uuid, pd);
        cache.put(uuid, pd);
        return pd;
    }

    /** What is known about a player, also when they are not loaded; {@code null} for a stranger. */
    public PlayerData peek(UUID uuid) { return uuid == null ? null : known.get(uuid); }

    /**
     * Returns cached data, or {@code null} if not loaded.
     * Use {@link #getOrCreate} for guaranteed non-null access.
     */
    public PlayerData get(UUID uuid) {
        return cache.get(uuid);
    }

    /** Removes a player from the cache (usually on logout). */
    public void unload(UUID uuid) {
        PlayerData pd = cache.remove(uuid);
        if (pd != null) plugin.getDatabaseManager().savePlayer(pd);
    }

    // ----------------------------------------------------------------
    // Leaderboard
    // ----------------------------------------------------------------

    /** Everyone KMC knows, sorted by points descending. */
    public List<PlayerData> getLeaderboard() {
        return known.values().stream()
                .sorted(Comparator.comparingInt(PlayerData::getPoints).reversed()
                        .thenComparing(PlayerData::getName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))   // a tie keeps a fixed order
                .collect(Collectors.toList());
    }

    // ----------------------------------------------------------------
    // Bulk operations
    // ----------------------------------------------------------------

    /** Saves all cached players to the database. */
    public void saveAll() {
        for (PlayerData pd : cache.values()) {
            plugin.getDatabaseManager().savePlayer(pd);
        }
    }

    /**
     * Soft reset — clears tournament stats (points/kills/wins/streak) but
     * keeps lifetime data (bestWinStreak, winsPerGame, playtime).
     * Used at natural tournament end so a new event starts fresh.
     */
    public void resetSeasonStats() {
        for (PlayerData pd : known.values()) {   // the database resets everyone, so memory has to as well
            pd.setPoints(0);
            pd.setKills(0);
            pd.setDeaths(0);
            pd.setWins(0);
            pd.setWinStreak(0);
            pd.setGamesPlayed(0);
        }
        saveAll();
    }

    /** Hard reset — wipes everything including lifetime stats. */
    public void resetAll() {
        known.keySet().retainAll(cache.keySet());   // the rest no longer exists
        for (PlayerData pd : cache.values()) {
            pd.setPoints(0);
            pd.setKills(0);
            pd.setDeaths(0);
            pd.setWins(0);
            pd.setWinStreak(0);
            pd.setBestWinStreak(0);
            pd.setGamesPlayed(0);
            pd.setTotalPlayTimeMinutes(0);
            pd.setWinsPerGame(new java.util.HashMap<>());
        }
        plugin.getDatabaseManager().resetAll(true);
        saveAll();   // whoever is loaded stays known
    }
}
