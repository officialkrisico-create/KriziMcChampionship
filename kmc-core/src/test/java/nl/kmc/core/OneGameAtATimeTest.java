package nl.kmc.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** What a game asks before it starts: is another one busy, also in the break of a series? */
class OneGameAtATimeTest {

    @Test
    void anotherGameIsSeenButNotTheGameItself() {
        RunningGames.open("spleef", false, List::of);
        try {
            assertNull(RunningGames.other("spleef"));
            assertEquals("spleef", RunningGames.other("bingo"));
        } finally { RunningGames.close("spleef"); }
        assertNull(RunningGames.other("bingo"));
    }

    @Test
    void aSeriesIsStillBusyBetweenTwoRounds() {
        Series.begin("skywars", 1, 3);
        try {
            assertEquals("skywars", Series.other("tnt_tag"));
            assertNull(Series.other("skywars"), "its own next round may start");
        } finally { Series.end("skywars"); }
        assertNull(Series.other("tnt_tag"));
    }
}
