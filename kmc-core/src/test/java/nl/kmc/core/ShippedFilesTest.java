package nl.kmc.core;

import org.junit.jupiter.api.Test;

import static nl.kmc.core.ShippedFiles.Result.*;
import static nl.kmc.core.ShippedFiles.decide;
import static nl.kmc.core.ShippedFiles.print;
import static org.junit.jupiter.api.Assertions.*;

class ShippedFilesTest {

    @Test void anUntouchedFileFollowsTheJarAndAnEditedOneStays() {
        assertEquals(NEW, decide(null, "b", null, false));
        assertEquals(SAME, decide("b\r\n", "b\n", null, false));
        assertEquals(UPDATED, decide("a", "b", print("a"), false));
        assertEquals(UPDATED, decide("a", "b", null, true));
        assertEquals(EDITED, decide("mine", "b", print("a"), false));
        assertEquals(EDITED, decide("mine", "b", null, false));
    }

    @Test void theMemoryIsReadBack() {
        assertEquals("abc", ShippedFiles.parse("# uitleg\nabc shows/x.yml\n").get("shows/x.yml"));
        assertEquals(1, ShippedFiles.parse("# uitleg\nabc shows/x.yml\n").size());
    }
}
