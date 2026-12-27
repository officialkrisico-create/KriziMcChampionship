package nl.kmc.kmccore.checklist;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TestCasesTest {

    private static final String OPEN = String.join("\n",
            "# TESTEN",
            "- [ ] niet onder een game",
            "### Spleef",
            "- [ ] **Meerdere lagen:** `/spleef layers 3`",
            "- [X] stamina klopt niet",
            "- [?] misschien goed",
            "### Block Party",
            "- [ ] timer",
            "### Spleef",
            "- [ ] powerups",
            "- [G] iets met G",
            "Gewone tekst - [ ] telt niet");

    private static final String DONE = String.join("\n",
            "### Spleef",
            "- [V] start",
            "- [V] einde",
            "### Quake Craft",
            "- [V] kills");

    @Test
    void countsCasesPerHeadingAndMergesHeadingsWithTheSameTitle() {
        TestCases t = new TestCases().add(OPEN);
        var spleef = t.find("spleef").get(0);
        assertEquals("Spleef", spleef.title());
        assertEquals(2, spleef.open());
        assertEquals(1, spleef.failed());
        assertEquals(2, spleef.doubtful());
        assertEquals(5, spleef.todo());
        assertEquals(1, t.find("block party").get(0).open());
    }

    @Test
    void passedCasesCountButAreNotListed() {
        TestCases t = new TestCases().add(OPEN).add(DONE);
        var spleef = t.find("spleef").get(0);
        assertEquals(2, spleef.passed());
        assertEquals(5, spleef.items().size());
        assertEquals(1, t.find("quake").get(0).passed());
        assertEquals(0, t.find("quake").get(0).todo());
        assertEquals(3, t.totalPassed());
    }

    @Test
    void failedAndDoubtfulCasesKeepTheirMarkInTheText() {
        var items = new TestCases().add(OPEN).find("spleef").get(0).items();
        assertTrue(items.contains("[X] stamina klopt niet"));
        assertTrue(items.contains("[?] misschien goed"));
        assertTrue(items.contains("[G] iets met G"));
        assertTrue(items.contains("Meerdere lagen: /spleef layers 3"), "bold and backticks are removed");
    }

    @Test
    void sectionsWithWorkAreSortedBiggestFirst() {
        var work = new TestCases().add(OPEN).add(DONE).withWork();
        assertEquals(3, work.size());       // Spleef, Block Party and the case under the first heading; Quake Craft is fully passed
        assertEquals("Spleef", work.get(0).title());
    }

    @Test
    void findIgnoresCaseSpacesAndPunctuation() {
        TestCases t = new TestCases().add("### Block Party (events)\n- [ ] a\n### Quake Craft\n- [ ] b");
        assertEquals(1, t.find("BLOCKPARTY").size());
        assertEquals(1, t.find("quake-craft").size());
        assertTrue(t.find("").isEmpty());
        assertTrue(t.find("elytra").isEmpty());
    }

    @Test
    void nullAndEmptyTextAddNothing() {
        TestCases t = new TestCases().add(null).add("");
        assertEquals(0, t.totalTodo());
        assertTrue(t.sections().isEmpty());
    }
}
