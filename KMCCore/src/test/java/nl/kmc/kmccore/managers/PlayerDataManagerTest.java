package nl.kmc.kmccore.managers;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.database.DatabaseManager;
import nl.kmc.kmccore.models.PlayerData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Everyone is known from the start, offline or not, and nothing waits for the database during an event. */
class PlayerDataManagerTest {

    private final PlayerData offline = new PlayerData(UUID.randomUUID(), "Offline");
    private DatabaseManager db;
    private PlayerDataManager players;

    @BeforeEach void setUp() {
        offline.setPoints(300);
        offline.setDeaths(4);
        offline.setBestWinStreak(5);
        KMCCore plugin = mock(KMCCore.class);
        db = mock(DatabaseManager.class);
        when(plugin.getDatabaseManager()).thenReturn(db);
        when(db.loadAllPlayers()).thenReturn(List.of(offline));
        players = new PlayerDataManager(plugin);
    }

    @Test void anOfflinePlayerIsRankedAndKnownButNotLoaded() {
        PlayerData online = players.getOrCreate(UUID.randomUUID(), "Online");
        online.setPoints(100);
        assertEquals(List.of(offline, online), players.getLeaderboard());
        assertNull(players.get(offline.getUuid()));
        assertSame(offline, players.peek(offline.getUuid()));
        verify(db, times(1)).loadAllPlayers();
    }

    @Test void whoLeavesIsSavedAndStaysInTheRanking() {
        UUID id = UUID.randomUUID();
        PlayerData pd = players.getOrCreate(id, "Weg");
        pd.setPoints(500);
        players.unload(id);
        verify(db).savePlayer(pd);
        assertNull(players.get(id));
        assertSame(pd, players.getLeaderboard().getFirst());
        assertSame(pd, players.getOrCreate(id, "Terug"));
        assertEquals("Terug", pd.getName());
    }

    @Test void aSeasonResetAlsoClearsOfflinePlayersButKeepsLifetimeStats() {
        players.resetSeasonStats();
        assertEquals(0, offline.getPoints());
        assertEquals(0, offline.getDeaths());
        assertEquals(5, offline.getBestWinStreak());
    }

    @Test void aHardResetForgetsWhoIsNotLoadedAndSavesTheRestAfterTheWipe() {
        PlayerData online = players.getOrCreate(UUID.randomUUID(), "Online");
        players.resetAll();
        assertEquals(List.of(online), players.getLeaderboard());
        var order = inOrder(db);
        order.verify(db).resetAll(true);
        order.verify(db).savePlayer(online);
    }
}
