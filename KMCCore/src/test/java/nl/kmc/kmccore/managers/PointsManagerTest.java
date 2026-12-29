package nl.kmc.kmccore.managers;

import nl.kmc.core.domain.KMCTeam;
import nl.kmc.core.domain.PointAward;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.database.DatabaseManager;
import nl.kmc.kmccore.models.PlayerData;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * The whole way from an action in a game to the totals: nothing is booked during a game, everything at the end, and a player and his team always
 * get the same. Only the plugin around it is mocked; the players and teams are real.
 */
class PointsManagerTest {

    @TempDir Path dir;

    private KMCCore plugin;
    private TournamentManager tournament;
    private PointsManager points;
    private final YamlConfiguration config = new YamlConfiguration();
    private final Map<UUID, PlayerData> players = new HashMap<>();
    private final List<KMCTeam> teams = new ArrayList<>();

    private static UUID id(int i) { return new UUID(5, i); }

    @BeforeEach
    void setUp() throws IOException {
        try (var in = getClass().getResourceAsStream("/points.yml")) { Files.write(dir.resolve("points.yml"), in.readAllBytes()); }
        plugin = mock(KMCCore.class);
        when(plugin.getDataFolder()).thenReturn(dir.toFile());
        when(plugin.getLogger()).thenReturn(Logger.getLogger("PointsManagerTest"));
        when(plugin.getConfig()).thenReturn(config);
        when(plugin.getDatabaseManager()).thenReturn(mock(DatabaseManager.class));
        tournament = mock(TournamentManager.class);
        when(tournament.getTotalRounds()).thenReturn(8);
        when(tournament.getCurrentRound()).thenReturn(1);
        when(plugin.getTournamentManager()).thenReturn(tournament);

        for (int t = 0; t < 3; t++) {
            KMCTeam team = new KMCTeam("t" + t, "t" + t, ChatColor.RED, ChatColor.RED);
            for (int i = 0; i < 2; i++) { UUID u = id(t * 2 + i); team.addMember(u); players.put(u, new PlayerData(u, "p" + (t * 2 + i))); }
            teams.add(team);
        }
        PlayerDataManager pdm = mock(PlayerDataManager.class);
        when(pdm.get(any(UUID.class))).thenAnswer(c -> players.get(c.<UUID>getArgument(0)));
        when(pdm.getOrCreate(any(), any())).thenAnswer(c -> players.get(c.<UUID>getArgument(0)));
        when(plugin.getPlayerDataManager()).thenReturn(pdm);
        TeamManager tm = mock(TeamManager.class);
        when(tm.getAllTeams()).thenReturn(teams);
        when(tm.getTeam(anyString())).thenAnswer(c -> teams.stream().filter(t -> t.getId().equals(c.getArgument(0))).findFirst().orElse(null));
        when(tm.getTeamByPlayer(any())).thenAnswer(c -> teams.stream().filter(t -> t.getMembers().contains(c.<UUID>getArgument(0))).findFirst().orElse(null));
        when(tm.getTeamsSortedByPoints()).thenAnswer(c -> teams.stream().sorted((a, b) -> b.getPoints() - a.getPoints()).toList());
        when(plugin.getTeamManager()).thenReturn(tm);
        points = new PointsManager(plugin);
    }

    private int total() { return teams.stream().mapToInt(KMCTeam::getPoints).sum(); }

    private void playSpleef() {
        points.openPot("spleef_teams");
        for (int i = 0; i < 6; i++) points.action("spleef_teams", id(i), "drop", 6 - i);
        points.rankRound("spleef_teams", List.of(id(0), id(1), id(2), id(3), id(4), id(5)));
        points.settle("spleef_teams");
    }

    @Test
    void nothingIsBookedBeforeTheEndOfTheGame() {
        points.openPot("spleef_teams");
        assertEquals(16, points.action("spleef_teams", id(0), "drop", 2));
        points.rankRound("spleef_teams", List.of(id(0), id(1)));
        assertEquals(0, total());
        assertEquals(16, points.earnedNow(id(0)));
        points.settle("spleef_teams");
        assertTrue(total() > 0);
        int once = total();
        points.settle("spleef_teams");
        assertEquals(once, total(), "a second settle pays nothing");
    }

    @Test
    void theTeamGetsWhatItsPlayersGetPlusTheTeamBonus() {
        playSpleef();
        for (int t = 0; t < 3; t++) {
            int own = players.get(id(t * 2)).getPoints() + players.get(id(t * 2 + 1)).getPoints();
            assertEquals(own + points.plan().teamBonus(t + 1), teams.get(t).getPoints(), "team " + t);
        }
        assertTrue(players.get(id(0)).getPoints() > players.get(id(5)).getPoints());
    }

    @Test
    void theMultiplierCountsForEverythingInTheGame() {
        playSpleef();
        int first = total();
        teams.forEach(t -> t.setPoints(0));
        players.values().forEach(p -> p.setPoints(0));
        when(tournament.getCurrentRound()).thenReturn(8);
        playSpleef();
        assertEquals(first * 3, total(), 12, "x3 in the last round");
    }

    @Test
    void theGoldenRoundAddsHalfAStep() {
        assertEquals(1.0, points.getCurrentMultiplier());
        points.activateGoldenHour();
        assertEquals(1.5, points.getCurrentMultiplier());
        points.deactivateGoldenHour();
        assertEquals(1.0, points.getCurrentMultiplier());
    }

    @Test
    void aPresetWithItsOwnLadderGoesFirst() {
        config.set("tournament.multipliers.1", 1.25);
        config.set("tournament.multipliers.3", 2.0);
        assertEquals(1.0, points.getMultiplierForRound(1), "only when it is switched on");
        config.set("tournament.custom-multipliers", true);
        assertEquals(1.25, points.getMultiplierForRound(1));
        assertEquals(1.25, points.getMultiplierForRound(2), "the last one that is set");
        assertEquals(2.0, points.getMultiplierForRound(3));
    }

    @Test
    void theLastTeamCatchesUpALittleWhenItIsFarBehind() {
        teams.get(0).setPoints(2000);
        teams.get(1).setPoints(1500);
        teams.get(2).setPoints(100);
        playSpleef();
        int others = teams.get(1).getPoints() - 1500;
        double plain = 0;
        for (int i = 4; i < 6; i++) plain += players.get(id(i)).getPoints() / 1.1;
        assertEquals(teams.get(2).getPoints() - 100, (plain + points.plan().teamBonus(3)) * 1.1, 4);
        assertTrue(others > 0);
    }

    @Test
    void anActionOfAnotherGameStartsAnotherPot() {
        points.openPot("spleef_teams");
        points.action("spleef_teams", id(0), "drop", 1);
        points.action("tnt_tag", id(0), "last", 1);
        points.settle("spleef_teams");
        assertEquals(0, total(), "that game was not being played any more");
    }

    @Test
    void anUnknownActionPaysNothing() {
        assertEquals(0, points.action("spleef_teams", id(0), "nonsense", 3));
        assertEquals(0, points.worth("nonsense", "drop"));
    }

    @Test
    void theOldFileIsKeptAndReplaced() throws IOException {
        Files.writeString(dir.resolve("points.yml"), "kills:\n  per-kill: 50\n");
        doAnswer(c -> { try (var in = getClass().getResourceAsStream("/points.yml")) { Files.write(dir.resolve("points.yml"), in.readAllBytes()); } return null; })
                .when(plugin).saveResource("points.yml", false);
        points.reload();
        assertTrue(Files.readString(dir.resolve("points-old.yml")).contains("per-kill: 50"));
        assertEquals(350, points.plan().top().get(0));
        assertEquals(8, points.worth("spleef_teams", "drop"));
    }
}
