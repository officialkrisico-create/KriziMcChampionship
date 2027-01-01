package nl.kmc.kmccore.managers;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class VotePlanTest {

    private static final List<String> GAMES = List.of("a", "b", "c", "d", "e", "f", "g", "h", "i", "j");

    @Test
    void aVoteOffersTheGivenNumberOfDifferentGames() {
        for (int seed = 0; seed < 50; seed++) {
            var o = VotePlan.options(GAMES, 5, false, new Random(seed));
            assertEquals(5, o.size());
            assertEquals(5, new HashSet<>(o).size(), "no game twice");
            assertTrue(GAMES.containsAll(o));
        }
    }

    @Test
    void everyChoiceMomentDrawsAgain() {
        Set<List<String>> seen = new HashSet<>();
        for (int seed = 0; seed < 30; seed++) seen.add(VotePlan.options(GAMES, 5, false, new Random(seed)));
        assertTrue(seen.size() > 5, "the options differ between draws");
    }

    @Test
    void theLastChoiceOffersEveryGame() {
        var o = VotePlan.options(GAMES, 5, true, new Random(1));
        assertEquals(GAMES.size(), o.size());
        assertEquals(new HashSet<>(GAMES), new HashSet<>(o));
    }

    @Test
    void withFewGamesLeftAllOfThemAreOffered() {
        assertEquals(3, VotePlan.options(List.of("x", "y", "z"), 5, false, new Random(1)).size());
        assertEquals(0, VotePlan.options(List.<String>of(), 5, false, new Random(1)).size());
        assertEquals(GAMES.size(), VotePlan.options(GAMES, 0, false, new Random(1)).size(), "0 means no limit");
    }

    @Test
    void theInputListIsNotChanged() {
        var copy = new java.util.ArrayList<>(GAMES);
        VotePlan.options(copy, 5, false, new Random(3));
        assertEquals(GAMES, copy);
    }

    @Test
    void theWeakestTeamPicksInTheConfiguredRounds() {
        assertTrue(VotePlan.weakestPicks(3, List.of(3, 4)));
        assertTrue(VotePlan.weakestPicks(4, List.of(3, 4)));
        assertFalse(VotePlan.weakestPicks(2, List.of(3, 4)));
        assertFalse(VotePlan.weakestPicks(3, List.of()));
        assertFalse(VotePlan.weakestPicks(3, null));
    }

    @Test
    void theWeakestTeamIsTheLastOneThatIsOnline() {
        List<String> standings = List.of("red", "blue", "green", "yellow");
        assertEquals("yellow", VotePlan.weakestOnlineTeam(standings, Set.of("red", "yellow")));
        assertEquals("green", VotePlan.weakestOnlineTeam(standings, Set.of("red", "green")), "yellow is not online");
        assertNull(VotePlan.weakestOnlineTeam(standings, Set.of()));
        assertNull(VotePlan.weakestOnlineTeam(List.of("red"), Set.of("red")), "a single team never picks alone");
        assertNull(VotePlan.weakestOnlineTeam(null, Set.of("red")));
    }

    @Test
    void theLastChoiceIsTheOneForTheLastGame() {
        assertFalse(VotePlan.isLastChoice(0, 6));
        assertFalse(VotePlan.isLastChoice(4, 6));
        assertTrue(VotePlan.isLastChoice(5, 6));
        assertTrue(VotePlan.isLastChoice(6, 6));
        assertFalse(VotePlan.isLastChoice(3, 0), "unknown total: never the last");
    }

    @Test
    void onlyGamesWithAnArenaCanBeChosen() {
        var all = List.of("a", "b", "c", "d");
        assertEquals(List.of("c"), VotePlan.playable(List.of("b", "c"), all, g -> g.equals("a") || g.equals("c")), "unplayed and ready");
        assertEquals(List.of("a"), VotePlan.playable(List.of("b", "c"), all, g -> g.equals("a")), "only a played game is ready: play it again");
        assertEquals(List.of("b", "c"), VotePlan.playable(List.of("b", "c"), all, g -> false), "nothing is ready");
        assertEquals(all, VotePlan.playable(List.of(), all, g -> false), "nothing is ready and all are played");
    }
}
