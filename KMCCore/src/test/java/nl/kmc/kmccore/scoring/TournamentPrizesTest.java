package nl.kmc.kmccore.scoring;

import nl.kmc.kmccore.scoring.TournamentPrizes.Prize;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TournamentPrizesTest {

    private static UUID id(int i) { return new UUID(3, i); }

    /** 32 players; {@code who} has place {@code place}, the rest keeps the order of the numbers. */
    private static Map<UUID, Integer> places(int who, int place) {
        Map<UUID, Integer> m = new HashMap<>();
        int p = 1;
        for (int i = 0; i < 32; i++) { if (i == who) continue; if (p == place) p++; m.put(id(i), p++); }
        m.put(id(who), place);
        return m;
    }

    private static List<Prize> run(Map<Integer, Map<UUID, Integer>> before, Map<Integer, String> games, String game, Map<UUID, Integer> now) {
        return TournamentPrizes.after(before, games, game, now, List.of("a", "b", "c"), Map.of(), "b");
    }

    @Test
    void theAllrounderNeedsFiveDifferentGames() {
        Map<Integer, Map<UUID, Integer>> before = new HashMap<>();
        Map<Integer, String> games = new HashMap<>();
        for (int g = 1; g <= 4; g++) { before.put(g, places(20, 9)); games.put(g, "g" + g); }
        assertTrue(run(before, games, "g5", places(20, 10)).contains(new Prize(TournamentPrizes.ALLROUNDER, id(20), null)));
        assertFalse(run(before, games, "g4", places(20, 10)).contains(new Prize(TournamentPrizes.ALLROUNDER, id(20), null)), "a game played before");
        assertFalse(run(before, games, "g5", places(20, 12)).contains(new Prize(TournamentPrizes.ALLROUNDER, id(20), null)), "not in the first ten");
        before.put(5, places(20, 9)); games.put(5, "g5");
        assertFalse(run(before, games, "g6", places(20, 1)).contains(new Prize(TournamentPrizes.ALLROUNDER, id(20), null)), "only once");
    }

    @Test
    void theClimberIsTheOneWhoWonTheMostPlaces() {
        Map<Integer, Map<UUID, Integer>> before = Map.of(1, places(30, 31));
        assertTrue(run(before, Map.of(1, "x"), "y", places(30, 5)).contains(new Prize(TournamentPrizes.CLIMBER, id(30), null)));
        assertTrue(run(before, Map.of(1, "x"), "y", places(30, 26)).stream().noneMatch(p -> p.id().equals(TournamentPrizes.CLIMBER)), "five places is not enough");
    }

    @Test
    void theWholeTeamInTheTopHalfAndTheLastTeamThatWins() {
        var now = places(0, 1);
        var members = Map.of("a", List.of(id(0), id(1), id(2), id(3)), "b", List.of(id(4), id(30)), "c", List.of(id(5)));
        var won = TournamentPrizes.after(Map.of(), Map.of(), "g", now, List.of("a", "b", "c"), members, "a");
        assertTrue(won.contains(new Prize(TournamentPrizes.TOGETHER, null, "a")));
        assertFalse(won.contains(new Prize(TournamentPrizes.TOGETHER, null, "b")));
        assertFalse(won.contains(new Prize(TournamentPrizes.TOGETHER, null, "c")), "one player is not a team");
        assertTrue(won.contains(new Prize(TournamentPrizes.GIANTKILLER, null, "a")));
        assertTrue(TournamentPrizes.after(Map.of(), Map.of(), "g", now, List.of("a", "b", "c"), members, "b").stream().noneMatch(p -> p.id().equals(TournamentPrizes.GIANTKILLER)));
    }
}
