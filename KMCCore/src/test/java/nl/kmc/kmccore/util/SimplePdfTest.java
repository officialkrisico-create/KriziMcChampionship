package nl.kmc.kmccore.util;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class SimplePdfTest {

    private static String text(byte[] b) { return new String(b, StandardCharsets.ISO_8859_1); }

    @Test
    void aPdfHasTheRightFrame() {
        String t = text(SimplePdf.build("Profiel", List.of("regel een", "regel twee")));
        assertTrue(t.startsWith("%PDF-1.4"));
        assertTrue(t.trim().endsWith("%%EOF"));
        assertTrue(t.contains("/Count 1"));
        assertTrue(t.contains("(regel een) Tj"));
        assertTrue(t.contains("(Profiel) Tj"));
    }

    @Test
    void everyXrefOffsetPointsAtItsObject() {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < 120; i++) lines.add("regel " + i);
        String t = text(SimplePdf.build("T", lines));
        Matcher m = Pattern.compile("(\\d{10}) 00000 n").matcher(t);
        int n = 1;
        while (m.find()) {
            int off = Integer.parseInt(m.group(1));
            assertTrue(t.startsWith(n + " 0 obj", off), "object " + n + " at " + off);
            n++;
        }
        assertTrue(n > 5, "found the objects");
        Matcher start = Pattern.compile("startxref\\n(\\d+)").matcher(t);
        assertTrue(start.find());
        assertTrue(t.startsWith("xref", Integer.parseInt(start.group(1))));
    }

    @Test
    void longTextRunsOverOntoMorePages() {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < 200; i++) lines.add("regel " + i);
        String t = text(SimplePdf.build("T", lines));
        Matcher m = Pattern.compile("/Count (\\d+)").matcher(t);
        assertTrue(m.find());
        assertTrue(Integer.parseInt(m.group(1)) >= 3);
    }

    @Test
    void specialCharactersAreEscapedOrReplaced() {
        assertEquals("a (b) \\ c", SimplePdf.clean("a (b) \\ c"));
        assertEquals("kleur", SimplePdf.clean("§akleur"));
        assertEquals("ok ?", SimplePdf.clean("ok ★"));
        String t = text(SimplePdf.build("x", List.of("haakjes (en) \\ slash")));
        assertTrue(t.contains("(haakjes \\(en\\) \\\\ slash) Tj"));
    }

    @Test
    void wrapSplitsAtSpacesAndHardWhenNeeded() {
        var w = SimplePdf.wrap("aaa bbb ccc ddd", 7);
        assertEquals(List.of("aaa bbb", "ccc ddd"), w);
        assertEquals(List.of("abcde", "fghij"), SimplePdf.wrap("abcdefghij", 5));
        assertEquals(List.of(""), SimplePdf.wrap("", 5));
    }
}
