package nl.kmc.kmccore.voting;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static nl.kmc.kmccore.voting.VoteBox.Result.*;
import static org.junit.jupiter.api.Assertions.*;

class VoteBoxTest {

    private static final List<String> GAMES = List.of("quake_craft", "spleef_teams", "tgttos");

    @Test
    void aPlayerNeverHasMoreThanOneVote() {
        VoteBox box = new VoteBox(GAMES, null, true);
        UUID p = UUID.randomUUID();
        assertEquals(OK, box.cast(p, null, "tgttos"));
        for (int i = 0; i < 20; i++) assertEquals(SAME, box.cast(p, null, "tgttos"));
        assertEquals(CHANGED, box.cast(p, null, "spleef_teams"));
        assertEquals(1, box.total());
        assertEquals(0, box.count("tgttos"));
        assertEquals(1, box.count("spleef_teams"));
        assertEquals("spleef_teams", box.voteOf(p));
    }

    @Test
    void withoutChangingTheFirstVoteStands() {
        VoteBox box = new VoteBox(GAMES, null, false);
        UUID p = UUID.randomUUID();
        box.cast(p, null, "tgttos");
        assertEquals(ALREADY, box.cast(p, null, "spleef_teams"));
        assertEquals("tgttos", box.voteOf(p));
    }

    @Test
    void onlyTheTeamThatPicksMayVote() {
        VoteBox box = new VoteBox(GAMES, "rood", true);
        assertEquals(NOT_YOUR_TURN, box.cast(UUID.randomUUID(), "blauw", "tgttos"));
        assertEquals(NOT_YOUR_TURN, box.cast(UUID.randomUUID(), null, "tgttos"));
        assertEquals(OK, box.cast(UUID.randomUUID(), "rood", "tgttos"));
        assertEquals(1, box.total());
    }

    @Test
    void nonsenseAndLateVotesAreRefused() {
        VoteBox box = new VoteBox(GAMES, null, true);
        assertEquals(INVALID, box.cast(UUID.randomUUID(), null, "weggehaald"));
        assertEquals(INVALID, box.cast(UUID.randomUUID(), null, box.option(0)));
        assertEquals(INVALID, box.cast(UUID.randomUUID(), null, box.option(4)));
        assertEquals("quake_craft", box.option(1));
        assertNull(box.close(new Random(1)), "nobody voted");
        assertEquals(CLOSED, box.cast(UUID.randomUUID(), null, "tgttos"));
        assertEquals(0, box.total());
    }

    @Test
    void theMostVotesWinAndATieIsDrawnBetweenTheTiedOnes() {
        VoteBox clear = new VoteBox(GAMES, null, true);
        for (int i = 0; i < 3; i++) clear.cast(UUID.randomUUID(), null, "tgttos");
        clear.cast(UUID.randomUUID(), null, "quake_craft");
        assertEquals(75, clear.share("tgttos"));
        assertEquals("tgttos", clear.close(new Random()));

        Set<String> winners = new HashSet<>();
        Random rnd = new Random(1);
        for (int i = 0; i < 50; i++) {
            VoteBox tie = new VoteBox(GAMES, null, true);
            tie.cast(UUID.randomUUID(), null, "tgttos");
            tie.cast(UUID.randomUUID(), null, "quake_craft");
            assertEquals(List.of("quake_craft", "tgttos"), tie.leaders());
            winners.add(tie.close(rnd));
        }
        assertEquals(Set.of("quake_craft", "tgttos"), winners);
    }

    @Test
    void theBarAndTheWrappedText() {
        assertEquals("§a§8■■■■■■■■■■", VoteGui.bar(0));
        assertEquals("§a■■■■■§8■■■■■", VoteGui.bar(50));
        assertEquals("§a■■■■■■■■■■§8", VoteGui.bar(100));
        assertTrue(VoteGui.wrap("§7een lange zin die over een paar regels moet lopen omdat hij te breed is", 30).stream().allMatch(l -> l.length() <= 34 && l.startsWith("§7")));
    }
}
