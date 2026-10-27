package nl.kmc.kmccore.host;

import nl.kmc.kmccore.host.HostQueue.SpeechLine;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HostFitTest {

    private static SpeechLine first(String text) {
        return new SpeechLine(text, 0, 100, null, HostDialogues.Stage.NONE);
    }

    private static SpeechLine more(String text) {
        return new SpeechLine(text, 0, 100, null, HostDialogues.Stage.continuation(0));
    }

    private static List<SpeechLine> speech() {
        return List.of(first("opening"), first("regel 1 a"), more("regel 1 b"), first("regel 2 a"), more("regel 2 b"),
                first("regel 3"), first("afsluiting a"), more("afsluiting b"));
    }

    @Test
    void pagesOfASentenceStayTogether() {
        var groups = HostFit.sentences(speech());
        assertEquals(5, groups.size());
        assertEquals(2, groups.get(1).size());
    }

    @Test
    void neverLeavesAHalfSentence() {
        for (long budget = 0; budget <= 900; budget += 50) {
            var kept = HostFit.trim(speech(), budget);
            for (int i = 0; i < kept.size(); i++) {
                String t = kept.get(i).text();
                if (t.endsWith(" a")) {                               // the first page of a sentence: its second page must follow
                    boolean hasSecond = i + 1 < kept.size() && kept.get(i + 1).stage().isContinuation();
                    assertTrue(hasSecond, "budget " + budget + ": '" + t + "' lost its second page");
                }
                if (t.endsWith(" b")) assertTrue(i > 0 && kept.get(i - 1).text().endsWith(" a"), "a stray second page: " + t);
            }
        }
    }

    @Test
    void keepsTheOpeningAndTheWholeClosing() {
        var kept = HostFit.trim(speech(), 0);
        assertEquals("opening", kept.get(0).text());
        assertEquals("afsluiting a", kept.get(kept.size() - 2).text());
        assertEquals("afsluiting b", kept.get(kept.size() - 1).text());
        assertEquals(3, kept.size());
    }

    @Test
    void dropsFromTheBackOfTheMiddleUntilItFits() {
        List<SpeechLine> kept = HostFit.trim(speech(), 600);
        assertTrue(HostFit.ticks(kept) <= 600);
        assertEquals("regel 1 a", kept.get(1).text(), "the first rules stay, the last ones go");
    }

    @Test
    void aSpeechThatFitsIsUntouched() {
        assertEquals(speech().size(), HostFit.trim(speech(), 100_000).size());
    }
}
